package cl.gakuto.kizuna.launch

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * Pre-Android-14 background downloads. Keeps one coroutine per task keyed by gameId so a new
 * download never cancels another. Tasks run sequentially (Semaphore(1)) while others wait QUEUED,
 * and the active foreground notification is never overwritten by a queued task.
 */
class RomDownloadForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val runSlot = Semaphore(1)

    @Volatile
    private var foregroundActive = false

    @Volatile
    private var activeForegroundNotificationId: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            val gameId = intent.getStringExtra(EXTRA_GAME_ID)
            if (gameId.isNullOrBlank()) {
                jobs.keys.toList().forEach { cancelTask(it) }
            } else {
                cancelTask(gameId)
            }
            stopIfIdle()
            return START_NOT_STICKY
        }

        val taskId = intent?.getStringExtra(RomDownloadScheduler.EXTRA_TASK_ID)
        val store = RomDownloadTaskStore(this)
        val snapshot = taskId?.takeIf { it.isNotBlank() }?.let { store.findByTaskId(it) }
        if (snapshot == null) {
            // If started via startForegroundService(), satisfy Android's 5s startForeground contract before stopping.
            if (!foregroundActive && jobs.values.none { it.isActive }) {
                RomDownloadNotification.ensureChannel(this)
                val fallback = androidx.core.app.NotificationCompat.Builder(this, RomDownloadNotification.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("OZ Retro ROM")
                    .setContentText("Finalizando cola de descargas…")
                    .setSilent(true)
                    .build()
                ServiceCompat.startForeground(
                    this,
                    FALLBACK_FOREGROUND_ID,
                    fallback,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                )
                foregroundActive = true
            }
            stopIfIdle()
            return START_NOT_STICKY
        }

        if (jobs[snapshot.gameId]?.isActive == true) return START_REDELIVER_INTENT

        val gameTitle = snapshot.fileName.ifBlank { "ROM" }
        RomDownloadNotification.ensureChannel(this)
        // Promote foreground only if no download is currently promoted — never clobber a RUNNING notification with QUEUED.
        if (!foregroundActive) {
            val notifId = RomDownloadNotification.progressId(snapshot)
            ServiceCompat.startForeground(
                this,
                notifId,
                RomDownloadNotification.progress(this, snapshot, gameTitle),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
            foregroundActive = true
            activeForegroundNotificationId = notifId
        }

        val gameId = snapshot.gameId
        jobs[gameId] = scope.launch {
            val manager = getSystemService(NotificationManager::class.java)
            try {
                runSlot.withPermit {
                    val initial = store.markRunning(gameId) ?: snapshot
                    if (!initial.isActive) return@withPermit
                    val notifId = RomDownloadNotification.progressId(initial)
                    val notification = RomDownloadNotification.progress(this@RomDownloadForegroundService, initial, gameTitle)
                    ServiceCompat.startForeground(
                        this@RomDownloadForegroundService,
                        notifId,
                        notification,
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
                    )
                    foregroundActive = true
                    activeForegroundNotificationId = notifId

                    val result = BackgroundRomDownloadEngine(applicationContext).run(initial) { progress ->
                        val updated = store.updateProgress(gameId, progress)
                        if (updated != null) {
                            manager?.notify(
                                RomDownloadNotification.progressId(updated),
                                RomDownloadNotification.progress(this@RomDownloadForegroundService, updated, gameTitle),
                            )
                        }
                    }
                    val completed = store.markSuccess(
                        gameId,
                        result.stored.uri.toString(),
                        result.stored.displayName,
                        result.stored.bytes,
                    ) ?: initial
                    manager?.notify(
                        RomDownloadNotification.resultId(completed),
                        RomDownloadNotification.completed(this@RomDownloadForegroundService, completed, result.game.title),
                    )
                }
            } catch (cancelled: CancellationException) {
                store.get(gameId)?.takeIf { it.isActive }?.let { store.markCancelled(gameId) }
                throw cancelled
            } catch (error: Throwable) {
                val failed = store.markFailed(gameId, error.message ?: error.javaClass.simpleName) ?: snapshot
                manager?.notify(
                    RomDownloadNotification.resultId(failed),
                    RomDownloadNotification.failed(this@RomDownloadForegroundService, failed, gameTitle),
                )
            } finally {
                manager?.cancel(RomDownloadNotification.progressId(snapshot))
                jobs.remove(gameId)
                stopIfIdle()
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun cancelTask(gameId: String) {
        val store = RomDownloadTaskStore(this)
        store.get(gameId)?.takeIf { it.isActive }?.let { store.markCancelled(gameId) }
        jobs.remove(gameId)?.cancel()
    }

    private fun stopIfIdle() {
        if (jobs.values.none { it.isActive }) {
            foregroundActive = false
            activeForegroundNotificationId = 0
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        val store = RomDownloadTaskStore(this)
        jobs.keys.toList().forEach { gameId ->
            store.markFailed(
                gameId,
                "Android alcanzó el límite de ejecución en segundo plano. Abre Oz y reintenta; la parte descargada se conserva para reanudar.",
            )
            jobs.remove(gameId)?.cancel()
        }
        foregroundActive = false
        activeForegroundNotificationId = 0
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        foregroundActive = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "cl.gakuto.kizuna.action.START_ROM_DOWNLOAD"
        const val ACTION_CANCEL = "cl.gakuto.kizuna.action.CANCEL_ROM_DOWNLOAD_SERVICE"
        const val EXTRA_GAME_ID = "oz.download.gameId"
        private const val FALLBACK_FOREGROUND_ID = 59_999
    }
}

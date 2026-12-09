package cl.gakuto.kizuna.launch

import android.app.NotificationManager
import android.app.job.JobParameters
import android.app.job.JobService
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.util.concurrent.ConcurrentHashMap

/**
 * Android 14+ user-initiated transfer jobs. Uses a shared Semaphore(1) so downloads run
 * sequentially in a clean queue (matching RomDownloadForegroundService) without triggering
 * Archive.org parallel throttling/disconnects.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class RomDownloadJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val engines = ConcurrentHashMap<String, BackgroundRomDownloadEngine>()

    override fun onStartJob(params: JobParameters): Boolean {
        val taskId = params.extras.getString(RomDownloadScheduler.EXTRA_TASK_ID) ?: return false
        val store = RomDownloadTaskStore(this)
        val snapshot = store.findByTaskId(taskId) ?: return false
        val initialTitle = snapshot.fileName.ifBlank { "ROM" }

        setNotification(
            params,
            RomDownloadNotification.progressId(snapshot),
            RomDownloadNotification.progress(this, snapshot, initialTitle),
            JobService.JOB_END_NOTIFICATION_POLICY_REMOVE,
        )
        jobs.remove(taskId)?.cancel()
        jobs[taskId] = scope.launch {
            val manager = getSystemService(NotificationManager::class.java)
            var acquired = runSlot.tryAcquire()
            if (!acquired) {
                val queued = store.updateProgress(
                    snapshot.gameId,
                    AuthorizedSourceDownloader.Progress(
                        stage = "En cola…",
                        downloaded = snapshot.downloaded,
                        total = snapshot.total,
                        fileName = snapshot.fileName,
                    ),
                ) ?: snapshot
                manager?.notify(
                    RomDownloadNotification.progressId(queued),
                    RomDownloadNotification.progress(this@RomDownloadJobService, queued, resultTitle(initialTitle, queued)),
                )
                runSlot.acquire()
                acquired = true
            }
            val initial = store.markRunning(snapshot.gameId) ?: snapshot
            if (!initial.isActive) {
                if (acquired) runSlot.release()
                jobs.remove(taskId)
                jobFinished(params, false)
                return@launch
            }
            try {
                val engine = BackgroundRomDownloadEngine(applicationContext, params.network)
                engines[taskId] = engine
                val result = engine.run(initial) { progress ->
                    val updated = store.updateProgress(initial.gameId, progress)
                    if (updated != null) {
                        manager?.notify(
                            RomDownloadNotification.progressId(updated),
                            RomDownloadNotification.progress(this@RomDownloadJobService, updated, resultTitle(initialTitle, updated)),
                        )
                    }
                }
                val completed = store.markSuccess(
                    initial.gameId,
                    result.stored.uri.toString(),
                    result.stored.displayName,
                    result.stored.bytes,
                ) ?: initial
                manager?.notify(
                    RomDownloadNotification.resultId(completed),
                    RomDownloadNotification.completed(this@RomDownloadJobService, completed, result.game.title),
                )
                jobFinished(params, false)
            } catch (cancelled: CancellationException) {
                // JobScheduler may stop and later restart the transfer; partial file stays for resume.
                throw cancelled
            } catch (error: Throwable) {
                val failed = store.markFailed(initial.gameId, error.message ?: error.javaClass.simpleName) ?: initial
                manager?.notify(
                    RomDownloadNotification.resultId(failed),
                    RomDownloadNotification.failed(this@RomDownloadJobService, failed, initialTitle),
                )
                jobFinished(params, false)
            } finally {
                if (acquired) runSlot.release()
                engines.remove(taskId)
                jobs.remove(taskId)
            }
        }
        return true
    }

    override fun onNetworkChanged(params: JobParameters) {
        val taskId = params.extras.getString(RomDownloadScheduler.EXTRA_TASK_ID) ?: return
        engines[taskId]?.updateNetwork(params.network)
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val taskId = params.extras.getString(RomDownloadScheduler.EXTRA_TASK_ID)
        taskId?.let {
            jobs.remove(it)?.cancel()
            engines.remove(it)
        }
        val snapshot = taskId?.let { RomDownloadTaskStore(this).findByTaskId(it) }
        return snapshot?.isActive == true
    }

    override fun onDestroy() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        engines.clear()
        scope.cancel()
        super.onDestroy()
    }

    private fun resultTitle(fallback: String, snapshot: RomDownloadTaskSnapshot): String =
        snapshot.storedDisplayName?.takeIf { it.isNotBlank() } ?: fallback

    companion object {
        private val runSlot = Semaphore(1)
    }
}

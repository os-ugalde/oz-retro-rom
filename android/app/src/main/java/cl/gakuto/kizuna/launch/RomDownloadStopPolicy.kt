package cl.gakuto.kizuna.launch

import android.app.job.JobParameters

internal fun romDownloadShouldRetry(stopReason: Int): Boolean = when (stopReason) {
    JobParameters.STOP_REASON_CANCELLED_BY_APP,
    JobParameters.STOP_REASON_USER -> false
    else -> true
}

internal fun romDownloadStopReasonLabel(stopReason: Int): String = when (stopReason) {
    JobParameters.STOP_REASON_CANCELLED_BY_APP -> "cancelación solicitada por Oz"
    JobParameters.STOP_REASON_PREEMPT -> "Android dio prioridad a otra tarea"
    JobParameters.STOP_REASON_TIMEOUT -> "límite de tiempo de Android"
    JobParameters.STOP_REASON_DEVICE_STATE -> "estado del dispositivo"
    JobParameters.STOP_REASON_CONSTRAINT_CONNECTIVITY -> "pérdida de conectividad"
    JobParameters.STOP_REASON_CONSTRAINT_BATTERY_NOT_LOW -> "batería baja"
    JobParameters.STOP_REASON_CONSTRAINT_CHARGING -> "cambio del estado de carga"
    JobParameters.STOP_REASON_CONSTRAINT_DEVICE_IDLE -> "cambio de inactividad del dispositivo"
    JobParameters.STOP_REASON_CONSTRAINT_STORAGE_NOT_LOW -> "almacenamiento bajo"
    JobParameters.STOP_REASON_QUOTA -> "cuota de ejecución de Android"
    JobParameters.STOP_REASON_BACKGROUND_RESTRICTION -> "restricción de segundo plano"
    JobParameters.STOP_REASON_APP_STANDBY -> "aplicación en espera"
    JobParameters.STOP_REASON_USER -> "detención solicitada por el usuario o el sistema"
    JobParameters.STOP_REASON_SYSTEM_PROCESSING -> "carga, memoria o temperatura del sistema"
    JobParameters.STOP_REASON_ESTIMATED_APP_LAUNCH_TIME_CHANGED -> "reprogramación del sistema"
    JobParameters.STOP_REASON_TIMEOUT_ABANDONED -> "tarea sin respuesta al vencer el tiempo"
    else -> "interrupción del sistema ($stopReason)"
}

internal fun romDownloadStoppedMessage(stopReason: Int, willRetry: Boolean): String {
    val label = romDownloadStopReasonLabel(stopReason)
    val suffix = if (willRetry) "reintentando automáticamente desde los bytes guardados." else "pulsa Reintentar para continuar."
    return "Descarga detenida por $label · $suffix"
}

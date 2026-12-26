package tachiyomi.core.common.util.system

import logcat.LogPriority
import java.util.logging.Level
import java.util.logging.Logger

inline fun Any.logcat(
    priority: LogPriority = LogPriority.DEBUG,
    throwable: Throwable? = null,
    message: () -> String = { "" },
) {
    val logger = Logger.getLogger(this::class.java.simpleName.ifBlank { "ZenYomi" })
    val level = when (priority) {
        LogPriority.VERBOSE, LogPriority.DEBUG -> Level.FINE
        LogPriority.INFO -> Level.INFO
        LogPriority.WARN -> Level.WARNING
        LogPriority.ERROR, LogPriority.ASSERT -> Level.SEVERE
    }
    if (throwable != null) {
        logger.log(level, message(), throwable)
    } else {
        logger.log(level, message())
    }
}

package app.riynkk.repostudio.data

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR"),
    CRASH("CRASH")
}

data class AppLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val details: String? = null
)

object AppLogStore {
    private const val MAX_ENTRIES = 150
    private const val CRASH_FILE_NAME = "last_crash.txt"

    private val lock = Any()
    private val entries = ArrayDeque<AppLogEntry>()
    private var nextId = 1L
    private var crashHandlerInstalled = false

    fun record(
        level: LogLevel,
        tag: String,
        message: String,
        throwable: Throwable? = null
    ) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val details = throwable?.stackTraceToString()?.take(3000)
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(
                AppLogEntry(
                    id = nextId++,
                    timestamp = ts,
                    level = level,
                    tag = tag,
                    message = message.trim().ifEmpty { "(tanpa pesan)" },
                    details = details
                )
            )
        }
    }

    fun getEntries(): List<AppLogEntry> = synchronized(lock) {
        entries.toList().reversed()
    }

    fun clear(context: Context? = null) {
        synchronized(lock) { entries.clear() }
        context?.let {
            runCatching { File(it.filesDir, CRASH_FILE_NAME).delete() }
        }
    }

    fun installCrashHandler(context: Context) {
        val appCtx = context.applicationContext
        // Load previous crash if any
        runCatching {
            val f = File(appCtx.filesDir, CRASH_FILE_NAME)
            if (f.exists()) {
                val text = f.readText(Charsets.UTF_8).trim()
                if (text.isNotEmpty()) {
                    record(LogLevel.CRASH, "CrashGuard", "Crash dari sesi sebelumnya terdeteksi.", null)
                    synchronized(lock) {
                        val last = entries.removeLastOrNull()
                        if (last != null) {
                            entries.addLast(last.copy(details = text.take(4000)))
                        }
                    }
                }
                f.delete()
            }
        }
        synchronized(lock) {
            if (crashHandlerInstalled) return
            crashHandlerInstalled = true
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val f = File(appCtx.filesDir, CRASH_FILE_NAME)
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    f.writeText("[$stamp] Thread: ${thread.name}\n${throwable.stackTraceToString().take(4000)}", Charsets.UTF_8)
                }
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    fun buildReportText(
        appVersion: String = "2.1.0",
        customNote: String = ""
    ): String {
        val snapshot = getEntries()
        val sb = StringBuilder()
        sb.appendLine("### Laporan Bug RepoStudio")
        sb.appendLine("- **Versi:** $appVersion")
        sb.appendLine("- **Perangkat:** ${Build.MANUFACTURER} ${Build.MODEL}")
        sb.appendLine("- **Android:** ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("- **Total Log:** ${snapshot.size} (${snapshot.count { it.level == LogLevel.ERROR || it.level == LogLevel.CRASH }} error/crash)")
        if (customNote.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("**Deskripsi:**")
            sb.appendLine(customNote.trim())
        }
        sb.appendLine()
        sb.appendLine("**Log Terbaru:**")
        sb.appendLine("```")
        if (snapshot.isEmpty()) {
            sb.appendLine("(Belum ada log tercatat)")
        } else {
            snapshot.take(30).forEach { e ->
                sb.appendLine("[${e.timestamp}] ${e.level.label}/${e.tag}: ${e.message}")
                if (!e.details.isNullOrBlank()) {
                    sb.appendLine(e.details.lines().take(6).joinToString("\n"))
                }
            }
        }
        sb.appendLine("```")
        return sb.toString()
    }
}

package app.ururu.util

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LocalLogCollector {

    private const val LOG_DIR = "logs"
    private const val EVENTS_FILE = "ururu-events.log"
    private const val MAX_EVENTS_BYTES = 256 * 1024L
    private const val MAX_EXPORT_FILES = 5

    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val fileTimeFormat = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    private fun logDir(context: Context): File {
        val dir = context.getExternalFilesDir(LOG_DIR) ?: File(context.filesDir, LOG_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    @Synchronized
    fun recordEvent(context: Context, tag: String, message: String) {
        runCatching {
            val dir = logDir(context.applicationContext)
            val file = File(dir, EVENTS_FILE)
            if (file.exists() && file.length() > MAX_EVENTS_BYTES) {
                val backup = File(dir, "$EVENTS_FILE.1")
                if (backup.exists()) backup.delete()
                file.renameTo(backup)
            }
            val line = "${timeFormat.format(Date())} [$tag] $message\n"
            file.appendText(line)
        }
    }

    fun exportLogFile(context: Context): File {
        val appContext = context.applicationContext
        val dir = logDir(appContext)
        pruneOldExports(dir)

        val pkgInfo = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }.getOrNull()

        val outFile = File(dir, "ururu-log-${fileTimeFormat.format(Date())}.txt")
        outFile.bufferedWriter().use { writer ->
            writer.appendLine("=== Ururu Diagnostic Log ===")
            writer.appendLine("Time: ${timeFormat.format(Date())}")
            writer.appendLine("App: ${appContext.packageName} v${pkgInfo?.versionName ?: "?"} (${pkgInfo?.longVersionCode ?: 0})")
            writer.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            writer.appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            writer.appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
            writer.appendLine()

            val eventsFile = File(dir, EVENTS_FILE)
            if (eventsFile.exists()) {
                writer.appendLine("=== Recent Ururu Events ===")
                writer.appendLine(eventsFile.readText())
                writer.appendLine()
            }

            writer.appendLine("=== Crash Buffer (logcat -b crash) ===")
            writer.appendLine(runLogcat("logcat", "-d", "-b", "crash", "-t", "300", "-v", "threadtime"))
            writer.appendLine()

            writer.appendLine("=== Main Logcat (last 1500 lines) ===")
            writer.appendLine(runLogcat("logcat", "-d", "-t", "1500", "-v", "threadtime"))
        }
        return outFile
    }

    fun shareLogFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, file.name))
    }

    private fun runLogcat(vararg cmd: String): String {
        return runCatching {
            val proc = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            proc.inputStream.bufferedReader().use { it.readText() }
        }.getOrElse { "logcat unavailable: ${it.message}" }
    }

    private fun pruneOldExports(dir: File) {
        val exports = dir.listFiles { f ->
            f.isFile && f.name.startsWith("ururu-log-") && f.name.endsWith(".txt")
        }?.sortedByDescending { it.lastModified() } ?: return
        exports.drop(MAX_EXPORT_FILES - 1).forEach { it.delete() }
    }
}

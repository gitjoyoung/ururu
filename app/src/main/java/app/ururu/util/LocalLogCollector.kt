package app.ururu.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LocalLogCollector {

    private const val LOG_DIR = "logs"
    private const val PUBLIC_SUBDIR = "UruruLogs"
    private const val EVENTS_FILE = "ururu-events.log"
    private const val MAX_EVENTS_BYTES = 256 * 1024L

    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val fileTimeFormat = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    data class ExportedLog(
        val fileName: String,
        val displayPath: String,
        val shareUri: Uri,
        val content: String
    )

    private fun privateLogDir(context: Context): File {
        val dir = File(context.filesDir, LOG_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    @Synchronized
    fun recordEvent(context: Context, tag: String, message: String) {
        runCatching {
            val dir = privateLogDir(context.applicationContext)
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

    fun exportLogFile(context: Context): ExportedLog {
        val appContext = context.applicationContext
        val fileName = "ururu-log-${fileTimeFormat.format(Date())}.txt"
        val content = buildLogContent(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_SUBDIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return ExportedLog(
                        fileName = fileName,
                        displayPath = "Download/$PUBLIC_SUBDIR/$fileName",
                        shareUri = uri,
                        content = content
                    )
                } catch (_: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                }
            }
        }

        @Suppress("DEPRECATION")
        val publicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            PUBLIC_SUBDIR
        )
        if (!publicDir.exists()) {
            publicDir.mkdirs()
        }
        val outFile = File(publicDir, fileName)
        outFile.writeText(content)
        val shareUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            outFile
        )
        return ExportedLog(
            fileName = fileName,
            displayPath = "Download/$PUBLIC_SUBDIR/$fileName",
            shareUri = shareUri,
            content = content
        )
    }

    fun copyLogToClipboard(context: Context, exported: ExportedLog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            ?: return
        val maxChars = 120_000
        val text = if (exported.content.length > maxChars) {
            exported.content.takeLast(maxChars)
        } else {
            exported.content
        }
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(exported.fileName, text))
    }

    fun shareLogFile(context: Context, exported: ExportedLog) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, exported.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, exported.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, exported.fileName))
    }

    private fun buildLogContent(appContext: Context): String {
        val pkgInfo = runCatching {
            appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        }.getOrNull()
        val sb = StringBuilder()
        sb.appendLine("=== Ururu Diagnostic Log ===")
        sb.appendLine("Time: ${timeFormat.format(Date())}")
        sb.appendLine("App: ${appContext.packageName} v${pkgInfo?.versionName ?: "?"} (${pkgInfo?.longVersionCode ?: 0})")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        sb.appendLine()

        val eventsFile = File(privateLogDir(appContext), EVENTS_FILE)
        if (eventsFile.exists()) {
            sb.appendLine("=== Recent Ururu Events ===")
            sb.appendLine(eventsFile.readText())
            sb.appendLine()
        }

        sb.appendLine("=== Crash Buffer (logcat -b crash) ===")
        sb.appendLine(runLogcat("logcat", "-d", "-b", "crash", "-t", "300", "-v", "threadtime"))
        sb.appendLine()

        sb.appendLine("=== Main Logcat (last 1500 lines) ===")
        sb.appendLine(runLogcat("logcat", "-d", "-t", "1500", "-v", "threadtime"))
        return sb.toString()
    }

    private fun runLogcat(vararg cmd: String): String {
        return runCatching {
            val proc = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            proc.inputStream.bufferedReader().use { it.readText() }
        }.getOrElse { "logcat unavailable: ${it.message}" }
    }
}

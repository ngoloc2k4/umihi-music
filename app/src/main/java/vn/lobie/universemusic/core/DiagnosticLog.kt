package vn.lobie.universemusic.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import vn.lobie.universemusic.BuildConfig
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.helpers.LogHelper
import java.io.File
import kotlin.time.Clock

object DiagnosticLog {
    const val DIAGNOSTIC_BUILD_TYPE = "diagnostic"
    private const val FILE_NAME = "diagnostic.txt"
    private const val MAX_FILE_SIZE = 5L * 1024 * 1024 // 5 MB


    private lateinit var logFile: File

    fun initialize(context: Context) {
        // Enabled in every build: beta testers need a way to send
        // logs without a special diagnostic APK. The file stays in
        // app-private storage and is only shared by the user.
        logFile = File(context.filesDir, FILE_NAME)
        installCrashHandler()
        write(
            "INFO",
            "Universe Music ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE}) " +
                "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) " +
                "${Build.MANUFACTURER} ${Build.MODEL}"
        )
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            write(
                "CRASH",
                "Uncaught on ${thread.name}:\n" +
                    throwable.stackTraceToString()
            )
            previous?.uncaughtException(thread, throwable)
        }
    }

    @Synchronized
    fun write(level: String, message: String) {
        if (!::logFile.isInitialized) {
            return
        }

        try {
            rotateIfNeeded()

            logFile.appendText(
                "${Clock.System.now()} [$level] $message\n"
            )
        } catch (_: Exception) {
        }
    }

    fun readAll(): String {
        if (!::logFile.isInitialized || !logFile.exists()) return ""
        return try {
            logFile.readText()
        } catch (_: Exception) {
            ""
        }
    }

    fun getLastLines(lineCount: Int = 200): String {
        if (!::logFile.isInitialized || !logFile.exists()) {
            return ""
        }

        return try {
            logFile.useLines { lines ->
                lines.toList().takeLast(lineCount).joinToString("\n")
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun share(context: Context) {
        try {
            val exportDir = File(context.cacheDir, "updates")
            exportDir.mkdirs()
            val exportFile = File(exportDir, logFile.name)
            logFile.inputStream().use { input ->
                exportFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(logFile.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(
                sendIntent,
                context.getString(R.string.export_logs)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(chooser)
        } catch (ex: Exception) {
            LogHelper.printe(
                message = "Failed to share the diagnostics log",
                exception = ex
            )
        }
    }

    @Synchronized
    fun clear() {
        if (!::logFile.isInitialized) {
            return
        }

        try {
            logFile.delete()
        } catch (_: Exception) {
        }
    }

    private fun rotateIfNeeded() {
        if (logFile.exists() && logFile.length() >= MAX_FILE_SIZE) {
            val backupFile = File(
                logFile.parentFile,
                "diagnostic.old.log"
            )

            backupFile.delete()
            logFile.renameTo(backupFile)
        }
    }
}
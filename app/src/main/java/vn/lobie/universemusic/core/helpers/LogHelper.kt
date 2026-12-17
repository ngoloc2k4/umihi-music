package vn.lobie.universemusic.core.helpers

import android.util.Log
import vn.lobie.universemusic.core.DiagnosticLog

object LogHelper {
    const val TAG = "UniversePrint"

    fun printd(message: String, tag: String = TAG) {
        Log.d(tag, message)
        DiagnosticLog.write("DEBUG", message)
    }

    fun printw(message: String, tag: String = TAG) {
        Log.w(tag, message)
        DiagnosticLog.write("WARN", message)
    }


    fun printe(message: String, tag: String = TAG, exception: Exception? = null) {
        Log.e(tag, message, exception)
        DiagnosticLog.write(
            "ERROR",
            if (exception != null) {
                "$message\n${exception.stackTraceToString()}"
            } else {
                message
            }
        )
    }
}

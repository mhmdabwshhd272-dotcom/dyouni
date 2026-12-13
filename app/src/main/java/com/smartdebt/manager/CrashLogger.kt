package com.smartdebt.manager

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore

/** Saves uncaught exceptions to the Downloads folder (Android 10+). */
object CrashLogger {
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, "crash_${System.currentTimeMillis()}.txt")
                        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    }
                    val resolver = context.contentResolver
                    resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                        resolver.openOutputStream(uri)?.use {
                            it.write(error.stackTraceToString().toByteArray())
                        }
                    }
                }
            }
            previous?.uncaughtException(thread, error)
        }
    }
}

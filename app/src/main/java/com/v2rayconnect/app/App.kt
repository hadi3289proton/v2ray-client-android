package com.v2rayconnect.app

import android.app.Application
import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        // ثبت گزارش‌گیر کرش: آخرین خطای برنامه در فایل ذخیره می‌شود تا از داخل
        // برنامه (منو → «ارسال گزارش خطا») قابل مشاهده و ارسال باشد.
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrash(throwable, thread.name) }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrash(t: Throwable, threadName: String) {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.appendLine("==== crash @ $time (thread=$threadName) ====")
        sb.appendLine(Log.getStackTraceString(t))
        val f = File(filesDir, CRASH_FILE)
        var old = if (f.exists()) f.readText() else ""
        if (old.length > MAX_LOG_LEN) old = old.substring(old.length - MAX_LOG_LEN / 2)
        f.writeText(old + sb.toString())
    }

    /** خواندن گزارش کرش (برای نمایش/اشتراک‌گذاری) */
    fun readCrashLog(): String? {
        val f = File(filesDir, CRASH_FILE)
        return if (f.exists() && f.length() > 0) f.readText() else null
    }

    /** پاک کردن گزارش */
    fun clearCrashLog() {
        runCatching { File(filesDir, CRASH_FILE).delete() }
    }

    companion object {
        const val CRASH_FILE = "crash_log.txt"
        private const val MAX_LOG_LEN = 32_000

        /** دسترسی ساده از اکتیویتی‌ها */
        fun readCrashLogFrom(context: Context): String? =
            (context.applicationContext as? App)?.readCrashLog()
    }
}

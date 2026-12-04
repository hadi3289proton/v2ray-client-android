package com.v2rayconnect.app.util

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * تست تأخیر سبک: زمان اتصال TCP واقعی به آدرس:پورت سرور.
 * (بدون نیاز به اجرای هسته و روی همه‌ی سرورها قابل استفاده است.)
 */
object PingTester {

    suspend fun tcpPing(
        address: String,
        port: Int,
        timeoutMs: Int = 4000
    ): Int? = withContext(Dispatchers.IO) {
        runCatching {
            val socket = Socket()
            val t0 = SystemClock.elapsedRealtime()
            socket.connect(InetSocketAddress(address, port), timeoutMs)
            val elapsed = (SystemClock.elapsedRealtime() - t0).toInt()
            socket.close()
            elapsed
        }.getOrNull()
    }
}

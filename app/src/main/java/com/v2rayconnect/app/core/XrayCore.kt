package com.v2rayconnect.app.core

import android.util.Log
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray

/**
 * پوشه‌ی واحد دور تمام فراخوانی‌های هسته‌ی Xray (کتابخانه libv2ray).
 *
 * API مورد استفاده، API جدید مخزن 2dust/AndroidLibXrayLite است:
 *   - Libv2ray.checkVersionX()
 *   - Libv2ray.newCoreController(handler)
 *   - controller.startLoop(configJson, tunFd)
 *   - controller.stopLoop()
 *   - Libv2ray.measureOutboundDelay(configJson, url)
 *
 * اگر نسخه‌ی AAR شما API متفاوتی دارد، فقط همین فایل را ویرایش کنید.
 */
object XrayCore {

    private const val TAG = "XrayCore"

    @Volatile
    private var controller: CoreController? = null

    val isRunning: Boolean
        get() = controller != null

    fun versionX(): String = runCatching {
        Libv2ray.checkVersionX()
    }.getOrDefault("xray")

    /**
     * اجرای هسته با کانفیگ داده‌شده.
     * @param tunFd فایل‌دیسکریپتور اینترفیس VPN؛ در حالت بدون VPN از -1 استفاده کنید.
     */
    fun start(config: String, tunFd: Int): Boolean {
        return try {
            stop()
            val ctl = Libv2ray.newCoreController(object : CoreCallbackHandler {
                override fun startup(): Long = 0
                override fun shutdown(): Long = 0
                override fun onEmitStatus(level: Long, message: String?): Long = 0
            })
            ctl.startLoop(config, tunFd)
            controller = ctl
            Log.i(TAG, "xray core started (core=${versionX()})")
            true
        } catch (e: Exception) {
            Log.e(TAG, "xray core start failed", e)
            false
        }
    }

    fun stop() {
        controller?.let {
            runCatching { it.stopLoop() }
                .onFailure { Log.w(TAG, "stopLoop: ${it.message}") }
        }
        controller = null
    }

    /**
     * اندازه‌گیری تأخیر واقعی از طریق هسته با یک کانفیگ موقت.
     * خروجی: میلی‌ثانیه یا null در صورت خطا.
     */
    fun measureOutboundDelay(config: String, url: String = "https://www.gstatic.com/generate_204"): Int? {
        return runCatching {
            Libv2ray.measureOutboundDelay(config, url).toInt()
        }.getOrNull()
    }
}

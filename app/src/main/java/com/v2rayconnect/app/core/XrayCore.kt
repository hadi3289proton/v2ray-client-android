package com.v2rayconnect.app.core

import android.content.Context
import android.util.Log
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.util.UUID

/**
 * پوشه‌ی واحد دور تمام فراخوانی‌های هسته‌ی Xray (کتابخانه libv2ray).
 *
 * API مورد استفاده، API مخزن 2dust/AndroidLibXrayLite:
 *   - Libv2ray.initCoreEnv(assetPath, xudpKey)   → یک‌بار در شروع
 *   - Libv2ray.checkVersionX()
 *   - Libv2ray.newCoreController(handler)
 *   - controller.startLoop(configJson, tunFd)    → tunFd = fd اینترفیس TUN یا -1
 *   - controller.stopLoop()
 */
object XrayCore {

    private const val TAG = "XrayCore"

    @Volatile
    private var controller: CoreController? = null

    @Volatile
    private var envInitialized = false

    val isRunning: Boolean
        get() = controller != null

    fun versionX(): String = runCatching {
        Libv2ray.checkVersionX()
    }.getOrDefault("xray")

    /**
     * مقداردهی اولیه‌ی محیط هسته (مسیر assetها و کلید XUDP).
     * باید قبل از ساخت اولین کنترلر صدا زده شود.
     */
    fun initEnv(context: Context) {
        if (envInitialized) return
        synchronized(this) {
            if (envInitialized) return
            runCatching {
                val assetPath = context.filesDir.absolutePath
                Libv2ray.initCoreEnv(assetPath, UUID.randomUUID().toString())
                Log.i(TAG, "core env initialized (assets=$assetPath)")
            }.onFailure { Log.w(TAG, "initCoreEnv failed: ${it.message}") }
            envInitialized = true
        }
    }

    /**
     * اجرای هسته با کانفیگ داده‌شده.
     * @param tunFd فایل‌دیسکریپتور اینترفیس VPN؛ در حالت بدون VPN از -1 استفاده کنید.
     *
     * نکته: Throwable گرفته می‌شود نه Exception — چون خطاهای سطح JVM
     * (مثل UnsatisfiedLinkError در بارگذاری کتابخانه‌ی نیتیو) هم باید
     * به‌صورت کنترل‌شده مدیریت شوند و برنامه کرش نکند.
     */
    fun start(context: Context, config: String, tunFd: Int): Boolean {
        return try {
            initEnv(context)
            stop()
            val ctl = Libv2ray.newCoreController(object : CoreCallbackHandler {
                override fun startup(): Long = 0
                override fun shutdown(): Long = 0
                override fun onEmitStatus(level: Long, message: String?): Long {
                    Log.i(TAG, "core status: $message")
                    return 0
                }
            })
            ctl.startLoop(config, tunFd)
            controller = ctl
            Log.i(TAG, "xray core started (core=${versionX()})")
            true
        } catch (t: Throwable) {
            Log.e(TAG, "xray core start failed", t)
            lastStartError = t.message ?: t.javaClass.simpleName
            false
        }
    }

    /** آخرین خطای شروع هسته (برای نمایش به کاربر) */
    @Volatile
    var lastStartError: String? = null
        private set

    fun stop() {
        controller?.let {
            runCatching { it.stopLoop() }
                .onFailure { Log.w(TAG, "stopLoop: ${it.message}") }
        }
        controller = null
    }
}

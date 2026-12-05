package com.v2rayconnect.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.v2rayconnect.app.R
import com.v2rayconnect.app.core.ConfigBuilder
import com.v2rayconnect.app.core.XrayCore
import com.v2rayconnect.app.data.ProfileStore
import com.v2rayconnect.app.ui.MainActivity

/**
 * سرویس VPN واقعی اندروید:
 *  ۱) اینترفیس TUN با VpnService.Builder ساخته می‌شود.
 *  ۲) فایل‌دیسکریپتور TUN به هسته‌ی Xray داده می‌شود (startLoop).
 *  ۳) هسته ترافیک را به سمت سرور پروکسی می‌کند.
 *
 * تمام مسیر اتصال در ترد پس‌زمینه و داخل try/catch اجرا می‌شود تا
 * هیچ استثنایی برنامه را نبندد؛ در صورت خطا وضعیت ERROR اعلام می‌شود.
 */
class XrayVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "com.v2rayconnect.app.action.CONNECT"
        const val ACTION_DISCONNECT = "com.v2rayconnect.app.action.DISCONNECT"

        const val ACTION_STATE_CHANGED = "com.v2rayconnect.app.action.STATE_CHANGED"
        const val EXTRA_STATE = "state"
        const val EXTRA_MESSAGE = "message"

        const val STATE_DISCONNECTED = "disconnected"
        const val STATE_CONNECTING = "connecting"
        const val STATE_CONNECTED = "connected"
        const val STATE_ERROR = "error"

        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "vpn_channel"
        private const val MTU = 8500
        private const val TAG = "XrayVpnService"

        @Volatile
        var currentState: String = STATE_DISCONNECTED
            private set
    }

    private var tunFd: Int = -1

    @Volatile
    private var connecting = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                shutdownCore()
                setState(STATE_DISCONNECTED)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                connectSafely()
                return START_STICKY
            }
        }
    }

    /** اجرای اتصال در ترد پس‌زمینه با مدیریت کامل خطا */
    private fun connectSafely() {
        if (connecting || currentState == STATE_CONNECTED) {
            Log.i(TAG, "connect already in progress / connected")
            return
        }
        connecting = true
        // نوتیفیکیشن فور‌گراوند باید بلافاصله شروع شود (الزام اندروید ۱۲+)
        startForegroundNotification(getString(R.string.status_connecting))
        Thread {
            val err = try {
                doConnect()
                null
            } catch (t: Throwable) {
                Log.e(TAG, "connect failed", t)
                t.message ?: t.javaClass.simpleName
            }
            if (err != null) {
                shutdownCore()
                setState(STATE_ERROR, err)
                stopSelf()
            }
        }.start()
    }

    /** @return null در صورت موفقیت، در غیر این صورت پیام خطا */
    private fun doConnect() {
        setState(STATE_CONNECTING)
        val profile = ProfileStore(this).selectedProfile()
        if (profile == null) {
            setState(STATE_DISCONNECTED)
            stopSelf()
            return
        }

        // ۱) ساخت TUN — establish() ممکن است به‌جای null استثنا هم بدهد
        val pfd: ParcelFileDescriptor? = try {
            establishVpn()
        } catch (t: Throwable) {
            Log.e(TAG, "establish() threw", t)
            null
        }
        if (pfd == null) {
            Log.e(TAG, "establish() failed")
            throw IllegalStateException(getString(R.string.error_establish))
        }
        tunFd = pfd.detachFd()

        // ۲) ساخت کانفیگ و اجرای هسته
        val config = try {
            ConfigBuilder.build(profile)
        } catch (t: Throwable) {
            throw IllegalStateException("config build failed: ${t.message}", t)
        }
        val ok = XrayCore.start(this, config, tunFd)
        if (!ok) {
            throw IllegalStateException(
                XrayCore.lastStartError ?: getString(R.string.error_core_start)
            )
        }

        setState(STATE_CONNECTED)
        updateNotification(getString(R.string.status_connected))
        connecting = false
    }

    private fun establishVpn(): ParcelFileDescriptor? {
        val configIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(MTU)
            .addAddress("26.26.26.1", 24)
            .addDnsServer("1.1.1.1")
            .addDnsServer("8.8.8.8")
            .addRoute("0.0.0.0", 0)
            .setConfigureIntent(configIntent)
            .establish()
    }

    /** بستن هسته و TUN */
    private fun shutdownCore() {
        connecting = false
        XrayCore.stop()
        if (tunFd >= 0) {
            runCatching { ParcelFileDescriptor.adoptFd(tunFd).close() }
            tunFd = -1
        }
    }

    override fun onRevoke() {
        // وقتی کاربر یا سیستم VPN را قطع می‌کند
        shutdownCore()
        setState(STATE_DISCONNECTED)
        stopSelf()
    }

    override fun onDestroy() {
        shutdownCore()
        if (currentState == STATE_CONNECTED || currentState == STATE_CONNECTING) {
            setState(STATE_DISCONNECTED)
        }
        super.onDestroy()
    }

    // ---------- state / notification ----------

    private fun setState(state: String, message: String? = null) {
        currentState = state
        val broadcast = Intent(ACTION_STATE_CHANGED).setPackage(packageName)
            .putExtra(EXTRA_STATE, state)
        if (message != null) broadcast.putExtra(EXTRA_MESSAGE, message)
        sendBroadcast(broadcast)
    }

    private fun startForegroundNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = buildNotification(text)
        when {
            android.os.Build.VERSION.SDK_INT >= 34 ->
                startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            android.os.Build.VERSION.SDK_INT >= 29 ->
                startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else -> startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }
}

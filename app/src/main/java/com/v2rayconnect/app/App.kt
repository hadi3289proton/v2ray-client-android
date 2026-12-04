package com.v2rayconnect.app

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // هسته‌ی Xray هنگام اولین اتصال مقداردهی می‌شود (XrayCore.kt)
    }
}

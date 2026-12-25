package com.rrrrrude.bettercolor

import android.app.Application
import com.rrrrrude.bettercolor.data.AppLogs
import com.rrrrrude.bettercolor.data.AppRestarter
import com.rrrrrude.bettercolor.data.AppSettings
import com.rrrrrude.bettercolor.data.FrameworkConnection

class BetterColorApplication : Application() {
    val logs by lazy { AppLogs(this) }
    val settings by lazy { AppSettings(this, logs) }
    val framework by lazy { FrameworkConnection(logs, settings) }
    internal val appRestarter by lazy { AppRestarter(this, logs) }

    override fun onCreate() {
        super.onCreate()
        logs.info("BetterColor ${BuildConfig.VERSION_NAME} started")
        logs.debug("Application process started")
        framework.connect()
    }
}

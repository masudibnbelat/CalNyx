package com.calnyx.app.core

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.calnyx.app.data.AppDatabase
import java.util.Locale

class CalNyxApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    // ENGLISH BY DEFAULT (2026-12-21): the app is English-only,
    // whatever language the phone is set to. Without this, a
    // phone set to a comma-decimal language (e.g. Catalan) made
    // the calculator print "2.6+1.3 = 3,9" - String.format and
    // friends follow the device locale, not the app language.
    // Setting the default locale here, before any activity or
    // service runs, keeps numbers, dates and text English
    // everywhere. Number formatting that matters also pins
    // Locale.US explicitly at the call site.
    override fun attachBaseContext(base: Context) {
        Locale.setDefault(Locale.ENGLISH)
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.ENGLISH)
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(Locale.ENGLISH)
    }
}

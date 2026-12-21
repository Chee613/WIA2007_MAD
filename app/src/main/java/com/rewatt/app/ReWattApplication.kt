package com.rewatt.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.firebase.FirebaseApp
import com.rewatt.app.core.AppGraph
import com.rewatt.app.core.LocaleManager
import com.rewatt.app.security.SirenVolume
import com.rewatt.app.telemetry.TemperatureAdjust

class ReWattApplication : Application() {
    lateinit var appGraph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        TemperatureAdjust.init(this)
        SirenVolume.init(this)
        appGraph = AppGraph(this)

        // Default the app to English until the user explicitly picks a language in Settings,
        // regardless of the device's system locale (we don't auto-switch to Malay).
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LocaleManager.ENGLISH))
        }
    }
}


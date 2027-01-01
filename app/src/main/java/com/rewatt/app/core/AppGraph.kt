package com.rewatt.app.core

import android.content.Context
import com.rewatt.app.data.AppSettings

class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    /** Room name and debug mode. */
    val appSettings: AppSettings by lazy {
        AppSettings(appContext)
    }
}

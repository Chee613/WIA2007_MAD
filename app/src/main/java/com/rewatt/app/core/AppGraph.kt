package com.rewatt.app.core

import android.content.Context
import com.rewatt.app.data.AppSettings
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.RoomAlerts
import com.rewatt.app.energy.TelegramAlerter

class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    /** Room name and debug mode. */
    val appSettings: AppSettings by lazy {
        AppSettings(appContext)
    }

    /** Room lights and occupancy monitor (camera only) with worker alerts; ticked by SensorViewModel. */
    val lightsController: LightsController by lazy {
        LightsController()
    }

    /** Sends energy-waste alerts to the facility worker on Telegram. */
    val telegramAlerter: TelegramAlerter by lazy {
        TelegramAlerter(appContext)
    }

    /** Formatted room alerts (energy waste, intruder, test) to every Telegram subscriber. */
    val roomAlerts: RoomAlerts by lazy {
        RoomAlerts(telegramAlerter, lightsController, perceptionStateHolder, securityStateHolder, appSettings, liveHeadcount)
    }
}

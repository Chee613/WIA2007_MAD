package com.rewatt.app.core

import android.content.Context
import com.rewatt.app.data.AuthRepository
import com.rewatt.app.data.AppSettings
import com.rewatt.app.energy.EnergyStateHolder
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.RoomAlerts
import com.rewatt.app.energy.TelegramAlerter
import com.rewatt.app.perception.LiveHeadcount
import com.rewatt.app.perception.LivePreviewHub
import com.rewatt.app.perception.PerceptionStateHolder
import com.rewatt.app.perception.YoloDetector
import com.rewatt.app.security.SecuritySettings
import com.rewatt.app.security.SecurityStateHolder

class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val authRepository: AuthRepository by lazy {
        AuthRepository(appContext)
    }

    /** Room name and debug mode. */
    val appSettings: AppSettings by lazy {
        AppSettings(appContext)
    }

    val perceptionStateHolder: PerceptionStateHolder by lazy {
        PerceptionStateHolder()
    }

    /** The one YOLO model: loaded and closed by CameraCaptureService, shared with the live headcount. */
    @Volatile
    var yoloDetector: YoloDetector? = null

    val liveHeadcount: LiveHeadcount by lazy {
        LiveHeadcount(detectorProvider = { yoloDetector }, stateHolder = perceptionStateHolder)
    }

    // ── Energy (motion → photo → YOLO occupancy, live camera view) ──
    val livePreviewHub: LivePreviewHub by lazy {
        LivePreviewHub()
    }

    val energyStateHolder: EnergyStateHolder by lazy {
        EnergyStateHolder()
    }

    val securitySettings: SecuritySettings by lazy {
        SecuritySettings(appContext)
    }

    val securityStateHolder: SecurityStateHolder by lazy {
        SecurityStateHolder(initialArmed = securitySettings.armed)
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

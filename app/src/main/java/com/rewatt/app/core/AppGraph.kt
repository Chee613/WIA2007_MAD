package com.rewatt.app.core

import android.content.Context
import com.rewatt.app.data.AuthRepository
import com.rewatt.app.data.MqttSyncRepository
import com.rewatt.app.data.ReWattDatabase
import com.rewatt.app.data.TelemetryRepository
import com.rewatt.app.data.WeatherRepository
import com.rewatt.app.energy.EnergyStateHolder
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.TelegramAlerter
import com.rewatt.app.energy.RoomAlerts
import com.rewatt.app.perception.LiveHeadcount
import com.rewatt.app.perception.LivePreviewHub
import com.rewatt.app.perception.PerceptionStateHolder
import com.rewatt.app.perception.YoloDetector
import com.rewatt.app.security.AlarmOutputs
import com.rewatt.app.security.DeterrentVoice
import com.rewatt.app.security.FaceRecognizer
import com.rewatt.app.security.FamilyFaceStore
import com.rewatt.app.security.IntrusionAlarm
import com.rewatt.app.security.IntrusionNotifier
import com.rewatt.app.security.SecurityEventStore
import com.rewatt.app.security.SecuritySettings
import com.rewatt.app.security.SecurityStateHolder
import com.rewatt.app.security.SecurityTestCheck
import com.rewatt.app.security.TorchRouter

class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val authRepository: AuthRepository by lazy {
        AuthRepository(appContext)
    }

    val database: ReWattDatabase by lazy {
        ReWattDatabase.create(appContext)
    }

    val mqttSyncRepository: MqttSyncRepository by lazy {
        MqttSyncRepository(appContext)
    }

    val telemetryRepository: TelemetryRepository by lazy {
        TelemetryRepository(
            telemetryDao = database.telemetryDao(),
        )
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(appContext)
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
        RoomAlerts(telegramAlerter, lightsController, perceptionStateHolder, securityStateHolder, mqttSyncRepository, liveHeadcount)
    }

    // ── CCTV (security camera) ──
    val securitySettings: SecuritySettings by lazy {
        SecuritySettings(appContext)
    }

    val securityStateHolder: SecurityStateHolder by lazy {
        SecurityStateHolder(initialArmed = securitySettings.armed)
    }

    val familyFaceStore: FamilyFaceStore by lazy {
        FamilyFaceStore(appContext)
    }

    val securityEventStore: SecurityEventStore by lazy {
        SecurityEventStore(appContext)
    }

    val faceRecognizer: FaceRecognizer by lazy {
        FaceRecognizer(appContext, familyFaceStore)
    }

    val intrusionNotifier: IntrusionNotifier by lazy {
        IntrusionNotifier(appContext)
    }

    val deterrentVoice: DeterrentVoice by lazy {
        DeterrentVoice(appContext)
    }

    val securityTestCheck: SecurityTestCheck by lazy {
        SecurityTestCheck(appContext, faceRecognizer, securitySettings, securityStateHolder)
    }

    /** Siren / volume / vibration / strobe used by the intruder alarm. */
    val alarmOutputs: AlarmOutputs by lazy {
        AlarmOutputs(appContext)
    }

    val intrusionAlarm: IntrusionAlarm by lazy {
        IntrusionAlarm(securityStateHolder, intrusionNotifier, deterrentVoice, alarmOutputs)
    }

    // Torch for the alarm strobe (goes through CameraX while the camera service holds the camera).
    val torchRouter: TorchRouter by lazy {
        TorchRouter(appContext, livePreviewHub)
    }
}

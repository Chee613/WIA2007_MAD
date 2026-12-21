package com.rewatt.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Preview
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rewatt.app.data.UserRole
import com.rewatt.app.perception.CaptureStartSource
import com.rewatt.app.perception.PerceptionViewModel
import com.rewatt.app.perception.PerceptionViewModelFactory
import com.rewatt.app.security.InAppAlarmOverlay
import com.rewatt.app.ui.auth.AccountMenu
import com.rewatt.app.ui.auth.AuthScreen
import com.rewatt.app.ui.auth.AuthState
import com.rewatt.app.ui.auth.AuthViewModel
import com.rewatt.app.ui.auth.AuthViewModelFactory
import com.rewatt.app.ui.auth.UsersSection
import com.rewatt.app.ui.SetupGuideDialog
import com.rewatt.app.ui.security.SecuritySettingsSection
import com.rewatt.app.ui.security.SecurityHistorySection
import com.rewatt.app.ui.security.SecuritySidePanel
import com.rewatt.app.ui.security.SecurityViewModel
import com.rewatt.app.ui.security.SecurityViewModelFactory
import com.rewatt.app.ui.sensor.SecurityTabParts
import com.rewatt.app.ui.sensor.SensorScreen
import com.rewatt.app.ui.sensor.SensorViewModel
import com.rewatt.app.ui.sensor.SensorViewModelFactory
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.rewatt.app.ui.sensor.SirenVolumeSection
import com.rewatt.app.ui.sensor.TelegramSettingsSection
import androidx.compose.runtime.Composable
import com.rewatt.app.ui.sensor.TemperatureAdjustSection
import com.rewatt.app.usb.UsbConnectionStatus
import com.rewatt.app.ui.theme.ReWattTheme
import com.rewatt.app.usb.UsbSentinelService

class MainActivity : AppCompatActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            startUsbService()
        }
    private val perceptionPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val cameraGranted = permissions[Manifest.permission.CAMERA] == true ||
                hasPermission(Manifest.permission.CAMERA)
            perceptionViewModel.setPermissionState(cameraGranted)
            if (cameraGranted) {
                perceptionViewModel.startPerception(pendingCaptureSource ?: CaptureStartSource.Manual)
            }
            pendingCaptureSource = null
        }

    private var pendingCaptureSource: CaptureStartSource? = null

    // CCTV: arming needs the camera; the microphone is optional (clips are silent without it).
    private val securityArmPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasPermission(Manifest.permission.CAMERA)) securityViewModel.arm()
        }
    private val securityCameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val securityViewModel: SecurityViewModel by viewModels {
        SecurityViewModelFactory(
            appContext = applicationContext,
            graph = (application as ReWattApplication).appGraph,
        )
    }

    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as ReWattApplication).appGraph.authRepository)
    }

    private val sensorViewModel: SensorViewModel by viewModels {
        val graph = (application as ReWattApplication).appGraph
        SensorViewModelFactory(
            appContext = applicationContext,
            telemetryRepository = graph.telemetryRepository,
            mqttRepository = graph.mqttSyncRepository,
            perceptionStateHolder = graph.perceptionStateHolder,
            lightsController = graph.lightsController,
            telegram = graph.telegramAlerter,
            liveHeadcount = graph.liveHeadcount,
        )
    }

    private val perceptionViewModel: PerceptionViewModel by viewModels {
        PerceptionViewModelFactory(
            appContext = applicationContext,
            stateHolder = (application as ReWattApplication).appGraph.perceptionStateHolder,
        )
    }

    /**
     * Debug builds only, for testing from a laptop without touching the phone:
     * `--ez front_camera true` puts the live view on the front camera;
     * `--ez test_alarm true` sounds a TEST intruder alarm after 4 s (once the camera is up).
     */
    private fun debugTestHooks() {
        if (!BuildConfig.DEBUG) return
        val graph = (application as ReWattApplication).appGraph
        if (intent.getBooleanExtra("front_camera", false) && !graph.livePreviewHub.frontCamera.value) {
            graph.livePreviewHub.toggleCamera()
        }
        if (intent.getBooleanExtra("test_alarm", false)) {
            lifecycleScope.launch {
                delay(4_000)
                securityViewModel.testAlarm()
            }
        }
        // Opens the newest event's report (use with open_tab security).
        if (intent.getBooleanExtra("open_report", false)) com.rewatt.app.ui.security.DebugOpenReport.pending = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Worker alerts are on every time the app is opened; a rotation keeps the user's choice.
        if (savedInstanceState == null) {
            (application as ReWattApplication).appGraph.lightsController.setAlertsOn(true)
        }
        requestNotificationPermissionIfNeeded()
        perceptionViewModel.setPermissionState(
            cameraGranted = hasPermission(Manifest.permission.CAMERA),
        )
        // Security starts DISARMED every time the app is opened (the user arms it on the SECURITY tab).
        // A rotation keeps whatever the user chose.
        if (savedInstanceState == null && (application as ReWattApplication).appGraph.securitySettings.armed) {
            securityViewModel.disarm()
        }
        // ENERGY tab: the live camera view and the motion → photo → YOLO occupancy flow need the
        // camera service, so start it whenever the app opens (only if the camera is already allowed).
        if (hasPermission(Manifest.permission.CAMERA)) {
            perceptionViewModel.startPerception(CaptureStartSource.Auto)
        }
        if (savedInstanceState == null) debugTestHooks()

        setContent {
            ReWattTheme {
                val uiState by sensorViewModel.uiState.collectAsStateWithLifecycle()
                val securityState by securityViewModel.state.collectAsStateWithLifecycle()
                val appGraph = (application as ReWattApplication).appGraph
                val energyState by appGraph.energyStateHolder.state.collectAsStateWithLifecycle()
                val lightsState by appGraph.lightsController.state.collectAsStateWithLifecycle()
                val previewZoom by appGraph.livePreviewHub.zoomRatio.collectAsStateWithLifecycle()
                val onLivePreviewSurface: (Preview.SurfaceProvider, Boolean) -> Unit = { provider, attached ->
                    if (attached) appGraph.livePreviewHub.attach(provider) else appGraph.livePreviewHub.detach(provider)
                }
                // The Quick Setup Guide opens by itself the first time the app is launched.
                val appPrefs = remember { getSharedPreferences(APP_PREFS, MODE_PRIVATE) }
                var showSetupGuide by remember { mutableStateOf(!appPrefs.getBoolean(KEY_SETUP_GUIDE_SEEN, false)) }
                val temperatureSection: @Composable () -> Unit = {
                    // Previews against the module's own reading (none when it isn't attached).
                    val moduleTemp = uiState.sensorState.latestTelemetry?.temperatureC
                        ?.takeIf { uiState.sensorState.connectionStatus == UsbConnectionStatus.Connected }
                    TemperatureAdjustSection(moduleTemp)
                }
                val sirenVolumeSection: @Composable () -> Unit = {
                    SirenVolumeSection(onTest = appGraph.alarmOutputs::previewSiren)
                }

                // Sign-in gate: the camera and alarm keep running on the phone; only the screens need an account.
                val authState by authViewModel.state.collectAsStateWithLifecycle()
                val authForm by authViewModel.form.collectAsStateWithLifecycle()
                when (val auth = authState) {
                    AuthState.SignedOut -> AuthScreen(
                        form = authForm,
                        onSignIn = authViewModel::signIn,
                        onSignUp = authViewModel::signUp,
                        onForgotPassword = authViewModel::sendPasswordReset,
                        onClearMessages = authViewModel::clearMessages,
                    )
                    AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is AuthState.SignedIn -> {
                        val profile = auth.profile
                        SensorScreen(
                            headerAction = { AccountMenu(profile, onSignOut = authViewModel::signOut) },
                            showSettings = profile.role == UserRole.ADMIN,
                            settingsUsersContent = { UsersSection(authViewModel, me = profile) },
                            uiState = uiState,
                            onScanUsb = ::startUsbService,
                            onStartPerception = ::requestPerceptionPermissionsThenStart,
                            onStopPerception = perceptionViewModel::stopPerception,
                            onDebugCapture = perceptionViewModel::captureNow,
                            onSendPhotoMqtt = sensorViewModel::publishCurrentPhoto,
                            onUpdateMqttConfig = sensorViewModel::updateMqttConfig,
                            onOpenSetupGuide = { showSetupGuide = true },
                            securityState = securityState,
                            energyState = energyState,
                            onLivePreviewSurface = onLivePreviewSurface,
                            onLiveFrame = appGraph.liveHeadcount::analyze,
                            previewZoom = previewZoom,
                            onPreviewZoom = appGraph.livePreviewHub::zoomBy,
                            onDismissPhoto = { appGraph.energyStateHolder.update { it.copy(photoPinned = false) } },
                            lightsState = lightsState,
                            lightsController = appGraph.lightsController,
                            securityParts = SecurityTabParts(
                                armed = securityState.armed,
                                side = { compact ->
                                    SecuritySidePanel(
                                        viewModel = securityViewModel,
                                        onRequestArm = ::requestSecurityPermissionsThenArm,
                                        compact = compact,
                                    )
                                },
                                below = { compact -> SecurityHistorySection(securityViewModel, compact) },
                            ),
                            settingsSecurityContent = { extrasAtBottom ->
                                SecuritySettingsSection(
                                    viewModel = securityViewModel,
                                    onRequestMicrophone = { securityCameraPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    onRequestCamera = { securityCameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    aboveStrictness = {
                                        // Portrait: here, above Match strictness. Landscape: at the page bottom instead.
                                        if (!extrasAtBottom) {
                                            temperatureSection()
                                            sirenVolumeSection()
                                        }
                                    },
                                )
                            },
                            settingsSmartPlugContent = { TelegramSettingsSection(appGraph.telegramAlerter, appGraph.lightsController) },
                            settingsTemperatureContent = temperatureSection,
                            settingsSirenVolumeContent = sirenVolumeSection,
                            onAlarmLongPress = securityViewModel::soundIntruderAlarm,
                        )

                        if (showSetupGuide) {
                            SetupGuideDialog(onDismiss = { name ->
                                showSetupGuide = false
                                appPrefs.edit().putBoolean(KEY_SETUP_GUIDE_SEEN, true).apply()
                                if (name != null) {
                                    sensorViewModel.updateMqttConfig(
                                        sensorViewModel.mqttRepository.host,
                                        sensorViewModel.mqttRepository.port,
                                        sensorViewModel.mqttRepository.username,
                                        sensorViewModel.mqttRepository.password,
                                        name,
                                    )
                                }
                            })
                        }
                    }
                }

                // Intruder alarm: in-app full-screen page on top of everything, signed in or not (no
                // extra activity → no lag before the siren; follows the current orientation).
                InAppAlarmOverlay(appGraph)
            }
        }
    }

    // While the app is on screen, alarms use the in-app page instead of a full-screen notification.
    override fun onStart() {
        super.onStart()
        (application as ReWattApplication).appGraph.intrusionNotifier.appInForeground = true
    }

    override fun onStop() {
        (application as ReWattApplication).appGraph.intrusionNotifier.appInForeground = false
        super.onStop()
    }

    // Plugging in the module (USB_DEVICE_ATTACHED) reuses this screen instead of stacking a second
    // dashboard on top (which used to steal and freeze the live camera view).
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        startUsbService()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startUsbService()
        }
    }

    private fun startUsbService() {
        ContextCompat.startForegroundService(
            this,
            UsbSentinelService.createStartIntent(this),
        )
    }

    private fun requestPerceptionPermissionsThenStart(source: CaptureStartSource) {
        pendingCaptureSource = source
        val cameraGranted = hasPermission(Manifest.permission.CAMERA)
        perceptionViewModel.setPermissionState(cameraGranted)

        if (cameraGranted) {
            pendingCaptureSource = null
            perceptionViewModel.startPerception(source)
            return
        }

        perceptionPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
    }

    private fun requestSecurityPermissionsThenArm() {
        val needed = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            .filterNot(::hasPermission)
        if (needed.isEmpty()) {
            securityViewModel.arm()
        } else {
            securityArmPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val APP_PREFS = "rewatt_app_prefs"
        const val KEY_SETUP_GUIDE_SEEN = "setup_guide_seen"
    }
}

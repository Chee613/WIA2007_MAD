package com.rewatt.app.ui.sensor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rewatt.app.data.AppSettings
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.RoomAlerts
import com.rewatt.app.energy.TelegramAlerter
import com.rewatt.app.perception.PerceptionStateHolder
import com.rewatt.app.perception.PerceptionUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SensorNodeUiState(
    val roomId: String = AppSettings.DEFAULT_ROOM,
    val perceptionState: PerceptionUiState = PerceptionUiState(),
    val nowMillis: Long = System.currentTimeMillis(),
)

class SensorViewModel(
    private val settings: AppSettings,
    val perceptionStateHolder: PerceptionStateHolder,
    private val lightsController: LightsController,
    private val telegram: TelegramAlerter,
    private val roomAlerts: RoomAlerts,
) : ViewModel() {

    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<SensorNodeUiState> = combine(
        settings.roomName,
        perceptionStateHolder.state,
        nowMillisFlow,
    ) { room, perceptionState, now ->
        SensorNodeUiState(
            roomId = room.ifBlank { AppSettings.DEFAULT_ROOM },
            perceptionState = perceptionState,
            nowMillis = now,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SensorNodeUiState(roomId = settings.room),
    )

    init {
        // Each new alert (the room stayed empty with the lights on, or the Test button) goes to the workers
        // on Telegram. Alerts raised before this screen opened (e.g. before a rotation) aren't sent again.
        viewModelScope.launch {
            val alreadySeen = lightsController.state.value.pendingAlert?.seq ?: 0
            lightsController.state
                .map { it.pendingAlert }
                .filterNotNull()
                .filter { it.seq > alreadySeen }
                .distinctUntilChanged()
                .collect { roomAlerts.send(it) }
        }
        // New subscribers (workers who tapped Start in the bot) join about once a minute.
        viewModelScope.launch {
            while (true) {
                telegram.refreshSubscribers()
                delay(SUBSCRIBER_REFRESH_MS)
            }
        }
        // Once a second: update the clock and step the lights monitor (worker alerts).
        viewModelScope.launch {
            while (true) {
                val current = System.currentTimeMillis()
                nowMillisFlow.value = current
                val perception = perceptionStateHolder.state.value
                // "Is the room empty?": the camera's live headcount (null while the live view is off).
                val people = perception.liveCount(current)
                lightsController.tick(current, people, perception.lightsOn, perception.lightsReadAtMillis)
                delay(1000L)
            }
        }
    }

    fun setRoomName(name: String) = settings.setRoomName(name)
}

/** How often the bot is checked for workers who subscribed or left. */
private const val SUBSCRIBER_REFRESH_MS = 60_000L

class SensorViewModelFactory(
    private val settings: AppSettings,
    private val perceptionStateHolder: PerceptionStateHolder,
    private val lightsController: LightsController,
    private val telegram: TelegramAlerter,
    private val roomAlerts: RoomAlerts,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        SensorViewModel(settings, perceptionStateHolder, lightsController, telegram, roomAlerts) as T
}

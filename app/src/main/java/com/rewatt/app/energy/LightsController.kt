package com.rewatt.app.energy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The lights icon changed (on ⇄ off); [seq] grows with every change so each one is told apart. */
data class LightsChange(val seq: Int, val on: Boolean)

/** One energy-waste alert to send to the worker: [test] = sent from the Test button, not by the room. */
data class WasteAlert(val seq: Int, val atMillis: Long, val emptySinceMillis: Long?, val test: Boolean)

/** How the last alert went: sent to Telegram, or failed with a short reason. */
data class AlertResult(val atMillis: Long, val sent: Boolean, val message: String)

data class LightsState(
    /** The room's lights as the camera last saw them; null before the first reading. */
    val lightsOn: Boolean? = null,
    val aircondOn: Boolean = true,
    val fanOn: Boolean = false,
    /** Worker alerts: send an alert when the room stays empty with the lights on. */
    val alertsOn: Boolean = false,
    /** While the room is empty with the lights on (alerts on): when it became empty. */
    val emptySince: Long? = null,
    /** The countdown before the alert is running and ends at this time. */
    val countdownEndsAt: Long? = null,
    /**
     * The worker was already alerted for this empty room: no repeat until someone comes in or the lights
     * go off.
     */
    val alertSpent: Boolean = false,
    /** The newest alert to send (room or Test button); null before the first. */
    val pendingAlert: WasteAlert? = null,
    val lastAlertResult: AlertResult? = null,
    /** When the camera's last illuminance reading was taken, to notice a new one. */
    val lastCameraReadAt: Long? = null,
    /** The last on ⇄ off change of [lightsOn] (not the first reading). */
    val lastChange: LightsChange? = null,
) {
    fun countdownSecondsLeft(nowMillis: Long): Int? =
        countdownEndsAt?.let { ((it - nowMillis + 999) / 1000).toInt().coerceAtLeast(0) }
}

/**
 * Monitors the room's lights and occupancy for the ENERGY tab; it never switches anything itself.
 *  - The lights follow the camera: every new illuminance reading (about every 10 s while the live view
 *    runs) sets them.
 *  - Worker alerts: with alerts on, the lights on and the live headcount 0 for [EMPTY_MS], a
 *    [COUNTDOWN_MS] countdown runs on the occupancy card; when it ends a [WasteAlert] is raised (sent to
 *    the worker on Telegram by the caller). One alert per empty spell: the next needs someone to come in
 *    or the lights to go off first.
 * Driven by [tick] once a second.
 */
class LightsController {
    private val mutableState = MutableStateFlow(LightsState())
    val state: StateFlow<LightsState> = mutableState.asStateFlow()

    /**
     * [liveCount]: the live headcount, null while the live view isn't running (then the room doesn't
     * count as empty). [cameraLightsOn] / [cameraReadAt]: the camera's latest illuminance reading and
     * when it was taken, null before the first.
     */
    fun tick(nowMillis: Long, liveCount: Int?, cameraLightsOn: Boolean?, cameraReadAt: Long?) {
        mutableState.update { step(it, nowMillis, liveCount, cameraLightsOn, cameraReadAt) }
    }

    fun setAlertsOn(on: Boolean) =
        mutableState.update { it.copy(alertsOn = on, emptySince = null, countdownEndsAt = null, alertSpent = false) }

    /** The Test button: raise an alert now, whatever the room looks like. */
    fun requestTestAlert(nowMillis: Long = System.currentTimeMillis()) =
        mutableState.update { it.copy(pendingAlert = nextAlert(it, nowMillis, test = true)) }

    fun alertFinished(result: AlertResult) = mutableState.update { it.copy(lastAlertResult = result) }

    fun toggleAircond() = mutableState.update { it.copy(aircondOn = !it.aircondOn) }

    fun toggleFan() = mutableState.update { it.copy(fanOn = !it.fanOn) }

    companion object {
        /** The room must stay empty with the lights on this long before the countdown starts… */
        const val EMPTY_MS = 5_000L

        /** …which then runs this long, shown on the occupancy card, before the worker is alerted. */
        const val COUNTDOWN_MS = 10_000L

        internal fun step(state: LightsState, now: Long, liveCount: Int?, cameraLightsOn: Boolean?, cameraReadAt: Long?): LightsState {
            var s = state

            // Camera: every new reading sets the lights.
            if (cameraLightsOn != null && cameraReadAt != null && cameraReadAt != s.lastCameraReadAt) {
                s = withLights(s.copy(lastCameraReadAt = cameraReadAt), cameraLightsOn)
                // The lights are really off: the next empty spell may alert again.
                if (!cameraLightsOn) s = s.copy(alertSpent = false)
            }
            // Someone in the room: the next empty spell may alert again.
            if (liveCount != null && liveCount > 0) s = s.copy(alertSpent = false)

            val empty = liveCount == 0
            if (!s.alertsOn || s.lightsOn != true || !empty || s.alertSpent) {
                return s.copy(emptySince = null, countdownEndsAt = null)
            }
            val since = s.emptySince ?: now
            s = s.copy(emptySince = since)
            if (s.countdownEndsAt == null && now - since >= EMPTY_MS) s = s.copy(countdownEndsAt = now + COUNTDOWN_MS)
            val endsAt = s.countdownEndsAt
            if (endsAt != null && now >= endsAt) {
                s = s.copy(
                    pendingAlert = nextAlert(s, now, test = false),
                    alertSpent = true,
                    emptySince = null,
                    countdownEndsAt = null,
                )
            }
            return s
        }

        private fun nextAlert(state: LightsState, now: Long, test: Boolean) =
            WasteAlert((state.pendingAlert?.seq ?: 0) + 1, now, state.emptySince, test)

        /** Set the lights; a real on ⇄ off change (not the first reading) is recorded in [LightsState.lastChange]. */
        private fun withLights(state: LightsState, on: Boolean): LightsState {
            if (state.lightsOn == on) return state
            val change = if (state.lightsOn == null) state.lastChange else LightsChange((state.lastChange?.seq ?: 0) + 1, on)
            return state.copy(lightsOn = on, lastChange = change)
        }
    }
}

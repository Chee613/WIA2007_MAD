package com.rewatt.app.energy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LightsControllerTest {
    /** Alerts on and the camera already sees the lights on. */
    private val lightsOnAlerts = LightsState(lightsOn = true, alertsOn = true)

    /** Time from "room empty" to the alert. */
    private val alertAfter = LightsController.EMPTY_MS + LightsController.COUNTDOWN_MS

    /**
     * Runs [LightsController.step] once a second from [from] to [to] (inclusive) with the same inputs;
     * the camera takes a new reading every 10 s (at whole 10 s), like the live view.
     */
    private fun run(state: LightsState, from: Long, to: Long, liveCount: Int?, camera: Boolean?): LightsState {
        var s = state
        var t = from
        while (t <= to) {
            val readAt = if (camera == null) null else t - t % 10_000
            s = LightsController.step(s, t, liveCount, camera, readAt)
            t += 1_000
        }
        return s
    }

    @Test
    fun everyCameraReadingSetsTheLights() {
        val on = LightsController.step(LightsState(), 0, liveCount = 0, cameraLightsOn = true, cameraReadAt = 0)
        assertEquals(true, on.lightsOn)
        val off = LightsController.step(on, 10_000, liveCount = 0, cameraLightsOn = false, cameraReadAt = 10_000)
        assertEquals(false, off.lightsOn)
        assertEquals(1, off.lastChange?.seq)
        // No live view at all (no headcount): still follows the camera.
        assertEquals(true, LightsController.step(off, 20_000, liveCount = null, cameraLightsOn = true, cameraReadAt = 20_000).lightsOn)
    }

    @Test
    fun emptyRoomWithLightsOnAlertsTheWorkerAfterTheCountdown() {
        val beforeCountdown = run(lightsOnAlerts, 0, LightsController.EMPTY_MS - 1_000, liveCount = 0, camera = null)
        assertNull(beforeCountdown.countdownEndsAt)
        assertNull(beforeCountdown.pendingAlert)

        val counting = run(beforeCountdown, LightsController.EMPTY_MS, LightsController.EMPTY_MS, liveCount = 0, camera = null)
        assertEquals(LightsController.EMPTY_MS + LightsController.COUNTDOWN_MS, counting.countdownEndsAt)
        assertEquals((LightsController.COUNTDOWN_MS / 1000).toInt(), counting.countdownSecondsLeft(LightsController.EMPTY_MS))

        val alerted = run(counting, LightsController.EMPTY_MS + 1_000, alertAfter, liveCount = 0, camera = null)
        val alert = assertNotNullAlert(alerted)
        assertEquals(1, alert.seq)
        assertFalse(alert.test)
        assertEquals(0L, alert.emptySinceMillis)
        assertTrue(alerted.alertSpent)
        assertNull(alerted.countdownEndsAt)
        // The app never switches the lights itself.
        assertEquals(true, alerted.lightsOn)
    }

    @Test
    fun oneAlertPerEmptySpell() {
        val alerted = run(lightsOnAlerts, 0, alertAfter, liveCount = 0, camera = null)
        val later = run(alerted, alertAfter + 1_000, alertAfter * 4, liveCount = 0, camera = null)
        assertEquals(1, later.pendingAlert?.seq)
        assertNull(later.countdownEndsAt)
    }

    @Test
    fun someoneComingInRearmsTheAlert() {
        val alerted = run(lightsOnAlerts, 0, alertAfter, liveCount = 0, camera = null)
        val occupied = run(alerted, alertAfter + 1_000, alertAfter + 3_000, liveCount = 2, camera = null)
        assertFalse(occupied.alertSpent)
        val start = alertAfter + 4_000
        val again = run(occupied, start, start + alertAfter, liveCount = 0, camera = null)
        assertEquals(2, again.pendingAlert?.seq)
    }

    @Test
    fun lightsGoingOffRearmsTheAlert() {
        val alerted = run(lightsOnAlerts, 0, alertAfter, liveCount = 0, camera = null)
        val off = LightsController.step(alerted, 20_000, liveCount = 0, cameraLightsOn = false, cameraReadAt = 20_000)
        assertFalse(off.alertSpent)
        assertNull(off.countdownEndsAt)
    }

    @Test
    fun someoneInTheRoomCancelsTheCountdown() {
        val counting = run(lightsOnAlerts, 0, LightsController.EMPTY_MS + 2_000, liveCount = 0, camera = null)
        assertNotNull(counting.countdownEndsAt)
        val back = LightsController.step(counting, LightsController.EMPTY_MS + 3_000, liveCount = 1, cameraLightsOn = null, cameraReadAt = null)
        assertNull(back.countdownEndsAt)
        assertNull(back.emptySince)
        assertNull(back.pendingAlert)
    }

    @Test
    fun noAlertWhileTheLightsAreOff() {
        val s = run(lightsOnAlerts.copy(lightsOn = false), 0, alertAfter * 2, liveCount = 0, camera = null)
        assertNull(s.pendingAlert)
        assertNull(s.countdownEndsAt)
    }

    @Test
    fun noAlertWhenAlertsAreOff() {
        val s = run(lightsOnAlerts.copy(alertsOn = false), 0, alertAfter * 2, liveCount = 0, camera = null)
        assertNull(s.pendingAlert)
    }

    @Test
    fun noAlertWhileTheHeadcountIsUnknown() {
        // No live view (another tab, screen off): no headcount, so the room never counts as empty.
        val s = run(lightsOnAlerts, 0, alertAfter * 2, liveCount = null, camera = null)
        assertNull(s.pendingAlert)
        assertNull(s.countdownEndsAt)
    }

    @Test
    fun testButtonRaisesATestAlertRightAway() {
        val c = LightsController()
        c.requestTestAlert(nowMillis = 5_000)
        val alert = assertNotNullAlert(c.state.value)
        assertTrue(alert.test)
        assertEquals(5_000L, alert.atMillis)
        c.requestTestAlert(nowMillis = 6_000)
        assertEquals(2, c.state.value.pendingAlert?.seq)
    }

    @Test
    fun turningAlertsOnClearsAnOldSpell() {
        val c = LightsController()
        c.setAlertsOn(true)
        assertTrue(c.state.value.alertsOn)
        assertFalse(c.state.value.alertSpent)
        c.alertFinished(AlertResult(atMillis = 1L, sent = false, message = "No internet connection."))
        assertEquals("No internet connection.", c.state.value.lastAlertResult?.message)
    }

    private fun assertNotNullAlert(state: LightsState): WasteAlert {
        val alert = state.pendingAlert
        assertNotNull("expected an alert", alert)
        return alert!!
    }
}

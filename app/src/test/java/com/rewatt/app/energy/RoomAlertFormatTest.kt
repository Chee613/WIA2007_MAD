package com.rewatt.app.energy

import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomAlertFormatTest {
    private val emptyLightsOn = RoomStatus(people = 0, lightsOn = true, aircondOn = true, fanOn = false, armed = false)

    @Test
    fun energyWasteShowsEveryStatusLineAndTheAction() {
        val text = RoomAlertFormat.format(AlertKind.ENERGY_WASTE, "DK1", emptyLightsOn, atMillis = 0, emptySinceMillis = 0, locale = Locale.US)
        assertTrue(text.startsWith("\u26A0\uFE0F <b>Energy waste \u00B7 DK1</b>"))
        assertTrue(text.contains("Occupancy: <b>Empty</b>"))
        assertTrue(text.contains("Lights: <b>ON</b>"))
        assertTrue(text.contains("Air-con: <b>ON</b>"))
        assertTrue(text.contains("Fan: <b>OFF</b>"))
        assertTrue(text.contains("Security: <b>Disarmed</b>"))
        assertTrue(text.contains("empty since"))
        assertTrue(text.contains("switch off the lights, air-con and fan."))
    }

    @Test
    fun intruderShowsArmedPeopleAndMatchScore() {
        val status = RoomStatus(people = 2, lightsOn = false, aircondOn = false, fanOn = true, armed = true)
        val text = RoomAlertFormat.format(AlertKind.INTRUDER, "Lab 3", status, atMillis = 0, matchScore = 0.214f, locale = Locale.US)
        assertTrue(text.contains("Intruder alert \u00B7 Lab 3"))
        assertTrue(text.contains("Occupancy: <b>Occupied (2 people)</b>"))
        assertTrue(text.contains("Lights: <b>OFF</b>"))
        assertTrue(text.contains("Fan: <b>ON</b>"))
        assertTrue(text.contains("Security: <b>ARMED</b>"))
        assertTrue(text.contains("Face match: 0.21"))
        assertTrue(text.contains("call UM security"))
    }

    @Test
    fun testAlertHasNoActionLine() {
        val text = RoomAlertFormat.format(AlertKind.TEST, "Room1", emptyLightsOn, atMillis = 0, locale = Locale.US)
        assertTrue(text.contains("Test alert"))
        assertFalse(text.contains("\uD83D\uDC49"))
    }

    @Test
    fun unknownValuesAreSaidPlainly() {
        val status = RoomStatus(people = null, lightsOn = null, aircondOn = false, fanOn = false, armed = false)
        val text = RoomAlertFormat.format(AlertKind.TEST, "Room1", status, atMillis = 0, locale = Locale.US)
        assertTrue(text.contains("Occupancy: <b>Unknown (camera off)</b>"))
        assertTrue(text.contains("Lights: <b>Unknown</b>"))
    }

    @Test
    fun roomNameIsEscapedForTelegramHtml() {
        val text = RoomAlertFormat.format(AlertKind.TEST, "Lab <A&B>", emptyLightsOn, atMillis = 0, locale = Locale.US)
        assertTrue(text.contains("Lab &lt;A&amp;B&gt;"))
    }
}

package com.rewatt.app.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsbDataParserTest {

    // --- Valid packets ---

    @Test
    fun parseTelemetry_temperatureAndHumidity() {
        val telemetry = UsbDataParser.parseTelemetry(
            line = """{"temp":29.06,"hum":60.45}""",
            capturedAtMillis = 1000L,
        )

        requireNotNull(telemetry)
        assertEquals(29.06f, telemetry.temperatureC)
        assertEquals(60.45f, telemetry.humidityPercent)
        assertEquals(1000L, telemetry.capturedAtMillis)
    }

    @Test
    fun parseTelemetry_ignoresOtherFields() {
        // Older firmware also sends a radar object: it is ignored.
        val telemetry = UsbDataParser.parseTelemetry(
            line = """{"temp":28.0,"hum":55.0,"radar":{"state":1,"mov_d":80,"mov_e":60}}""",
        )

        requireNotNull(telemetry)
        assertEquals(28.0f, telemetry.temperatureC)
        assertEquals(55.0f, telemetry.humidityPercent)
    }

    @Test
    fun parseTelemetry_trimsLeadingTrailingWhitespace() {
        val telemetry = UsbDataParser.parseTelemetry("""  {"temp":29.0,"hum":60.0}  """)
        requireNotNull(telemetry)
        assertEquals("""{"temp":29.0,"hum":60.0}""", telemetry.rawPacket)
    }

    @Test
    fun parseTelemetry_bothZero_meansNoReadingYet() {
        val telemetry = requireNotNull(UsbDataParser.parseTelemetry("""{"temp":0.0,"hum":0.0}"""))
        assertNull(telemetry.temperatureC)
        assertNull(telemetry.humidityPercent)
    }

    // --- Invalid / malformed packets ---

    @Test
    fun parseTelemetry_noClimateFields_returnsNull() {
        assertNull(UsbDataParser.parseTelemetry("""{"radar":{"state":2}}"""))
    }

    @Test
    fun parseTelemetry_plainText_returnsNull() {
        assertNull(UsbDataParser.parseTelemetry("SHT30:T=26.5,H=58.2"))
    }

    @Test
    fun parseTelemetry_emptyString_returnsNull() {
        assertNull(UsbDataParser.parseTelemetry(""))
    }

    @Test
    fun parseTelemetry_truncatedJson_returnsNull() {
        assertNull(UsbDataParser.parseTelemetry("""{"temp":29.06,"hum":60"""))
    }

    // --- Lines damaged on the USB link (characters dropped, numbers glued together) ---

    @Test
    fun parseTelemetry_impossibleClimateValues_areDropped() {
        val telemetry = requireNotNull(UsbDataParser.parseTelemetry("""{"temp":4169.0,"hum":158.83}"""))
        assertNull(telemetry.temperatureC)
        assertNull(telemetry.humidityPercent)
    }
}

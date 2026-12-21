package com.rewatt.app.data

import com.rewatt.app.telemetry.ModuleTelemetry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryEntityTest {
    @Test
    fun toEntity_preservesSht30Values() {
        val entity = ModuleTelemetry(
            temperatureC = 26.5f,
            humidityPercent = 58.2f,
            capturedAtMillis = 1_000L,
            rawPacket = """{"temp":26.5,"hum":58.2}""",
        ).toEntity()

        assertEquals(26.5f, entity.temperatureC)
        assertEquals(58.2f, entity.humidityPercent)
        assertEquals(1_000L, entity.capturedAtMillis)
    }

    @Test
    fun database_schemaVersionIsFour_withoutRadarColumns() {
        val schema = File("schemas/com.rewatt.app.data.ReWattDatabase/4.json").readText()

        assertTrue(schema.contains("\"version\": 4"))
        assertTrue(schema.contains("\"temperatureC\""))
        assertTrue(schema.contains("\"humidityPercent\""))
        assertFalse(schema.contains("\"movingEnergy\""))
    }
}

package com.rewatt.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rewatt.app.telemetry.ModuleTelemetry

@Entity(tableName = "telemetry_readings")
data class TelemetryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val capturedAtMillis: Long,
    val temperatureC: Float?,
    val humidityPercent: Float?,
    val rawPacket: String,
)

fun ModuleTelemetry.toEntity(): TelemetryEntity =
    TelemetryEntity(
        capturedAtMillis = capturedAtMillis,
        temperatureC = temperatureC,
        humidityPercent = humidityPercent,
        rawPacket = rawPacket,
    )

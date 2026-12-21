package com.rewatt.app.telemetry

/** One reading from the optional USB sensor module: room temperature and humidity (SHT3x). */
data class ModuleTelemetry(
    val temperatureC: Float?,
    val humidityPercent: Float?,
    val capturedAtMillis: Long,
    val rawPacket: String,
)

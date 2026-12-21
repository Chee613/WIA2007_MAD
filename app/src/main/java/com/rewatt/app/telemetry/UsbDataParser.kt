package com.rewatt.app.telemetry

import org.json.JSONException
import org.json.JSONObject

object UsbDataParser {
    /**
     * Parses one JSON line from the sensor module, e.g. `{"temp":29.06,"hum":60.45}`. Other fields are
     * ignored. Returns null for a line that isn't JSON or carries neither `temp` nor `hum`.
     */
    fun parseTelemetry(
        line: String,
        capturedAtMillis: Long = System.currentTimeMillis(),
    ): ModuleTelemetry? {
        return try {
            val root = JSONObject(line.trim())
            if (!root.has("temp") && !root.has("hum")) return null

            // The firmware sends 0.00 / 0.00 until the SHT3x gives its first reading (and keeps doing so
            // if the sensor never answers), so both exactly 0 means "no reading", not a freezing dry room.
            val rawTemp = root.optDouble("temp", Double.NaN).takeIf { !it.isNaN() }
            val rawHum = root.optDouble("hum", Double.NaN).takeIf { !it.isNaN() }
            val climateMissing = rawTemp == 0.0 && rawHum == 0.0
            // Outside the SHT3x's range = a line damaged on the USB link (digits glued together): no value.
            val temp = rawTemp?.takeUnless { climateMissing }?.takeIf { it in TEMP_RANGE_C }?.toFloat()
            val hum = rawHum?.takeUnless { climateMissing }?.takeIf { it in HUMIDITY_RANGE }?.toFloat()

            ModuleTelemetry(
                temperatureC = temp,
                humidityPercent = hum,
                capturedAtMillis = capturedAtMillis,
                rawPacket = line.trim(),
            )
        } catch (_: JSONException) {
            null
        }
    }

    /** SHT3x measuring range. */
    private val TEMP_RANGE_C = -40.0..125.0
    private val HUMIDITY_RANGE = 0.0..100.0
}

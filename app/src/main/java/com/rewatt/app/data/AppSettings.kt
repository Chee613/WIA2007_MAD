package com.rewatt.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings kept on this phone: the room's name and the admin's debug mode (testing tools). */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("rewatt_app_settings", Context.MODE_PRIVATE)

    private val mutableRoomName = MutableStateFlow(
        prefs.getString(KEY_ROOM, null)
            // Earlier versions kept the room name with the MQTT settings.
            ?: context.applicationContext.getSharedPreferences("rewatt_mqtt_prefs", Context.MODE_PRIVATE).getString("room_id", null)
            ?: DEFAULT_ROOM,
    )
    val roomName: StateFlow<String> = mutableRoomName.asStateFlow()

    /** The room name now, never blank. */
    val room: String get() = roomName.value.ifBlank { DEFAULT_ROOM }

    fun setRoomName(name: String) {
        val clean = name.trim().ifBlank { DEFAULT_ROOM }
        prefs.edit().putString(KEY_ROOM, clean).apply()
        mutableRoomName.value = clean
    }

    private val mutableDebugMode = MutableStateFlow(prefs.getBoolean(KEY_DEBUG, false))
    val debugMode: StateFlow<Boolean> = mutableDebugMode.asStateFlow()

    fun setDebugMode(on: Boolean) {
        prefs.edit().putBoolean(KEY_DEBUG, on).apply()
        mutableDebugMode.value = on
    }

    companion object {
        const val DEFAULT_ROOM = "Room1"
        private const val KEY_ROOM = "room_name"
        private const val KEY_DEBUG = "debug_mode"
    }
}

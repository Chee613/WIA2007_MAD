package com.rewatt.app.energy

import com.rewatt.app.data.MqttSyncRepository
import com.rewatt.app.perception.LiveHeadcount
import com.rewatt.app.perception.PerceptionStateHolder
import com.rewatt.app.security.SecurityStateHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the room looks like when an alert goes out. Null = not known (camera off, no reading yet). */
data class RoomStatus(
    val people: Int?,
    val lightsOn: Boolean?,
    val aircondOn: Boolean,
    val fanOn: Boolean,
    val armed: Boolean,
)

enum class AlertKind { ENERGY_WASTE, INTRUDER, TEST }

/** Builds the Telegram alert text: a headline, one line per room status, the time and what to do. */
object RoomAlertFormat {
    fun format(
        kind: AlertKind,
        room: String,
        status: RoomStatus,
        atMillis: Long,
        emptySinceMillis: Long? = null,
        matchScore: Float? = null,
        locale: Locale = Locale.getDefault(),
    ): String {
        val clock = SimpleDateFormat("h:mm a", locale)
        val date = SimpleDateFormat("d MMM yyyy, h:mm a", locale)
        val name = TelegramAlerter.escapeHtml(room)
        val (headline, summary, action) = when (kind) {
            AlertKind.ENERGY_WASTE -> Triple(
                "\u26A0\uFE0F <b>Energy waste \u00B7 $name</b>",
                "The lights are on but nobody is in the room" +
                    (emptySinceMillis?.let { " (empty since ${clock.format(Date(it))})" } ?: "") + ".",
                "\uD83D\uDC49 Please switch off the lights" + (if (status.aircondOn || status.fanOn) ", air-con and fan." else "."),
            )
            AlertKind.INTRUDER -> Triple(
                "\uD83D\uDEA8 <b>Intruder alert \u00B7 $name</b>",
                "An unknown face was seen while the room is armed.",
                "\uD83D\uDC49 Please check the room or call UM security.",
            )
            AlertKind.TEST -> Triple(
                "\u2705 <b>Test alert \u00B7 $name</b>",
                "reWatt alerts are working. Current room status:",
                null,
            )
        }
        return buildString {
            appendLine(headline)
            appendLine(summary)
            appendLine()
            appendLine("\uD83D\uDC65 Occupancy: <b>${occupancy(status.people)}</b>")
            appendLine("\uD83D\uDCA1 Lights: <b>${onOff(status.lightsOn)}</b>")
            appendLine("\u2744\uFE0F Air-con: <b>${onOff(status.aircondOn)}</b>")
            appendLine("\uD83C\uDF00 Fan: <b>${onOff(status.fanOn)}</b>")
            appendLine("\uD83D\uDEE1\uFE0F Security: <b>${if (status.armed) "ARMED" else "Disarmed"}</b>")
            matchScore?.let { appendLine("\uD83C\uDFAF Face match: %.2f (not a registered person)".format(locale, it)) }
            append("\uD83D\uDD52 ${date.format(Date(atMillis))}")
            action?.let {
                appendLine()
                appendLine()
                append(it)
            }
        }
    }

    private fun occupancy(people: Int?): String = when {
        people == null -> "Unknown (camera off)"
        people == 0 -> "Empty"
        people == 1 -> "Occupied (1 person)"
        else -> "Occupied ($people people)"
    }

    private fun onOff(on: Boolean?): String = when (on) {
        true -> "ON"
        false -> "OFF"
        null -> "Unknown"
    }
}

/**
 * Sends room alerts to every Telegram subscriber, each with the room's current status: energy waste
 * (empty room, lights on), intruder (unknown face while armed) and the Test button.
 */
class RoomAlerts(
    private val telegram: TelegramAlerter,
    private val lights: LightsController,
    private val perception: PerceptionStateHolder,
    private val security: SecurityStateHolder,
    private val mqtt: MqttSyncRepository,
    private val liveHeadcount: LiveHeadcount,
) {
    fun currentStatus(nowMillis: Long = System.currentTimeMillis()): RoomStatus {
        val l = lights.state.value
        val p = perception.state.value
        return RoomStatus(
            people = p.liveCount(nowMillis) ?: p.personCount,
            lightsOn = l.lightsOn,
            aircondOn = l.aircondOn,
            fanOn = l.fanOn,
            armed = security.state.value.armed,
        )
    }

    /** An energy-waste or test alert from [LightsController]; the result is recorded on the lights state. */
    suspend fun send(alert: WasteAlert) {
        val now = System.currentTimeMillis()
        val text = RoomAlertFormat.format(
            kind = if (alert.test) AlertKind.TEST else AlertKind.ENERGY_WASTE,
            room = room(),
            status = currentStatus(now),
            atMillis = alert.atMillis,
            emptySinceMillis = alert.emptySinceMillis,
        )
        val result = telegram.sendToAll(text, liveHeadcount.latestJpeg)
        lights.alertFinished(
            AlertResult(
                atMillis = System.currentTimeMillis(),
                sent = result.isSuccess,
                message = result.exceptionOrNull()?.message
                    ?: result.getOrNull()?.let { if (it == 1) "Sent to 1 person" else "Sent to $it people" }.orEmpty(),
            ),
        )
    }

    /** The intruder alarm rang: alert everyone with the stranger's photo. */
    suspend fun sendIntruder(photoJpeg: ByteArray?, matchScore: Float?) {
        val now = System.currentTimeMillis()
        val text = RoomAlertFormat.format(AlertKind.INTRUDER, room(), currentStatus(now), now, matchScore = matchScore)
        telegram.sendToAll(text, photoJpeg)
    }

    private fun room() = mqtt.roomId.ifBlank { "Room1" }
}

package com.rewatt.app.energy

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** The bot and the chat that receives the alerts (a worker, or a group of facility staff). */
data class TelegramConfig(val botToken: String = "", val chatId: String = "") {
    val ready: Boolean get() = botToken.isNotBlank() && chatId.isNotBlank()
}

/**
 * Sends energy-waste alerts to a facility worker through the Telegram Bot API
 * (https://core.telegram.org/bots/api): `sendPhoto` with a snapshot of the room when there is one,
 * otherwise `sendMessage`. The bot token and chat ID are kept on this phone only.
 */
class TelegramAlerter(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("rewatt_telegram", Context.MODE_PRIVATE)

    private val mutableConfig = MutableStateFlow(
        TelegramConfig(prefs.getString(KEY_TOKEN, "").orEmpty(), prefs.getString(KEY_CHAT, "").orEmpty()),
    )
    val config: StateFlow<TelegramConfig> = mutableConfig.asStateFlow()

    fun save(config: TelegramConfig) {
        val clean = TelegramConfig(config.botToken.trim(), config.chatId.trim())
        prefs.edit().putString(KEY_TOKEN, clean.botToken).putString(KEY_CHAT, clean.chatId).apply()
        mutableConfig.value = clean
    }

    /** Sends [text] (and [photoJpeg] when given) to the saved chat. */
    suspend fun send(text: String, photoJpeg: ByteArray?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val c = config.value
            if (!c.ready) throw IllegalStateException("Add the bot token and chat ID in Settings first.")
            if (photoJpeg != null) {
                call(c.botToken, "sendPhoto", multipart(c.chatId, text, photoJpeg))
            } else {
                call(c.botToken, "sendMessage", formBody("chat_id" to c.chatId, "text" to text))
            }
            Unit
        }
    }

    /**
     * Finds the chat to alert: the newest chat that messaged the bot (or a group it was added to).
     * Returns the chat ID and a readable name.
     */
    suspend fun findLatestChat(botToken: String): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val updates = call(botToken.trim(), "getUpdates", null).getJSONArray("result")
            for (i in updates.length() - 1 downTo 0) {
                val update = updates.getJSONObject(i)
                val message = update.optJSONObject("message") ?: update.optJSONObject("my_chat_member") ?: continue
                val chat = message.optJSONObject("chat") ?: continue
                val name = chat.optString("title").ifBlank {
                    listOf(chat.optString("first_name"), chat.optString("last_name")).filter { it.isNotBlank() }.joinToString(" ")
                }.ifBlank { "chat" }
                return@runCatching chat.get("id").toString() to name
            }
            throw IllegalStateException("No chat found. Send any message to the bot from the worker's Telegram, then try again.")
        }
    }

    private class Body(val contentType: String, val bytes: ByteArray)

    private fun call(token: String, method: String, body: Body?): JSONObject {
        if (token.isBlank()) throw IllegalStateException("Enter the bot token first.")
        val connection = URL("https://api.telegram.org/bot$token/$method").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", body.contentType)
                connection.outputStream.use { it.write(body.bytes) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json == null || !json.optBoolean("ok")) {
                throw IOException(friendlyError(code, json?.optString("description").orEmpty()))
            }
            return json
        } catch (e: java.net.UnknownHostException) {
            throw IOException("No internet connection.")
        } finally {
            connection.disconnect()
        }
    }

    private fun formBody(vararg fields: Pair<String, String>): Body {
        val encoded = fields.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return Body("application/x-www-form-urlencoded", encoded.toByteArray())
    }

    private fun multipart(chatId: String, caption: String, jpeg: ByteArray): Body {
        val boundary = "rewatt-" + UUID.randomUUID()
        val out = ByteArrayOutputStream()
        fun field(name: String, value: String) {
            out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
        }
        field("chat_id", chatId)
        field("caption", caption)
        out.write("--$boundary\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"room.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
        out.write(jpeg)
        out.write("\r\n--$boundary--\r\n".toByteArray())
        return Body("multipart/form-data; boundary=$boundary", out.toByteArray())
    }

    private fun friendlyError(code: Int, description: String): String = when {
        code == 401 || code == 404 -> "The bot token is wrong."
        description.contains("chat not found", ignoreCase = true) ->
            "Chat not found. The worker must message the bot first."
        description.contains("blocked", ignoreCase = true) -> "The worker has blocked the bot."
        description.isNotBlank() -> description
        else -> "Telegram error ($code)."
    }

    companion object {
        private const val KEY_TOKEN = "bot_token"
        private const val KEY_CHAT = "chat_id"
        private const val TIMEOUT_MS = 15_000
    }
}

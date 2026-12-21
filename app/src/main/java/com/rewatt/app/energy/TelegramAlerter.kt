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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** One Telegram chat that gets the alerts: a worker, or a staff group the bot was added to. */
data class TelegramChat(val id: String, val name: String)

data class TelegramConfig(
    val botToken: String = "",
    /** The bot's @username, for the link workers open to subscribe; blank until the token is checked. */
    val botUsername: String = "",
    val subscribers: List<TelegramChat> = emptyList(),
) {
    val ready: Boolean get() = botToken.isNotBlank() && subscribers.isNotEmpty()
    val botLink: String? get() = botUsername.takeIf { it.isNotBlank() }?.let { "https://t.me/$it" }
}

/**
 * Sends energy-waste alerts to every subscribed worker through the Telegram Bot API
 * (https://core.telegram.org/bots/api).
 *  - Subscribing: a worker opens the bot and taps Start (or sends any message, or adds the bot to a
 *    group). [refreshSubscribers] reads those updates and adds the chat; `/stop` removes it.
 *  - Alerts go to every subscriber: `sendPhoto` with a room snapshot, or `sendMessage` without one.
 * The bot token and subscriber list are kept on this phone only.
 */
class TelegramAlerter(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("rewatt_telegram", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    private val mutableConfig = MutableStateFlow(load())
    val config: StateFlow<TelegramConfig> = mutableConfig.asStateFlow()

    /** Saves a new bot token; a different bot starts with no subscribers. */
    fun saveToken(token: String) {
        val clean = token.trim()
        mutableConfig.update { if (it.botToken == clean) it else TelegramConfig(botToken = clean) }
        if (clean != prefs.getString(KEY_TOKEN, "")) prefs.edit().putLong(KEY_OFFSET, 0).apply()
        persist()
    }

    fun removeSubscriber(id: String) {
        mutableConfig.update { c -> c.copy(subscribers = c.subscribers.filterNot { it.id == id }) }
        persist()
    }

    /**
     * Reads the bot's new updates: chats that tapped Start or wrote to the bot join, `/stop` leaves.
     * New subscribers get a short welcome. Returns how many joined.
     */
    suspend fun refreshSubscribers(): Result<Int> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val token = config.value.botToken
                if (token.isBlank()) throw IllegalStateException("Enter the bot token first.")
                if (config.value.botUsername.isBlank()) {
                    val me = call(token, "getMe", null).getJSONObject("result")
                    mutableConfig.update { it.copy(botUsername = me.optString("username")) }
                }
                val offset = prefs.getLong(KEY_OFFSET, 0)
                val updates = call(token, "getUpdates", formBody("offset" to offset.toString(), "timeout" to "0"))
                    .getJSONArray("result")
                var joined = 0
                var nextOffset = offset
                for (i in 0 until updates.length()) {
                    val update = updates.getJSONObject(i)
                    nextOffset = maxOf(nextOffset, update.getLong("update_id") + 1)
                    val message = update.optJSONObject("message")
                    val member = update.optJSONObject("my_chat_member")
                    val chat = (message ?: member)?.optJSONObject("chat") ?: continue
                    val id = chat.get("id").toString()
                    val leaving = message?.optString("text")?.trim()?.startsWith("/stop") == true ||
                        member?.optJSONObject("new_chat_member")?.optString("status") in setOf("left", "kicked")
                    if (leaving) {
                        mutableConfig.update { c -> c.copy(subscribers = c.subscribers.filterNot { it.id == id }) }
                        continue
                    }
                    if (config.value.subscribers.none { it.id == id }) {
                        mutableConfig.update { c -> c.copy(subscribers = c.subscribers + TelegramChat(id, nameOf(chat))) }
                        joined++
                        runCatching {
                            call(token, "sendMessage", formBody("chat_id" to id, "text" to WELCOME))
                        }
                    }
                }
                prefs.edit().putLong(KEY_OFFSET, nextOffset).apply()
                persist()
                joined
            }
        }
    }

    /**
     * Sends [html] (Telegram HTML: <b>, <i>; escape other text with [escapeHtml]) and [photoJpeg] when
     * given to every subscriber. Succeeds when at least one got it;
     * the value is how many did.
     */
    suspend fun sendToAll(html: String, photoJpeg: ByteArray?): Result<Int> = withContext(Dispatchers.IO) {
        refreshSubscribers() // pick up anyone who just subscribed; an error here doesn't stop the alert
        runCatching {
            val c = config.value
            if (c.botToken.isBlank()) throw IllegalStateException("Add the bot token in Settings first.")
            if (c.subscribers.isEmpty()) throw IllegalStateException("No subscribers yet. Workers must open the bot and tap Start.")
            var sent = 0
            var lastError: Throwable? = null
            for (chat in c.subscribers) {
                runCatching {
                    if (photoJpeg != null) {
                        call(c.botToken, "sendPhoto", multipart(chat.id, html, photoJpeg))
                    } else {
                        call(c.botToken, "sendMessage", formBody("chat_id" to chat.id, "text" to html, "parse_mode" to "HTML"))
                    }
                }.onSuccess { sent++ }.onFailure { lastError = it }
            }
            if (sent == 0) throw lastError ?: IOException("No alert was sent.")
            sent
        }
    }

    private fun load(): TelegramConfig {
        val subscribers = runCatching {
            val array = JSONArray(prefs.getString(KEY_SUBSCRIBERS, "[]"))
            List(array.length()) { i -> array.getJSONObject(i).let { TelegramChat(it.getString("id"), it.optString("name")) } }
        }.getOrDefault(emptyList()).ifEmpty {
            // Before the subscriber list there was one saved chat ID: keep it.
            prefs.getString(KEY_OLD_CHAT, "").orEmpty().takeIf { it.isNotBlank() }?.let { listOf(TelegramChat(it, "Worker")) }.orEmpty()
        }
        return TelegramConfig(
            botToken = prefs.getString(KEY_TOKEN, "").orEmpty(),
            botUsername = prefs.getString(KEY_USERNAME, "").orEmpty(),
            subscribers = subscribers,
        )
    }

    private fun persist() {
        val c = config.value
        val array = JSONArray().apply { c.subscribers.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } }
        prefs.edit()
            .putString(KEY_TOKEN, c.botToken)
            .putString(KEY_USERNAME, c.botUsername)
            .putString(KEY_SUBSCRIBERS, array.toString())
            .remove(KEY_OLD_CHAT)
            .apply()
    }

    private fun nameOf(chat: JSONObject): String =
        chat.optString("title").ifBlank {
            listOf(chat.optString("first_name"), chat.optString("last_name")).filter { it.isNotBlank() }.joinToString(" ")
        }.ifBlank { chat.optString("username") }.ifBlank { "Telegram chat" }

    private class Body(val contentType: String, val bytes: ByteArray)

    private fun call(token: String, method: String, body: Body?): JSONObject {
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
        field("parse_mode", "HTML")
        out.write("--$boundary\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"room.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
        out.write(jpeg)
        out.write("\r\n--$boundary--\r\n".toByteArray())
        return Body("multipart/form-data; boundary=$boundary", out.toByteArray())
    }

    private fun friendlyError(code: Int, description: String): String = when {
        code == 401 || code == 404 -> "The bot token is wrong."
        description.contains("chat not found", ignoreCase = true) -> "A subscriber's chat no longer exists."
        description.contains("blocked", ignoreCase = true) -> "A subscriber has blocked the bot."
        description.isNotBlank() -> description
        else -> "Telegram error ($code)."
    }

    companion object {
        /** Escapes text for Telegram's HTML parse mode. */
        fun escapeHtml(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        private const val KEY_TOKEN = "bot_token"
        private const val KEY_USERNAME = "bot_username"
        private const val KEY_SUBSCRIBERS = "subscribers"
        private const val KEY_OFFSET = "update_offset"
        private const val KEY_OLD_CHAT = "chat_id"
        private const val TIMEOUT_MS = 15_000

        private const val WELCOME =
            "\u2705 You will now get reWatt alerts when a room is empty with the lights on.\nSend /stop to unsubscribe."
    }
}

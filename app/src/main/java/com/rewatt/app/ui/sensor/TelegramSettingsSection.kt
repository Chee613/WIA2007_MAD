package com.rewatt.app.ui.sensor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.TelegramAlerter
import com.rewatt.app.energy.TelegramConfig
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private val Ink = Color(0xFF09090B)
private val Muted = Color(0xFF6B7280)
private val Ok = Color(0xFF15803D)
private val Bad = Color(0xFFB91C1C)

/**
 * Settings → Worker alerts (Telegram): the bot and the chat that get an alert when a room stays empty
 * with the lights on. Short steps, then the token and chat ID, then Save and a test alert.
 */
@Composable
fun TelegramSettingsSection(alerter: TelegramAlerter, lights: LightsController) {
    val saved by alerter.config.collectAsStateWithLifecycle()
    val lightsState by lights.state.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf(saved.botToken) }
    var chatId by remember { mutableStateOf(saved.chatId) }
    var showToken by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // text, isError
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
    )

    Column {
        Text("Worker alerts (Telegram)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("Alert the facility worker when a room is empty with the lights on.", fontSize = 13.sp, color = Muted)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECEEEF)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Set-up steps: one idea per line, each with an icon.
            SetupStep(Icons.Outlined.SmartToy, "Create a bot with @BotFather and copy its token.")
            SetupStep(Icons.Outlined.Chat, "From the worker's Telegram, send the bot any message.")
            SetupStep(Icons.Outlined.Search, "Tap Find chat, then Save.")

            Text("BOT TOKEN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF374151))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it; note = null },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showToken = !showToken }) {
                        Icon(
                            if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (showToken) "Hide token" else "Show token",
                        )
                    }
                },
                placeholder = { Text("123456:ABC-DEF…") },
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
            )

            Text("CHAT ID", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF374151))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = chatId,
                    onValueChange = { chatId = it; note = null },
                    leadingIcon = { Icon(Icons.Outlined.Chat, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            alerter.findLatestChat(token)
                                .onSuccess { (id, name) ->
                                    chatId = id
                                    note = "Found: $name" to false
                                }
                                .onFailure { note = (it.message ?: "Couldn't find a chat.") to true }
                            busy = false
                        }
                    },
                    enabled = !busy && token.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Find chat") }
            }

            note?.let { (text, isError) -> NoteLine(text, isError) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        alerter.save(TelegramConfig(token, chatId))
                        note = "Saved." to false
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27272A)),
                ) { Text("Save", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = {
                        alerter.save(TelegramConfig(token, chatId))
                        note = null
                        lights.requestTestAlert()
                    },
                    enabled = !busy && token.isNotBlank() && chatId.isNotBlank(),
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test alert")
                }
            }

            // The last alert, from the room or the Test button.
            lightsState.lastAlertResult?.let { result ->
                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.atMillis))
                NoteLine(
                    if (result.sent) "Last alert sent at $time." else "Last alert failed at $time: ${result.message}",
                    isError = !result.sent,
                )
            }
        }
    }
}

@Composable
private fun SetupStep(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 13.sp, color = Ink)
    }
}

@Composable
private fun NoteLine(text: String, isError: Boolean) {
    val tint = if (isError) Bad else Ok
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 12.sp, color = tint)
    }
}

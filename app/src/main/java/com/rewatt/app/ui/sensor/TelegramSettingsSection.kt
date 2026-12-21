package com.rewatt.app.ui.sensor

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.TouchApp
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.TelegramAlerter
import com.rewatt.app.energy.TelegramChat
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private val Ink = Color(0xFF09090B)
private val Muted = Color(0xFF6B7280)
private val Ok = Color(0xFF15803D)
private val Bad = Color(0xFFB91C1C)

/**
 * Settings → Worker alerts (Telegram): one bot, any number of workers. Each worker opens the bot link
 * and taps Start; every alert goes to all of them.
 */
@Composable
fun TelegramSettingsSection(alerter: TelegramAlerter, lights: LightsController) {
    val config by alerter.config.collectAsStateWithLifecycle()
    val lightsState by lights.state.collectAsStateWithLifecycle()
    var token by remember { mutableStateOf(config.botToken) }
    var showToken by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // text, isError
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
    )
    val refresh: () -> Unit = {
        busy = true
        scope.launch {
            alerter.refreshSubscribers()
                .onSuccess { joined -> note = (if (joined == 0) "No new subscribers." else "$joined new subscriber(s).") to false }
                .onFailure { note = (it.message ?: "Couldn't reach Telegram.") to true }
            busy = false
        }
    }

    Column {
        Text("Worker alerts (Telegram)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("Every subscribed worker is alerted when a room is empty with the lights on.", fontSize = 13.sp, color = Muted)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECEEEF)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Set-up steps: one idea per line, each with an icon.
            SetupStep(Icons.Outlined.SmartToy, "Create a bot with @BotFather and paste its token.")
            SetupStep(Icons.Outlined.Share, "Share the bot link with every worker.")
            SetupStep(Icons.Outlined.TouchApp, "Each worker opens it and taps Start.")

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
                placeholder = { Text("Paste the token from @BotFather") },
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
            )
            Button(
                onClick = {
                    alerter.saveToken(token)
                    refresh()
                },
                enabled = !busy && token.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27272A)),
            ) { Text("Save token", fontWeight = FontWeight.Bold) }

            // The link workers open to subscribe, with copy and share.
            config.botLink?.let { link ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(link, modifier = Modifier.weight(1f), fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(link))
                        note = "Link copied." to false
                    }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy bot link") }
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "Get reWatt energy alerts: open $link and tap Start.")
                        context.startActivity(Intent.createChooser(send, "Share bot link"))
                    }) { Icon(Icons.Outlined.Share, contentDescription = "Share bot link") }
                }
            }

            // Subscribers.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Group, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "SUBSCRIBERS (${config.subscribers.size})",
                    modifier = Modifier.weight(1f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF374151),
                )
                IconButton(onClick = refresh, enabled = !busy && config.botToken.isNotBlank()) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Check for new subscribers")
                }
            }
            if (config.subscribers.isEmpty()) {
                Text("Nobody yet. Workers appear here after they tap Start.", fontSize = 13.sp, color = Muted)
            } else {
                config.subscribers.forEach { chat -> SubscriberRow(chat, onRemove = { alerter.removeSubscriber(chat.id) }) }
            }

            note?.let { (text, isError) -> NoteLine(text, isError) }

            OutlinedButton(
                onClick = {
                    note = null
                    lights.requestTestAlert()
                },
                enabled = !busy && config.ready,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send test alert to everyone")
            }

            // The last alert, from the room or the Test button.
            lightsState.lastAlertResult?.let { result ->
                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(result.atMillis))
                NoteLine(
                    if (result.sent) "Last alert at $time: ${result.message.lowercase()}." else "Last alert failed at $time: ${result.message}",
                    isError = !result.sent,
                )
            }
        }
    }
}

@Composable
private fun SubscriberRow(chat: TelegramChat, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF229ED9)),
            contentAlignment = Alignment.Center,
        ) {
            Text(chat.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(chat.name, modifier = Modifier.weight(1f), fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = "Remove ${chat.name}", tint = Muted)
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

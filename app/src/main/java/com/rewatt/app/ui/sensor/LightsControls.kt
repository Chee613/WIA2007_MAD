package com.rewatt.app.ui.sensor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rewatt.app.energy.LightsController
import com.rewatt.app.energy.LightsState
import java.util.Calendar
import java.util.Date

private val BulbYellow = Color(0xFFF9E231)
private val GlassGrey = Color(0xFFC9CBCD)
private val BaseGrey = Color(0xFF919497)
private val BaseStripe = Color(0xFF76797C)
private val AircondBlue = Color(0xFF38BDF8)
private val IconOffGrey = Color(0xFFB8BBBE)
private val FanTeal = Color(0xFF14B8A6)

/**
 * Flat light bulb: all grey when off, yellow glass with three small "glow" dots on its left when on.
 * [on] null (no reading yet) draws the off bulb faded.
 */
@Composable
internal fun BulbIcon(on: Boolean?, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val glass by animateColorAsState(if (on == true) BulbYellow else GlassGrey, label = "bulbGlass")
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f // drawn on a 24×24 grid
        val alpha = if (on == null) 0.45f else 1f
        if (on == true) {
            // Soft halo so a lit bulb stands out even when small.
            drawCircle(
                Brush.radialGradient(
                    listOf(BulbYellow.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(14f * u, 9.4f * u),
                    radius = 12f * u,
                ),
                radius = 12f * u,
                center = Offset(14f * u, 9.4f * u),
            )
            listOf(Offset(4.2f, 4.6f), Offset(2.4f, 10.2f), Offset(4.2f, 15.8f)).forEach {
                drawCircle(BulbYellow, radius = 1.4f * u, center = Offset(it.x * u, it.y * u))
            }
        }
        // Glass: round top narrowing into the neck.
        drawCircle(glass, radius = 6.6f * u, center = Offset(14f * u, 9.4f * u), alpha = alpha)
        drawRect(glass, topLeft = Offset(11.1f * u, 12.5f * u), size = Size(5.8f * u, 5.8f * u), alpha = alpha)
        // Screw base with two thread stripes.
        drawRoundRect(
            BaseGrey,
            topLeft = Offset(10.8f * u, 18f * u),
            size = Size(6.4f * u, 4.8f * u),
            cornerRadius = CornerRadius(1.6f * u),
            alpha = alpha,
        )
        listOf(19.6f, 21.4f).forEach { y ->
            drawLine(
                BaseStripe,
                start = Offset(10.4f * u, (y + 0.4f) * u),
                end = Offset(17.6f * u, (y - 0.4f) * u),
                strokeWidth = 1.1f * u,
                cap = StrokeCap.Round,
                alpha = alpha,
            )
        }
    }
}

/** Snowflake in the bulb's style: grey when off, blue with three small dots on its left when on. */
@Composable
internal fun AircondIcon(on: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val tint by animateColorAsState(if (on) AircondBlue else IconOffGrey, label = "aircondTint")
    Box(modifier.size(size)) {
        if (on) {
            Canvas(Modifier.fillMaxSize()) {
                val u = this.size.minDimension / 24f
                drawCircle(
                    Brush.radialGradient(
                        listOf(AircondBlue.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(14f * u, 12f * u),
                        radius = 12f * u,
                    ),
                    radius = 12f * u,
                    center = Offset(14f * u, 12f * u),
                )
                listOf(Offset(4.2f, 4.6f), Offset(2.4f, 12f), Offset(4.2f, 19.4f)).forEach {
                    drawCircle(AircondBlue, radius = 1.4f * u, center = Offset(it.x * u, it.y * u))
                }
            }
        }
        Icon(
            Icons.Filled.AcUnit,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(size * 0.72f)
                .offset(x = -(size * 0.06f)),
        )
    }
}

/** Three-blade fan around a hub, drawn on a 24×24 grid in [tint]; it turns while [spinning]. */
@Composable
internal fun FanGlyph(tint: Color, spinning: Boolean, modifier: Modifier = Modifier) {
    val angle by rememberInfiniteTransition(label = "fanSpin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1200, easing = LinearEasing)),
        label = "fanAngle",
    )
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val center = Offset(12f * u, 12f * u)
        val blade = Path().apply {
            moveTo(12f * u, 12f * u)
            cubicTo(8.6f * u, 9.4f * u, 8.8f * u, 2.6f * u, 12.8f * u, 2.2f * u)
            cubicTo(16.6f * u, 2f * u, 16.4f * u, 8.2f * u, 12f * u, 12f * u)
            close()
        }
        rotate(if (spinning) angle else 0f, pivot = center) {
            repeat(3) { i ->
                rotate(i * 120f, pivot = center) { drawPath(blade, tint) }
            }
        }
        drawCircle(tint, radius = 2.6f * u, center = center)
        drawCircle(Color.White, radius = 1f * u, center = center)
    }
}

/** Fan in the bulb's style: grey when off, teal and turning with three small dots on its left when on. */
@Composable
internal fun FanIcon(on: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val tint by animateColorAsState(if (on) FanTeal else IconOffGrey, label = "fanTint")
    Box(modifier.size(size)) {
        if (on) {
            Canvas(Modifier.fillMaxSize()) {
                val u = this.size.minDimension / 24f
                drawCircle(
                    Brush.radialGradient(
                        listOf(FanTeal.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(14f * u, 12f * u),
                        radius = 12f * u,
                    ),
                    radius = 12f * u,
                    center = Offset(14f * u, 12f * u),
                )
                listOf(Offset(4.2f, 4.6f), Offset(2.4f, 12f), Offset(4.2f, 19.4f)).forEach {
                    drawCircle(FanTeal, radius = 1.4f * u, center = Offset(it.x * u, it.y * u))
                }
            }
        }
        FanGlyph(
            tint = tint,
            spinning = on,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(size * 0.72f)
                .offset(x = -(size * 0.06f)),
        )
    }
}

/**
 * The lights, aircond and fan icons, stacked (landscape occupancy card). The lights icon shows what the
 * camera sees (read-only); tapping aircond or fan marks it on ⇄ off.
 */
@Composable
internal fun LightsAndAircondColumn(
    lights: LightsState,
    onToggleAircond: () -> Unit,
    onToggleFan: () -> Unit,
    modifier: Modifier = Modifier,
    showLights: Boolean = lights.lightsOn != null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showLights) {
            BulbIcon(on = lights.lightsOn, size = 30.dp)
        }
        AircondIcon(
            on = lights.aircondOn,
            size = 28.dp,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = onToggleAircond,
            ),
        )
        FanIcon(
            on = lights.fanOn,
            size = 28.dp,
            modifier = Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = onToggleFan,
            ),
        )
    }
}

/** Size of [CeilingLight]: the light itself is the top [CEILING_LIGHT_DRAWN_HEIGHT]; the rest is tap area. */
internal val CEILING_LIGHT_WIDTH = 76.dp
internal val CEILING_LIGHT_HEIGHT = 26.dp
internal val CEILING_LIGHT_DRAWN_HEIGHT = 16.dp

/** 0 (off) → 1 (on), eased, so the bulb and the card light up and dim smoothly. */
@Composable
internal fun lightGlow(on: Boolean?): Float =
    animateFloatAsState(if (on == true) 1f else 0f, animationSpec = tween(durationMillis = 700), label = "lightGlow").value

/**
 * A modern surface-mounted ceiling light, flush with the top edge of the box: a thin mounting plate, a
 * slim housing and a frosted diffuser. Off: light grey diffuser. On ([glow] 1): the diffuser glows warm
 * white and light spills down from it. Unknown (no reading yet): the off light, faded. Only the top
 * [CEILING_LIGHT_DRAWN_HEIGHT] is drawn; the space below makes it easier to tap.
 */
@Composable
internal fun CeilingLight(on: Boolean?, glow: Float, modifier: Modifier = Modifier) {
    Canvas(modifier.size(CEILING_LIGHT_WIDTH, CEILING_LIGHT_HEIGHT)) {
        val u = size.width / 76f // drawn on a 76-wide grid, 16 high
        val faded = if (on == null) 0.5f else 1f

        // Light spilling down (on), drawn first so the fitting sits on top of it.
        if (glow > 0f) {
            val center = Offset(38f * u, 13f * u)
            drawOval(
                Brush.radialGradient(
                    listOf(Color(0xFFFFF4C2).copy(alpha = 0.9f * glow), Color(0xFFFFE27A).copy(alpha = 0f)),
                    center = center,
                    radius = 34f * u,
                ),
                topLeft = Offset(4f * u, -6f * u),
                size = Size(68f * u, 38f * u),
            )
        }

        // Mounting plate on the ceiling, then the slim housing.
        drawRoundRect(
            Color(0xFFB8BCC2),
            topLeft = Offset(24f * u, 0f),
            size = Size(28f * u, 3f * u),
            cornerRadius = CornerRadius(1f * u),
            alpha = faded,
        )
        drawRoundRect(
            Color(0xFFF3F4F6),
            topLeft = Offset(6f * u, 2.5f * u),
            size = Size(64f * u, 6f * u),
            cornerRadius = CornerRadius(2.5f * u),
            alpha = faded,
        )
        drawLine(Color(0xFFD1D5DB), Offset(7f * u, 8.4f * u), Offset(69f * u, 8.4f * u), strokeWidth = 0.6f * u, alpha = faded)

        // Frosted diffuser: a shallow dome under the housing.
        val diffuserTop = lerp(Color(0xFFE5E7EB), Color(0xFFFFFDF2), glow)
        val diffuserBottom = lerp(Color(0xFFD1D5DB), Color(0xFFFFE68A), glow)
        drawRoundRect(
            Brush.verticalGradient(listOf(diffuserTop, diffuserBottom), startY = 8f * u, endY = 15.5f * u),
            topLeft = Offset(8f * u, 8f * u),
            size = Size(60f * u, 7.5f * u),
            cornerRadius = CornerRadius(7f * u, 5f * u),
            alpha = faded,
        )
        // A soft sheen along the diffuser.
        drawLine(
            Color.White.copy(alpha = 0.7f),
            Offset(16f * u, 10f * u),
            Offset(40f * u, 10f * u),
            strokeWidth = 1f * u,
            cap = StrokeCap.Round,
            alpha = faded,
        )
    }
}

/**
 * The ceiling light lighting the card like a projector ([glow] 0…1): a beam of warm light from the
 * diffuser, widening down over the words to the bottom of the card, a bright spot right under the
 * light, and a soft warm wash over the whole card. [lightStartX] / [lightWidth] / [lightBottomY]: where
 * the light is, from the card's top-left corner.
 */
internal fun Modifier.ceilingLightBeam(glow: Float, lightStartX: Dp, lightWidth: Dp, lightBottomY: Dp): Modifier = drawBehind {
    if (glow <= 0f) return@drawBehind
    val top = lightBottomY.toPx()
    val left = lightStartX.toPx() + lightWidth.toPx() * 0.12f
    val right = lightStartX.toPx() + lightWidth.toPx() * 0.88f
    val centerX = (left + right) / 2f
    val bottom = size.height

    // The whole card a little warmer.
    drawRect(Color(0xFFFFF6D6).copy(alpha = 0.45f * glow))

    // Beam: a wide soft cone, then a narrower bright core inside it.
    fun cone(spread: Float, alphaTop: Float, alphaMid: Float) {
        val path = Path().apply {
            moveTo(left, top)
            lineTo(right, top)
            lineTo(right + spread, bottom)
            lineTo(left - spread, bottom)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(
                0f to Color(0xFFFFE27A).copy(alpha = alphaTop * glow),
                0.55f to Color(0xFFFFEDB0).copy(alpha = alphaMid * glow),
                1f to Color(0xFFFFF4CC).copy(alpha = 0f),
                startY = top,
                endY = bottom,
            ),
        )
    }
    cone(spread = (right - left) * 1.1f, alphaTop = 0.45f, alphaMid = 0.22f)
    cone(spread = (right - left) * 0.45f, alphaTop = 0.65f, alphaMid = 0.3f)

    // Hot spot right under the diffuser.
    drawOval(
        Brush.radialGradient(
            listOf(Color(0xFFFFF7D1).copy(alpha = 0.95f * glow), Color(0xFFFFE27A).copy(alpha = 0f)),
            center = Offset(centerX, top),
            radius = (right - left) * 0.7f,
        ),
        topLeft = Offset(centerX - (right - left) * 0.7f, top - (right - left) * 0.25f),
        size = Size((right - left) * 1.4f, (right - left) * 0.6f),
    )
}

/** Aircond switch in the Room card: "AC ON" (blue) / "AC OFF" (grey); tap to switch. */
@Composable
internal fun AircondPill(on: Boolean, onToggle: () -> Unit) {
    DevicePill(
        label = if (on) "AC ON" else "AC OFF",
        on = on,
        onColor = Color(0xFF0284C7),
        onBackground = Color(0xFFE0F2FE),
        onToggle = onToggle,
    ) { tint -> Icon(Icons.Filled.AcUnit, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp)) }
}

/** Fan switch in the Room card, same style as [AircondPill]: "FAN ON" (teal, turning) / "FAN OFF" (grey). */
@Composable
internal fun FanPill(on: Boolean, onToggle: () -> Unit) {
    DevicePill(
        label = if (on) "FAN ON" else "FAN OFF",
        on = on,
        onColor = Color(0xFF0D9488),
        onBackground = Color(0xFFCCFBF1),
        onToggle = onToggle,
    ) { tint -> FanGlyph(tint = tint, spinning = on, modifier = Modifier.size(14.dp)) }
}

@Composable
private fun DevicePill(
    label: String,
    on: Boolean,
    onColor: Color,
    onBackground: Color,
    onToggle: () -> Unit,
    icon: @Composable (tint: Color) -> Unit,
) {
    val background by animateColorAsState(if (on) onBackground else Color.White.copy(alpha = 0.7f), label = "devicePillBg")
    val tint by animateColorAsState(if (on) onColor else Color(0xFF9CA3AF), label = "devicePillTint")
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(start = 7.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(tint)
        Spacer(Modifier.width(3.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1, softWrap = false)
    }
}

/** Small square button in the Room card: tinted while [active]. */
@Composable
internal fun RoomActionButton(
    label: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    activeBackground: Color,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(if (active) activeBackground else Color.White, label = "roomButtonBg")
    val tint by animateColorAsState(if (active) activeColor else Color(0xFF6B7280), label = "roomButtonTint")
    Column(
        modifier = Modifier
            .width(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF09090B), maxLines = 1)
        Text(detail, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = tint, maxLines = 1)
    }
}

/** The Test alert and worker Alerts buttons of the Room card. */
@Composable
internal fun RoomLightsButtons(lights: LightsState, onTestAlert: (() -> Unit)?, onToggleAlerts: () -> Unit) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onTestAlert != null) RoomActionButton(
            label = "Test",
            detail = lastAlertLabel(context, lights),
            icon = Icons.AutoMirrored.Outlined.Send,
            active = lights.lastAlertResult?.sent == true,
            activeColor = Color(0xFF4F46E5),
            activeBackground = Color(0xFFE0E7FF),
            onClick = onTestAlert,
        )
        RoomActionButton(
            label = "Alerts",
            detail = if (lights.alertsOn) "ON" else "OFF",
            icon = Icons.Outlined.NotificationsActive,
            active = lights.alertsOn,
            activeColor = Color(0xFF15803D),
            activeBackground = Color(0xFFDCFCE7),
            onClick = onToggleAlerts,
        )
    }
}

/** "Sent 2:21 PM" after the last alert went out, "Failed" when it didn't, "Send" before the first. */
private fun lastAlertLabel(context: android.content.Context, lights: LightsState): String {
    val result = lights.lastAlertResult ?: return "Send"
    return if (result.sent) "Sent ${formatTime(context, result.atMillis)}" else "Failed"
}

/**
 * Landscape ENERGY: Test alert and worker Alerts as a small floating pill just left of the menu, styled like
 * the menu's tabs (icon over a short label). Active: the button fills with its colour (indigo /
 * green) and the label shows the state ("SENT 2:21 PM", "ALERTS ON").
 */
@Composable
internal fun LightsMenuPill(lights: LightsState, onTestAlert: (() -> Unit)?, onToggleAlerts: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .height(BOTTOM_BAR_HEIGHT)
            .floatingPill(),
    ) {
        if (onTestAlert != null) LightsMenuButton(
            label = lastAlertLabel(context, lights).uppercase().let { if (it == "SEND") "TEST" else it },
            icon = Icons.AutoMirrored.Outlined.Send,
            active = lights.lastAlertResult?.sent == true,
            activeColor = Color(0xFF4F46E5),
            activeBackground = Color(0xFFE0E7FF),
            onClick = onTestAlert,
        )
        LightsMenuButton(
            label = if (lights.alertsOn) "ALERTS ON" else "ALERTS",
            icon = Icons.Outlined.NotificationsActive,
            active = lights.alertsOn,
            activeColor = Color(0xFF15803D),
            activeBackground = Color(0xFFDCFCE7),
            onClick = onToggleAlerts,
        )
    }
}

@Composable
private fun LightsMenuButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    activeBackground: Color,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(if (active) activeBackground else Color.Transparent, label = "menuButtonBg")
    val tint by animateColorAsState(if (active) activeColor else Color(0xFF6B7280), label = "menuButtonTint")
    Column(
        modifier = Modifier
            .width(78.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp, color = tint, maxLines = 1, softWrap = false)
    }
}

/** The occupancy card while the alert countdown runs: "ALERT IN 8 s". */
@Composable
internal fun LightsOffCountdown(secondsLeft: Int, wide: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BulbIcon(on = true, size = 16.dp)
            Spacer(Modifier.width(4.dp))
            Text(
                "ALERT IN",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF92400E),
                maxLines = 1,
                softWrap = false,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$secondsLeft", fontSize = if (wide) 40.sp else 44.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
            Text("s", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309), modifier = Modifier.padding(bottom = 8.dp))
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text("ROOM EMPTY", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309), maxLines = 1)
        }
    }
}

private fun formatTime(context: android.content.Context, millis: Long): String =
    android.text.format.DateFormat.getTimeFormat(context).format(Date(millis))

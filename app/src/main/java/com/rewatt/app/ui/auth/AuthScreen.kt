package com.rewatt.app.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rewatt.app.R

private val Ink = Color(0xFF09090B)
private val Muted = Color(0xFF6B7280)
private val Brand = Color(0xFF0E7C66)
private val Danger = Color(0xFFB91C1C)

private enum class AuthMode { SIGN_IN, SIGN_UP }

/**
 * Sign in / create account. One centred column (at most 420 dp wide), so it reads the same on a
 * phone in portrait, in landscape and on a tablet; it scrolls when the keyboard is up.
 */
@Composable
fun AuthScreen(
    form: AuthFormState,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (name: String, email: String, password: String, confirm: String) -> Unit,
    onForgotPassword: (email: String) -> Unit,
    onClearMessages: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(AuthMode.SIGN_IN) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        if (mode == AuthMode.SIGN_IN) onSignIn(email, password) else onSignUp(name, email, password, confirm)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FAFB))
            .safeDrawingPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = "reWatt logo",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.height(16.dp))
            AnimatedContent(targetState = mode, label = "authTitle") { m ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (m == AuthMode.SIGN_IN) "Sign in to reWatt" else "Create your account",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (m == AuthMode.SIGN_IN) "Save energy and keep rooms safe at UM." else "New accounts start with the User role.",
                        fontSize = 14.sp,
                        color = Muted,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))

            AnimatedVisibility(visible = mode == AuthMode.SIGN_UP) {
                Column {
                    AuthField(name, { name = it; onClearMessages() }, "Full name", Icons.Outlined.Person, KeyboardType.Text)
                    Spacer(Modifier.height(12.dp))
                }
            }
            AuthField(email, { email = it; onClearMessages() }, "UM email", Icons.Outlined.Email, KeyboardType.Email)
            Spacer(Modifier.height(12.dp))
            PasswordField(
                value = password,
                onValueChange = { password = it; onClearMessages() },
                label = "Password",
                last = mode == AuthMode.SIGN_IN,
                onDone = submit,
            )
            AnimatedVisibility(visible = mode == AuthMode.SIGN_UP) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    PasswordField(confirm, { confirm = it; onClearMessages() }, "Confirm password", last = true, onDone = submit)
                }
            }

            if (mode == AuthMode.SIGN_IN) {
                TextButton(
                    onClick = { onForgotPassword(email) },
                    enabled = !form.busy,
                    modifier = Modifier.align(Alignment.End),
                ) { Text("Forgot password?", color = Brand, fontWeight = FontWeight.SemiBold) }
            } else {
                Spacer(Modifier.height(16.dp))
            }

            // One message line at a time (error wins), never stacked.
            val message = form.error?.let { it to true } ?: form.info?.let { it to false }
            AnimatedVisibility(visible = message != null) {
                message?.let { (text, isError) -> MessageLine(text, isError) }
            }
            Spacer(Modifier.height(12.dp))

            Button(
                onClick = submit,
                enabled = !form.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
            ) {
                if (form.busy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text(if (mode == AuthMode.SIGN_IN) "Sign in" else "Create account", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    mode = if (mode == AuthMode.SIGN_IN) AuthMode.SIGN_UP else AuthMode.SIGN_IN
                    confirm = ""
                    onClearMessages()
                },
                enabled = !form.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink),
            ) {
                Text(
                    if (mode == AuthMode.SIGN_IN) "Create an account" else "I already have an account",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (mode == AuthMode.SIGN_UP) {
                Spacer(Modifier.height(20.dp))
                RoleNote()
            }
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    last: Boolean,
    onDone: () -> Unit,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand,
    focusedLeadingIconColor = Brand,
    focusedLabelColor = Brand,
    cursorColor = Brand,
    unfocusedContainerColor = Color.White,
    focusedContainerColor = Color.White,
)

@Composable
private fun MessageLine(text: String, isError: Boolean) {
    val tint = if (isError) Danger else Brand
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = tint, fontSize = 13.sp)
    }
}

/** What each role can do, one short line per role. */
@Composable
private fun RoleNote() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RoleLine(Icons.Outlined.Person, "User: view energy and security, test alerts, arm the camera.")
        RoleLine(Icons.Outlined.Shield, "Admin: also manages faces, Telegram alerts and users.")
    }
}

@Composable
private fun RoleLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = Muted)
    }
}

package com.rewatt.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rewatt.app.data.UserProfile
import com.rewatt.app.data.UserRole

private val Ink = Color(0xFF09090B)
private val Muted = Color(0xFF6B7280)
private val AdminTint = Color(0xFF0E7C66)
private val UserTint = Color(0xFF246A9B)

private fun UserRole.label() = if (this == UserRole.ADMIN) "Admin" else "User"
private fun UserRole.tint() = if (this == UserRole.ADMIN) AdminTint else UserTint

private fun initialsOf(profile: UserProfile): String {
    val source = profile.name.ifBlank { profile.email }
    return source.split(' ', '.', '@').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
}

/** Header chip: initials and role; tap for the account details and Sign out. */
@Composable
fun AccountMenu(profile: UserProfile, onSignOut: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFF3F4F6))
                .clickable { open = true }
                .semantics { contentDescription = "Account: ${profile.name.ifBlank { profile.email }}, ${profile.role.label()}" }
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(profile, 28)
            Spacer(Modifier.width(8.dp))
            Text(profile.role.label().uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = profile.role.tint())
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(profile.name.ifBlank { "No name" }, fontWeight = FontWeight.Bold, color = Ink)
                Text(profile.email, fontSize = 13.sp, color = Muted)
                Spacer(Modifier.size(6.dp))
                RoleBadge(profile.role)
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Sign out") },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                onClick = {
                    open = false
                    onSignOut()
                },
            )
        }
    }
}

@Composable
private fun Avatar(profile: UserProfile, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(profile.role.tint()),
        contentAlignment = Alignment.Center,
    ) {
        Text(initialsOf(profile), color = Color.White, fontSize = (sizeDp * 0.4f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RoleBadge(role: UserRole) {
    Text(
        role.label(),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(role.tint().copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = role.tint(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** Settings → Users (admins only): every account, with a button to make it an admin or a user. */
@Composable
fun UsersSection(viewModel: AuthViewModel, me: UserProfile) {
    val usersFlow = remember { viewModel.allUsers() }
    val result by usersFlow.collectAsState(initial = null)
    val roleError by viewModel.roleError.collectAsStateWithLifecycle()

    Column {
        Text("Users", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text("Choose who can manage this app.", fontSize = 13.sp, color = Muted)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFECEEEF)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val error = result?.exceptionOrNull()?.let(com.rewatt.app.data.AuthRepository::messageFor) ?: roleError
            if (error != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = Color(0xFFB91C1C), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(error, fontSize = 13.sp, color = Color(0xFFB91C1C))
                }
            }
            val users = result?.getOrNull()
            when {
                result == null -> Text("Loading users…", fontSize = 13.sp, color = Muted)
                users.isNullOrEmpty() -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Group, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("No users yet.", fontSize = 13.sp, color = Muted)
                }
                else -> users.forEach { user -> UserRow(user, isMe = user.uid == me.uid, onSetRole = { viewModel.setRole(user.uid, it) }) }
            }
        }
    }
}

@Composable
private fun UserRow(user: UserProfile, isMe: Boolean, onSetRole: (UserRole) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(user, 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                user.name.ifBlank { "No name" } + if (isMe) " (you)" else "",
                fontWeight = FontWeight.SemiBold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(user.email, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (isMe) {
            // An admin can't remove their own admin role (the app would lose its last admin).
            RoleBadge(user.role)
        } else {
            val next = if (user.role == UserRole.ADMIN) UserRole.USER else UserRole.ADMIN
            OutlinedButton(onClick = { onSetRole(next) }, shape = RoundedCornerShape(12.dp)) {
                Text(if (next == UserRole.ADMIN) "Make admin" else "Make user", fontSize = 12.sp)
            }
        }
    }
}

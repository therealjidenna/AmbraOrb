package com.ambra.orb.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambra.orb.engine.OrbState
import com.ambra.orb.engine.OrbVisual

private val Gold = Color(0xFFFFC83D)
private val Card = Color(0xFF141416)
private val Muted = Color(0xFF8E8E93)
private val Line = Color(0xFF2C2C2E)

@Composable
fun HomeScreen(
    overlayAllowed: Boolean,
    notificationsAllowed: Boolean,
    running: Boolean,
    state: OrbState,
    onAllowOverlay: () -> Unit,
    onAllowNotifications: () -> Unit,
    onToggleOrb: (Boolean) -> Unit,
    onSelectState: (OrbState) -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenBackend: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Ambra Orb", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        OrbVisual(state, Modifier.size(180.dp))
        Text(state.label, color = Muted, fontSize = 15.sp)
        Spacer(Modifier.height(16.dp))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            OrbState.entries.forEach { item ->
                val selected = item == state
                Text(
                    item.label,
                    color = if (selected) Color.Black else Color.White,
                    fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) Gold else Color.Transparent)
                        .clickable { onSelectState(item) }
                        .padding(vertical = 10.dp)
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        Group {
            PermissionRow("Display over other apps", overlayAllowed, onAllowOverlay)
            HorizontalDivider(color = Line)
            PermissionRow("Notifications", notificationsAllowed, onAllowNotifications)
        }
        Spacer(Modifier.height(16.dp))
        Group {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenBackend).padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AI connection", color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text("Set up ›", color = Gold, fontSize = 17.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Group {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show floating orb", color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = running,
                    onCheckedChange = onToggleOrb,
                    enabled = overlayAllowed,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = Gold, checkedThumbColor = Color.White,
                        uncheckedTrackColor = Line, uncheckedThumbColor = Color.White,
                        uncheckedBorderColor = Line
                    )
                )
            }
        }
        Text(
            "Tap the orb to chat. Drag to move. Long-press to hide.",
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Open assistant", color = Color.Black, fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Gold)
                .clickable(onClick = onOpenAssistant)
                .padding(vertical = 16.dp)
        )
    }
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .border(1.dp, Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp),
        content = content
    )
}

@Composable
private fun PermissionRow(title: String, allowed: Boolean, onAllow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !allowed, onClick = onAllow).padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Text(
            if (allowed) "Allowed" else "Allow ›",
            color = if (allowed) Muted else Gold, fontSize = 17.sp
        )
    }
}

package com.sara.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sara.ai.ui.components.AiOrb

@Composable
fun HomeScreen(
    state: SaraUiState,
    onMicClick: () -> Unit,
    onQuickAction: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.width(40.dp))
            Text(
                text = "SARA",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp
            )
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }

        if (!state.hasApiKey) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Add your Gemini API key in Settings to start.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(Modifier.height(16.dp))
        AiOrb(state = state.orb)
        Spacer(Modifier.height(8.dp))
        Text(
            text = state.statusText,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium
        )
        if (state.partialSpeech.isNotBlank()) {
            Text(
                text = "\"${state.partialSpeech}\"",
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onMicClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(28.dp)
        ) {
            Text("🎙  Speak to SARA", fontSize = 16.sp)
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickButton("Apps", Modifier.weight(1f)) { onQuickAction("App launcher") }
            QuickButton("YouTube", Modifier.weight(1f)) { onQuickAction("YouTube control") }
            QuickButton("Coding", Modifier.weight(1f)) { onQuickAction("Coding mode") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickButton("Screen Control", Modifier.weight(1f)) { onQuickAction("Screen control") }
            QuickButton("AI Chat", Modifier.weight(1f), onOpenChat)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            QuickButton("Alarm", Modifier.weight(1f)) { onQuickAction("Alarm") }
            QuickButton("Calendar", Modifier.weight(1f)) { onQuickAction("Calendar") }
            QuickButton("Bluetooth", Modifier.weight(1f)) { onQuickAction("Bluetooth") }
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "Recent Tasks",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))

        val recent = state.messages.filter { !it.fromSara }.takeLast(3).reversed()
        if (recent.isEmpty()) {
            Text("No tasks yet. Say something to SARA.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            recent.forEach { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = msg.text,
                        modifier = Modifier.padding(12.dp),
                        maxLines = 2,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Text(label, fontSize = 13.sp)
    }
}

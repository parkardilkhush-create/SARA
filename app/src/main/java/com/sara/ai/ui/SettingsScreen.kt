package com.sara.ai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sara.ai.ai.AIRouter
import com.sara.ai.ai.PromptManager
import com.sara.ai.data.AppSettings

@Composable
fun SettingsScreen(
    state: SaraUiState,
    onBack: () -> Unit,
    onSave: (geminiKey: String, openRouterKey: String, settings: AppSettings) -> Unit,
    onTest: (geminiKey: String, openRouterKey: String, settings: AppSettings) -> Unit,
    onClearKey: (provider: String) -> Unit,
    onClearChat: () -> Unit
) {
    // API key drafts are kept in memory only, never in saved instance state.
    var geminiKey by remember { mutableStateOf("") }
    var openRouterKey by remember { mutableStateOf("") }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showOpenRouterKey by remember { mutableStateOf(false) }

    var provider by remember { mutableStateOf(state.settings.provider) }
    var fallbackEnabled by remember { mutableStateOf(state.settings.fallbackEnabled) }
    var model by remember { mutableStateOf(state.settings.model) }
    var openRouterModel by remember { mutableStateOf(state.settings.openRouterModel) }
    var temperature by remember { mutableFloatStateOf(state.settings.temperature) }
    var maxTokens by remember { mutableStateOf(state.settings.maxOutputTokens.toString()) }
    var systemPrompt by remember { mutableStateOf(state.settings.systemPrompt) }
    var languageTag by remember { mutableStateOf(state.settings.languageTag) }
    var speechRate by remember { mutableFloatStateOf(state.settings.speechRate) }
    var pitch by remember { mutableFloatStateOf(state.settings.pitch) }
    var autoSpeak by remember { mutableStateOf(state.settings.autoSpeak) }

    fun draft() = AppSettings(
        provider = provider,
        fallbackEnabled = fallbackEnabled,
        model = model.trim().ifBlank { "gemini-2.5-flash" },
        openRouterModel = openRouterModel.trim().ifBlank { "google/gemini-2.5-flash" },
        temperature = temperature,
        maxOutputTokens = maxTokens.toIntOrNull()?.coerceIn(64, 8192) ?: 1024,
        systemPrompt = systemPrompt.ifBlank { PromptManager.DEFAULT_SYSTEM_PROMPT },
        languageTag = languageTag.trim().ifBlank { "en-IN" },
        speechRate = speechRate,
        pitch = pitch,
        autoSpeak = autoSpeak
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }

        SectionTitle("AI BRAIN (GEMINI / OPENROUTER)")

        Text("Primary provider", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ProviderChoice(
                label = "Gemini",
                selected = provider == AIRouter.PROVIDER_GEMINI,
                modifier = Modifier.weight(1f)
            ) { provider = AIRouter.PROVIDER_GEMINI }
            ProviderChoice(
                label = "OpenRouter",
                selected = provider == AIRouter.PROVIDER_OPENROUTER,
                modifier = Modifier.weight(1f)
            ) { provider = AIRouter.PROVIDER_OPENROUTER }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Auto fallback to the other provider when one fails or hits its limit",
                modifier = Modifier.weight(1f)
            )
            Switch(checked = fallbackEnabled, onCheckedChange = { fallbackEnabled = it })
        }

        // Gemini
        Spacer(Modifier.height(12.dp))
        Text(
            if (state.hasGeminiKey) "Gemini key: saved (encrypted)" else "Gemini key: not set",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = geminiKey,
            onValueChange = { geminiKey = it },
            label = { Text("Gemini API key (leave blank to keep existing)") },
            singleLine = true,
            visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { showGeminiKey = !showGeminiKey }) {
            Text(if (showGeminiKey) "Hide Gemini key" else "Show Gemini key")
        }
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("Gemini model (e.g. gemini-2.5-flash)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // OpenRouter
        Spacer(Modifier.height(12.dp))
        Text(
            if (state.hasOpenRouterKey) "OpenRouter key: saved (encrypted)" else "OpenRouter key: not set",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = openRouterKey,
            onValueChange = { openRouterKey = it },
            label = { Text("OpenRouter API key (leave blank to keep existing)") },
            singleLine = true,
            visualTransformation = if (showOpenRouterKey) VisualTransformation.None else PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { showOpenRouterKey = !showOpenRouterKey }) {
            Text(if (showOpenRouterKey) "Hide OpenRouter key" else "Show OpenRouter key")
        }
        OutlinedTextField(
            value = openRouterModel,
            onValueChange = { openRouterModel = it },
            label = { Text("OpenRouter model (e.g. google/gemini-2.5-flash)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Shared generation settings
        Spacer(Modifier.height(12.dp))
        Text("Temperature: ${"%.2f".format(temperature)}")
        Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0f..1f)
        OutlinedTextField(
            value = maxTokens,
            onValueChange = { maxTokens = it.filter(Char::isDigit) },
            label = { Text("Max output tokens (64–8192)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = systemPrompt,
            onValueChange = { systemPrompt = it },
            label = { Text("System prompt") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4
        )

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                onSave(geminiKey, openRouterKey, draft())
                geminiKey = ""
                openRouterKey = ""
            }) { Text("SAVE") }
            OutlinedButton(onClick = { onTest(geminiKey, openRouterKey, draft()) }) { Text("TEST CONNECTION") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { onClearKey(AIRouter.PROVIDER_GEMINI) }, modifier = Modifier.fillMaxWidth()) {
            Text("CLEAR GEMINI KEY")
        }
        OutlinedButton(onClick = { onClearKey(AIRouter.PROVIDER_OPENROUTER) }, modifier = Modifier.fillMaxWidth()) {
            Text("CLEAR OPENROUTER KEY")
        }
        state.testResult?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        }

        SectionTitle("VOICE")
        OutlinedTextField(
            value = languageTag,
            onValueChange = { languageTag = it },
            label = { Text("Language tag (e.g. en-IN, hi-IN, en-US)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Speech speed: ${"%.2f".format(speechRate)}")
        Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = 0.5f..2.0f)
        Text("Pitch: ${"%.2f".format(pitch)}")
        Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.5f..2.0f)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Auto speak replies", modifier = Modifier.weight(1f))
            Switch(checked = autoSpeak, onCheckedChange = { autoSpeak = it })
        }

        SectionTitle("PRIVACY")
        Text(
            "Chat history is kept in memory for this session only. Persistent memory comes in a later phase.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onClearChat, modifier = Modifier.padding(top = 4.dp)) {
            Text("CLEAR CHAT")
        }

        SectionTitle("ABOUT")
        Text("SARA AI · v0.2.0 (Gemini + OpenRouter fallback)", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProviderChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(20.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(8.dp))
}

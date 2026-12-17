package com.sara.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.sara.ai.ui.ChatScreen
import com.sara.ai.ui.HomeScreen
import com.sara.ai.ui.SaraViewModel
import com.sara.ai.ui.SettingsScreen
import com.sara.ai.ui.theme.SaraTheme

class MainActivity : ComponentActivity() {

    private val vm: SaraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SaraTheme {
                SaraApp(vm)
            }
        }
    }
}

private enum class Screen { HOME, CHAT, SETTINGS }

@Composable
private fun SaraApp(vm: SaraViewModel) {
    val state by vm.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val context = LocalContext.current

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startVoice() else vm.reportMicDenied()
    }

    val onMicClick: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.startVoice() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            Screen.HOME -> HomeScreen(
                state = state,
                onMicClick = onMicClick,
                onQuickAction = { feature ->
                    when (feature) {
                        "Alarm" -> launchSystemIntent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS), "Alarm app is not available.")
                        "Calendar" -> launchSystemIntent(context, Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI), "Calendar app is not available.")
                        "Bluetooth" -> launchSystemIntent(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth settings are not available.")
                        else -> { vm.comingSoon(feature); screen = Screen.CHAT }
                    }
                },
                onOpenChat = { screen = Screen.CHAT },
                onOpenSettings = { screen = Screen.SETTINGS }
            )
            Screen.CHAT -> ChatScreen(
                state = state,
                onBack = { screen = Screen.HOME },
                onSend = { vm.sendText(it) },
                onMicClick = onMicClick
            )
            Screen.SETTINGS -> SettingsScreen(
                state = state,
                onBack = { screen = Screen.HOME },
                onSave = { geminiKey, openRouterKey, settings -> vm.saveSettings(geminiKey, openRouterKey, settings) },
                onTest = { geminiKey, openRouterKey, settings -> vm.testConnection(geminiKey, openRouterKey, settings) },
                onClearKey = { provider -> vm.clearKey(provider) },
                onClearChat = { vm.clearChat() }
            )
        }
    }
}

private fun launchSystemIntent(context: android.content.Context, intent: Intent, errorMessage: String) {
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
    }
}

package com.example.paysound.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.paysound.data.PreferenceManager
import com.example.paysound.model.VoiceLanguage
import com.example.paysound.model.VoiceType
import com.example.paysound.service.AudioPlaybackService
import com.example.paysound.service.CloudTTSService
import com.example.paysound.service.VoiceAlertService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaySoundScreen() {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getInstance(context) }
    val service = remember { VoiceAlertService.getInstance(context) }
    val playbackState by service.state.collectAsState()

    var isEnabled by remember { mutableStateOf(prefs.isPaySoundEnabled()) }
    var isMuted by remember { mutableStateOf(prefs.isMuted()) }
    var voiceType by remember { mutableStateOf(prefs.getVoiceType()) }
    var voiceLanguage by remember { mutableStateOf(prefs.getVoiceLanguage()) }
    var showVoiceTypeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var inputAmount by remember { mutableStateOf("") }
    var inputCurrency by remember { mutableStateOf("USD") }
    var serverUrl by remember { mutableStateOf(CloudTTSService.baseUrl) }
    var useCloudTTS by remember { mutableStateOf(CloudTTSService.isConfigured()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PaySound") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Text(
                text = "Voice alerts for incoming payments. Intercepts ABA notifications and plays audio from your TTS server.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Enable Toggle
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable PaySound", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            if (isMuted) "Muted" else if (isEnabled) "Active" else "Disabled",
                            fontSize = 13.sp,
                            color = if (isMuted) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = {
                            isEnabled = it
                            prefs.setPaySoundEnabled(it)
                        }
                    )
                }
            }

            if (isEnabled) {
                Spacer(modifier = Modifier.height(16.dp))

                // Server URL Card
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("TTS Server", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.weight(1f))
                            Switch(
                                checked = useCloudTTS,
                                onCheckedChange = {
                                    useCloudTTS = it
                                    CloudTTSService.setConfigured(it)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = {
                                serverUrl = it
                                CloudTTSService.baseUrl = it
                            },
                            label = { Text("API URL") },
                            placeholder = { Text("http://127.0.0.1:8090/api/v1/playsound") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            ),
                            enabled = useCloudTTS
                        )
                        if (!useCloudTTS) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Using on-device TTS fallback",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Voice Settings Card
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Voice Settings", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Voice:", modifier = Modifier.weight(1f))
                            TextButton(onClick = { showVoiceTypeDialog = true }) {
                                Text(voiceType.displayName, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Language:", modifier = Modifier.weight(1f))
                            TextButton(onClick = { showLanguageDialog = true }) {
                                Text(voiceLanguage.displayName, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Mute:", modifier = Modifier.weight(1f))
                            Switch(
                                checked = isMuted,
                                onCheckedChange = {
                                    isMuted = it
                                    prefs.setMuted(it)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Test Playback Card
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Test Playback", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = inputAmount,
                            onValueChange = { inputAmount = it },
                            label = { Text("Amount") },
                            placeholder = { Text("e.g. 10.50") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = inputCurrency == "USD",
                                onClick = { inputCurrency = "USD" },
                                label = { Text("USD") }
                            )
                            FilterChip(
                                selected = inputCurrency == "KHR",
                                onClick = { inputCurrency = "KHR" },
                                label = { Text("KHR") }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                val amount = inputAmount.toDoubleOrNull()
                                if (amount != null && amount > 0 && !isMuted) {
                                    AudioPlaybackService.play(
                                        context = context,
                                        amount = amount,
                                        currency = inputCurrency.lowercase(),
                                        language = voiceLanguage.key,
                                        voiceType = voiceType.key
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = inputAmount.toDoubleOrNull() != null && !isMuted
                        ) {
                            Text("Play Voice Alert")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!isMuted) {
                                        AudioPlaybackService.play(
                                            context = context,
                                            amount = 0.01,
                                            currency = "usd",
                                            language = voiceLanguage.key,
                                            voiceType = voiceType.key
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isMuted
                            ) {
                                Text("$0.01", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!isMuted) {
                                        AudioPlaybackService.play(
                                            context = context,
                                            amount = 10.50,
                                            currency = "usd",
                                            language = voiceLanguage.key,
                                            voiceType = voiceType.key
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isMuted
                            ) {
                                Text("$10.50", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!isMuted) {
                                        AudioPlaybackService.play(
                                            context = context,
                                            amount = 5000.0,
                                            currency = "khr",
                                            language = voiceLanguage.key,
                                            voiceType = voiceType.key
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isMuted
                            ) {
                                Text("5000 KHR", fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Status Card
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (playbackState.isPlaying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            playbackState.lastMessage,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (playbackState.queueSize > 0) {
                            Text(
                                "Queue: ${playbackState.queueSize} pending",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVoiceTypeDialog) {
        AlertDialog(
            onDismissRequest = { showVoiceTypeDialog = false },
            title = { Text("Voice Type") },
            text = {
                Column {
                    VoiceType.entries.forEach { type ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = type == voiceType,
                                onClick = {
                                    voiceType = type
                                    prefs.setVoiceType(type)
                                    showVoiceTypeDialog = false
                                }
                            )
                            Text(type.displayName, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoiceTypeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Voice Language") },
            text = {
                Column {
                    VoiceLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = lang == voiceLanguage,
                                onClick = {
                                    voiceLanguage = lang
                                    prefs.setVoiceLanguage(lang)
                                    showLanguageDialog = false
                                }
                            )
                            Text(lang.displayName, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Cancel") }
            }
        )
    }
}

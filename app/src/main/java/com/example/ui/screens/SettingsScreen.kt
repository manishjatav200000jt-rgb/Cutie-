package com.example.ui.screens

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.guard.CutieDeviceAdminReceiver
import com.example.guard.CutieFocusGuardService
import com.example.guard.IntruderGuardActivity
import com.example.location.CutieLocationShareService
import com.example.location.CutieWhatsAppListenerService
import com.example.ui.CutieViewModel
import com.example.ui.components.CutieGlassCard
import com.example.ui.components.GradientTitleText
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy

@Composable
fun SettingsScreen(viewModel: CutieViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apiTestStatus by viewModel.apiTestStatus.collectAsStateWithLifecycle()
    val isTestingKey by viewModel.isTestingKey.collectAsStateWithLifecycle()
    val guardEvents by viewModel.guardEvents.collectAsStateWithLifecycle()

    // API Key Vault local edit fields
    var geminiKey by remember(settings.customGeminiApiKey) { mutableStateOf(settings.customGeminiApiKey) }
    var elevenKey by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var elevenVoiceId by remember(settings.elevenLabsVoiceId) { mutableStateOf(settings.elevenLabsVoiceId) }
    var extraKey by remember(settings.customSearchApiKey) { mutableStateOf(settings.customSearchApiKey) }
    var showKeys by remember { mutableStateOf(false) }

    // Voice & Boss profile
    var bossName by remember(settings.bossName) { mutableStateOf(settings.bossName) }
    var pitch by remember(settings.voicePitch) { mutableFloatStateOf(settings.voicePitch) }
    var speed by remember(settings.voiceRate) { mutableFloatStateOf(settings.voiceRate) }

    // Guards
    var keywords by remember(settings.blockedKeywordsCsv) { mutableStateOf(settings.blockedKeywordsCsv) }
    var waTrigger by remember(settings.waTriggerWord) { mutableStateOf(settings.waTriggerWord) }
    var waContact by remember(settings.waTrustedContact) { mutableStateOf(settings.waTrustedContact) }
    var bossPass by remember(settings.bossPassphrase) { mutableStateOf(settings.bossPassphrase) }
    var timeoutSec by remember(settings.intruderTimeoutSec) { mutableFloatStateOf(settings.intruderTimeoutSec.toFloat()) }

    val focusServiceOn = remember(guardEvents.size) { CutieFocusGuardService.isServiceEnabled(context) }
    val waNotifOn = remember(guardEvents.size) { CutieWhatsAppListenerService.isNotificationAccessEnabled(context) }
    val adminOn = remember(guardEvents.size) { CutieDeviceAdminReceiver.isAdminActive(context) }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            res[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            CutieLocationShareService.start8Hours(context, settings.bossName)
            viewModel.showToast("8-hour live location started!")
        } else {
            viewModel.showToast("Location permission allow karein.")
        }
    }

    val instaUrl = stringResource(R.string.creator_instagram_url)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                GradientTitleText(text = "SETTINGS & VAULT", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "API keys, sweet voice, shields & WhatsApp 8h live location",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // 1. API KEY VAULT (Portable across ANY phone!)
        item {
            CutieGlassCard(borderColor = NeonCyan.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = NeonCyan)
                        Text("API Keys Vault (Multi-Phone)", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                    }
                    IconButton(onClick = { showKeys = !showKeys }) {
                        Icon(
                            if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle key visibility",
                            tint = TextSecondary
                        )
                    }
                }
                Text(
                    "Is phone pe built-in Gemini AI ready hai. Dusre phone pe app download karke neeche apni API keys daloge to wahan bhi turant kaam karega!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                SecretKeyField("Gemini API Key (Optional Override)", geminiKey, showKeys, "gemini_key_input") { geminiKey = it }
                Spacer(Modifier.height(8.dp))
                SecretKeyField("ElevenLabs API Key (Voice Clone)", elevenKey, showKeys, "eleven_key_input") { elevenKey = it }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = elevenVoiceId,
                    onValueChange = { elevenVoiceId = it },
                    label = { Text("ElevenLabs Voice ID") },
                    singleLine = true,
                    colors = keyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                SecretKeyField("Extra Search / Maps API Key (Optional)", extraKey, showKeys, "extra_key_input") { extraKey = it }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.saveApiKeys(geminiKey, elevenKey, elevenVoiceId, extraKey) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_api_keys_button")
                    ) {
                        Text("Save Keys", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { viewModel.testGeminiConnection(geminiKey) },
                        enabled = !isTestingKey,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_api_key_button")
                    ) {
                        if (isTestingKey) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonCyan)
                        else Text("Test AI")
                    }
                }
                if (apiTestStatus != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = apiTestStatus.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (apiTestStatus!!.startsWith("Connected")) SafeMint else AlertRed
                    )
                }
            }
        }

        // 2. SWEET & MADHUR VOICE
        item {
            CutieGlassCard(borderColor = NeonPink.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = NeonPink)
                    Text("Sweet & Madhur Voice", style = MaterialTheme.typography.titleMedium, color = NeonPink)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bossName,
                    onValueChange = { bossName = it },
                    label = { Text("Cutie aapko kya bulaye?") },
                    singleLine = true,
                    colors = keyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageChip("Hindi / Hinglish", settings.languageTag == "hi-IN") {
                        viewModel.saveVoicePrefs(pitch, speed, "hi-IN", settings.autoSpeakReplies, settings.useElevenLabsVoice)
                    }
                    LanguageChip("English (IN)", settings.languageTag == "en-IN") {
                        viewModel.saveVoicePrefs(pitch, speed, "en-IN", settings.autoSpeakReplies, settings.useElevenLabsVoice)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Sweet Pitch: ${"%.2f".format(pitch)}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = pitch,
                    onValueChange = { pitch = it },
                    valueRange = 0.90f..1.45f,
                    colors = SliderDefaults.colors(thumbColor = NeonPink, activeTrackColor = NeonPink)
                )
                Text("Madhur Speed: ${"%.2f".format(speed)}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    valueRange = 0.72f..1.18f,
                    colors = SliderDefaults.colors(thumbColor = NeonPink, activeTrackColor = NeonPink)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-Speak Replies", color = TextPrimary)
                    Switch(
                        checked = settings.autoSpeakReplies,
                        onCheckedChange = { viewModel.saveVoicePrefs(pitch, speed, settings.languageTag, it, settings.useElevenLabsVoice) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonPink)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Use Cloned Voice (ElevenLabs)", color = TextPrimary)
                    Switch(
                        checked = settings.useElevenLabsVoice,
                        onCheckedChange = { viewModel.saveVoicePrefs(pitch, speed, settings.languageTag, settings.autoSpeakReplies, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonCyan)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Home Hologram Video Mode", color = TextPrimary)
                    Switch(
                        checked = settings.useHologramVideo,
                        onCheckedChange = { viewModel.setUseHologramVideo(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonCyan)
                    )
                }
                Button(
                    onClick = {
                        viewModel.saveBossProfile(bossName, settings.wakeWordEnabled)
                        viewModel.saveVoicePrefs(pitch, speed, settings.languageTag, settings.autoSpeakReplies, settings.useElevenLabsVoice)
                        viewModel.speakMessage("Hey $bossName! Kya meri awaaz aapko sweet aur madhur lag rahi hai?", "HAPPY")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = VoidNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("test_sweet_voice_button")
                ) {
                    Text("Save & Test Sweet Voice", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. FOCUS GUARD (URJA SHIELD)
        item {
            CutieGlassCard(borderColor = SafeMint.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = SafeMint)
                        Column {
                            Text("Focus Guard (Urja Shield)", style = MaterialTheme.typography.titleMedium, color = SafeMint)
                            Text("Blocked attempts: ${settings.urjaBlocksCount}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.focusGuardEnabled,
                        onCheckedChange = { viewModel.saveFocusGuard(it, keywords) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = SafeMint)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (focusServiceOn) "Accessibility Shield: ACTIVE" else "Accessibility Shield: OFF (Enable in Android Settings)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (focusServiceOn) SafeMint else GoldAccent
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text("Blocked Search Keywords (comma separated)") },
                    colors = keyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveFocusGuard(settings.focusGuardEnabled, keywords)
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("Enable Guard") }
                    Button(
                        onClick = { viewModel.triggerUrjaWarningTest() },
                        colors = ButtonDefaults.buttonColors(containerColor = SafeMint, contentColor = VoidNavy),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_urja_warning_button")
                    ) { Text("Test Warning", fontWeight = FontWeight.Bold) }
                }
            }
        }

        // 4. WHATSAPP 8-HOUR LIVE LOCATION
        item {
            val activeRemainingMin = ((settings.waShareActiveUntilMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
            CutieGlassCard(borderColor = CyberViolet.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = NeonCyan)
                        Column {
                            Text("WhatsApp Lost Phone & Live Location", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                            Text("\"lost my phone\" ya \"location\" → instant 8h GPS link (screen off OK)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.waLocationEnabled,
                        onCheckedChange = { viewModel.saveWhatsAppSettings(it, waTrigger, waContact) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonCyan)
                    )
                }
                Text(
                    text = if (waNotifOn) "Notification Auto-Reply: ACTIVE" else "Notification Access: OFF (Enable for WhatsApp reply)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (waNotifOn) SafeMint else GoldAccent
                )
                if (activeRemainingMin > 0L) {
                    Text(
                        text = "LIVE NOW: ${activeRemainingMin / 60}h ${activeRemainingMin % 60}m left • %.4f, %.4f".format(settings.lastSharedLat, settings.lastSharedLng),
                        style = MaterialTheme.typography.labelMedium,
                        color = SafeMint
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = waTrigger,
                        onValueChange = { waTrigger = it },
                        label = { Text("Trigger word") },
                        singleLine = true,
                        colors = keyFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = waContact,
                        onValueChange = { waContact = it },
                        label = { Text("Contact (blank=All)") },
                        singleLine = true,
                        colors = keyFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveWhatsAppSettings(settings.waLocationEnabled, waTrigger, waContact)
                            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("Notif Access") }
                    Button(
                        onClick = {
                            if (activeRemainingMin > 0L) {
                                CutieLocationShareService.stop(context)
                                viewModel.showToast("Live location sharing stopped.")
                            } else {
                                val perms = buildList {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                locationPermLauncher.launch(perms)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeRemainingMin > 0L) AlertRed else CyberViolet,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("start_wa_location_button")
                    ) {
                        Text(if (activeRemainingMin > 0L) "Stop 8h Live" else "Start 8h Live")
                    }
                }
            }
        }

        // 5. 6-SECOND BOSS INTRUDER GUARD
        item {
            CutieGlassCard(borderColor = EmberOrange.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = EmberOrange)
                        Text("6s Boss Intruder Lock", style = MaterialTheme.typography.titleMedium, color = EmberOrange)
                    }
                    Switch(
                        checked = settings.intruderGuardEnabled,
                        onCheckedChange = { viewModel.saveIntruderGuard(it, bossPass, timeoutSec.toInt()) },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = EmberOrange)
                    )
                }
                Text(
                    text = if (adminOn) "Device Admin Screen Lock: ACTIVE" else "Device Admin: OFF (Required to turn off screen)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (adminOn) SafeMint else GoldAccent
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bossPass,
                    onValueChange = { bossPass = it },
                    label = { Text("Boss Voice Passphrase") },
                    singleLine = true,
                    colors = keyFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Auto-lock timer: ${timeoutSec.toInt()} seconds", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = timeoutSec,
                    onValueChange = { timeoutSec = it },
                    valueRange = 4f..12f,
                    steps = 7,
                    colors = SliderDefaults.colors(thumbColor = EmberOrange, activeTrackColor = EmberOrange)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveIntruderGuard(settings.intruderGuardEnabled, bossPass, timeoutSec.toInt())
                            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, CutieDeviceAdminReceiver.componentName(context))
                                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, context.getString(R.string.device_admin_description))
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) { Text("Enable Lock") }
                    Button(
                        onClick = {
                            viewModel.saveIntruderGuard(settings.intruderGuardEnabled, bossPass, timeoutSec.toInt())
                            context.startActivity(Intent(context, IntruderGuardActivity::class.java))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmberOrange, contentColor = TextPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_intruder_lock_button")
                    ) { Text("Test 6s Lock", fontWeight = FontWeight.Bold) }
                }
            }
        }

        // 6. Recent Guard Events
        if (guardEvents.isNotEmpty()) {
            item {
                Text("Recent Shield Activity", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
            }
            items(guardEvents.take(5), key = { it.id }) { ev ->
                CutieGlassCard(cornerRadius = 14.dp, borderColor = Color.White.copy(alpha = 0.14f)) {
                    Text(ev.title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    Text(ev.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        }

        // 7. STYLISH CREATOR FOOTER AT VERY BOTTOM (Item 10: Aawara created this app + Instagram link)
        item {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                CyberViolet.copy(alpha = 0.28f),
                                CardNavy,
                                NeonPink.copy(alpha = 0.24f)
                            )
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(NeonCyan, NeonPink, GoldAccent)),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp)
                    .testTag("creator_footer_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "DEVELOPER SIGNATURE",
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                            color = GoldAccent
                        )
                    }
                    GradientTitleText(
                        text = stringResource(R.string.creator_credit),
                        style = MaterialTheme.typography.headlineMedium,
                        colors = listOf(NeonCyan, NeonPink, GoldAccent)
                    )
                    Text(
                        text = "Crafted with passion for Boss • Cutie Personal AI",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.linearGradient(listOf(NeonPink, CyberViolet, EmberOrange))
                            )
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(instaUrl))
                                runCatching { context.startActivity(intent) }
                            }
                            .padding(horizontal = 22.dp, vertical = 12.dp)
                            .testTag("creator_instagram_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Instagram  •  ${stringResource(R.string.creator_instagram_handle)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                Icons.Default.OpenInNew,
                                contentDescription = "Open Instagram profile",
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SecretKeyField(
    label: String,
    value: String,
    visible: Boolean,
    tag: String,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        colors = keyFieldColors(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}

@Composable
private fun LanguageChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) NeonPink.copy(alpha = 0.25f) else CardNavy)
            .border(1.dp, if (selected) NeonPink else Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}

@Composable
private fun keyFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = NeonCyan
)

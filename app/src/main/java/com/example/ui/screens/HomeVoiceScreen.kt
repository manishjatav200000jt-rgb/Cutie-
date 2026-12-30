package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessageEntity
import com.example.data.CutieMood
import com.example.ui.CutieViewModel
import com.example.ui.components.CutieAvatar
import com.example.ui.components.CutieGlassCard
import com.example.ui.components.CutieHologramVideo
import com.example.ui.components.GradientTitleText
import com.example.ui.components.moodColor
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CardNavyElevated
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeVoiceScreen(
    viewModel: CutieViewModel,
    isListeningExternal: Boolean,
    onListeningChange: (Boolean) -> Unit,
    onNavigateTab: (tab: Int, studioSubTab: Int) -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val mood by viewModel.currentMood.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()

    var showChatSheet by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var liveTranscript by remember { mutableStateOf("") }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        onDispose { runCatching { speechRecognizer?.destroy() } }
    }

    fun startVoiceListening() {
        val sr = speechRecognizer ?: run {
            viewModel.showToast("Voice recognizer is device par available nahi hai.")
            return
        }
        viewModel.stopSpeaking()
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChange(true)
                liveTranscript = "Cutie is listening..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { onListeningChange(false) }
            override fun onError(error: Int) {
                onListeningChange(false)
                liveTranscript = ""
            }
            override fun onResults(results: Bundle?) {
                onListeningChange(false)
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty().trim()
                liveTranscript = ""
                if (spoken.isNotBlank()) {
                    val cleaned = spoken
                        .replace(Regex("""^(hey|hi|hello|sun|oye)\s+cutie[, ]*""", RegexOption.IGNORE_CASE), "")
                        .trim()
                        .ifBlank { spoken }
                    viewModel.processCommandOrChat(cleaned, context, onNavigateTab)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                liveTranscript = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, settings.languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { sr.startListening(intent) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceListening()
        else viewModel.showToast("Voice commands ke liye Mic permission allow karein.")
    }

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            // Optional, requested gently later when placing calls
        }
    }

    fun triggerMic() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startVoiceListening()
        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val greeting = remember(settings.bossName) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val prefix = when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..20 -> "Good evening"
            else -> "Sweet night"
        }
        "$prefix, ${settings.bossName}"
    }

    val dayNumber = remember { SimpleDateFormat("dd", Locale.getDefault()).format(Date()) }
    val monthDay = remember { SimpleDateFormat("MMM EEE", Locale.getDefault()).format(Date()) }

    val pulse = rememberInfiniteTransition(label = "dot")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ---- TOP BAR (exact structure of uploaded photo) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { onNavigateTab(4, 0) },
                modifier = Modifier.testTag("home_menu_button")
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Open Settings", tint = TextPrimary, modifier = Modifier.size(28.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 2.dp)) {
                GradientTitleText(
                    text = "CUTIE",
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 3.sp),
                    colors = listOf(NeonCyan, CyberViolet, NeonPink)
                )
                Text(
                    text = "PERSONAL AI",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.sp),
                    color = TextSecondary
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                CutieAvatar(
                    mood = mood,
                    size = 46.dp,
                    isActive = isSpeaking || isListeningExternal,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            viewModel.setUseHologramVideo(!settings.useHologramVideo)
                            viewModel.showToast(
                                if (!settings.useHologramVideo) "Hologram video mode ON" else "Anime portrait mode ON"
                            )
                        }
                        .testTag("home_avatar_toggle")
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CardNavy.copy(alpha = 0.85f))
                        .border(1.dp, EmberOrange.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .clickable { viewModel.triggerUrjaWarningTest() }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = EmberOrange, modifier = Modifier.size(13.dp))
                    Text(
                        text = "${settings.urjaBlocksCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ---- GREETING & LISTENING STATUS ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Text(
                text = "$greeting ✨",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            (if (isListeningExternal) SafeMint else if (isSpeaking) NeonPink else NeonCyan)
                                .copy(alpha = dotAlpha)
                        )
                )
                Text(
                    text = when {
                        isListeningExternal -> liveTranscript.ifBlank { "Cutie is listening..." }
                        isSpeaking -> "Cutie bol rahi hai..."
                        isGenerating -> "Cutie soch rahi hai..."
                        else -> "Hey Cutie ready • Voice active"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ---- HERO HOLOGRAM VIDEO STAGE (exact uploaded video!) ----
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable { triggerMic() }
                .testTag("home_hologram_stage"),
            contentAlignment = Alignment.Center
        ) {
            if (settings.useHologramVideo) {
                CutieHologramVideo(
                    videoResId = R.raw.cutie_hologram,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val res = if (mood == CutieMood.SAD || mood == CutieMood.CRYING) R.drawable.img_cutie_sad else R.drawable.img_cutie_avatar
                val preview = if (LocalInspectionMode.current) painterResource(res) else null
                AsyncImage(
                    model = res,
                    contentDescription = "Cutie Portrait",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Soft vignette fade so hologram melts smoothly into deep cosmic navy
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to VoidNavy.copy(alpha = 0.55f),
                            0.18f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to VoidNavy.copy(alpha = 0.90f)
                        )
                    )
            )

            // Floating Mood Badge (bottom right like photo!)
            val mColor = moodColor(mood)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CardNavy.copy(alpha = 0.86f))
                    .border(1.dp, mColor.copy(alpha = 0.7f), RoundedCornerShape(50))
                    .clickable { showChatSheet = true }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = mColor, modifier = Modifier.size(16.dp))
                Text(
                    text = mood.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
            }
        }

        // ---- SUBTLE "CUTIE hai?" TAGLINE ----
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .clickable { showChatSheet = true }
        ) {
            Text("CUTIE", style = MaterialTheme.typography.labelLarge, color = NeonCyan, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(5.dp))
            Text("hai?", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }

        // ---- 4-CHIP QUICK ACTION ROW (matches photo!) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickPillChip("Music", Icons.Default.MusicNote, NeonCyan, Modifier.weight(1f)) {
                viewModel.openMusicSearch(context)
            }
            QuickPillChip("Study", Icons.Default.MenuBook, NeonPink, Modifier.weight(1f)) {
                viewModel.setMode("Study")
                triggerMic()
            }
            QuickPillChip("Vent", Icons.Default.ChatBubbleOutline, GoldAccent, Modifier.weight(1f)) {
                viewModel.setMode("Vent")
                showChatSheet = true
            }
            QuickPillChip("Photo", Icons.Default.PhotoLibrary, NeonCyan, Modifier.weight(1f)) {
                onNavigateTab(1, 0)
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---- 3 DASHBOARD INFO CARDS (WEATHER | TODAY | MOOD) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniDashCard(
                title = "WEATHER",
                modifier = Modifier
                    .weight(1f)
                    .clickable { viewModel.fetchQuickWeather() }
                    .testTag("weather_dash_card")
            ) {
                Icon(Icons.Default.CloudQueue, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = settings.weatherStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MiniDashCard(
                title = "TODAY",
                modifier = Modifier
                    .weight(1f)
                    .clickable { onNavigateTab(3, 0) }
            ) {
                Text(
                    text = dayNumber,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(12.dp))
                    Text(monthDay, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                }
            }

            MiniDashCard(
                title = "MOOD",
                modifier = Modifier
                    .weight(1f)
                    .clickable { showChatSheet = true }
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = NeonPink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(12.dp))
                    Text(mood.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---- VOICE-ONLY MODE ACTIVE BAR (matches photo!) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CardNavy.copy(alpha = 0.9f))
                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    val lastReply = messages.lastOrNull { !it.isFromUser }
                    if (lastReply != null) viewModel.speakMessage(lastReply.text, lastReply.mood)
                },
                modifier = Modifier.testTag("home_replay_voice_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay voice", tint = TextPrimary)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showChatSheet = true }
            ) {
                Text(
                    text = if (isListeningExternal) "Listening Boss..." else "Voice-only mode active",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = if (settings.languageTag.startsWith("hi")) "Natural Hindi • English" else "Indian English • Hinglish",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CardNavyElevated)
                    .border(1.5.dp, if (isListeningExternal) NeonPink else NeonCyan, CircleShape)
                    .clickable {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                            // still trigger mic immediately
                        }
                        triggerMic()
                    }
                    .testTag("home_voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Speak voice command",
                    tint = if (isListeningExternal) NeonPink else NeonCyan,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = { showChatSheet = true },
                modifier = Modifier.testTag("open_chat_sheet_button")
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Open chat", tint = TextSecondary)
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    // ---- EXPANDABLE FULL CHAT & VOICE TRANSCRIPT SHEET ----
    if (showChatSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val chatListState = rememberLazyListState()
        LaunchedEffect(messages.size, streamingReply) {
            if (messages.isNotEmpty()) chatListState.animateScrollToItem(messages.lastIndex)
        }
        ModalBottomSheet(
            onDismissRequest = { showChatSheet = false },
            sheetState = sheetState,
            containerColor = VoidNavy
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(520.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    "Talk or Command Cutie",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonCyan
                )
                Text(
                    "Try: \"Call 9876543210\", \"Open YouTube\", \"Play music\", \"Lost my phone\", ya dil ki baat...",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    state = chatListState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        SheetChatBubble(msg) { viewModel.speakMessage(msg.text, msg.mood) }
                    }
                    if (isGenerating || streamingReply.isNotBlank()) {
                        item(key = "stream") {
                            CutieGlassCard(cornerRadius = 14.dp) {
                                if (streamingReply.isBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeonCyan)
                                        Text("Cutie soch rahi hai...", color = TextSecondary)
                                    }
                                } else {
                                    Text(streamingReply, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Boliye ya likhein...", color = TextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (inputText.isNotBlank()) {
                                viewModel.processCommandOrChat(inputText, context, onNavigateTab)
                                inputText = ""
                            }
                        }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_chat_input")
                    )
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(NeonCyan, CyberViolet)))
                            .clickable {
                                if (inputText.isNotBlank()) {
                                    viewModel.processCommandOrChat(inputText, context, onNavigateTab)
                                    inputText = ""
                                }
                            }
                            .testTag("sheet_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = VoidNavy)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun QuickPillChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(CardNavy.copy(alpha = 0.88f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(50))
            .clickable { onClick() }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniDashCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .height(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CardNavy.copy(alpha = 0.85f))
            .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp), color = TextMuted, maxLines = 1)
        Column { content() }
    }
}

@Composable
private fun SheetChatBubble(msg: ChatMessageEntity, onSpeak: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isFromUser) Arrangement.End else Arrangement.Start
    ) {
        if (msg.isFromUser) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(CyberViolet.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth(0.8f)
            ) {
                Text(msg.text, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(CardNavy)
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                    .fillMaxWidth(0.88f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(msg.text, color = TextPrimary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onSpeak) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak", tint = NeonCyan, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.studio.PhotoPreset
import com.example.ui.CutieViewModel
import com.example.ui.PhotoAiState
import com.example.ui.VideoPlanState
import com.example.ui.components.CutieGlassCard
import com.example.ui.components.GradientTitleText
import com.example.ui.components.VoiceWaveformBars
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CardNavy
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy

@Composable
fun StudioScreen(
    viewModel: CutieViewModel,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf("Photo Edit", "Video Edit", "Voice Clone")

    Column(modifier = Modifier.fillMaxSize()) {
        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_studio_banner) else null
            AsyncImage(
                model = R.drawable.img_studio_banner,
                contentDescription = "Cutie Creative Studio Banner",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, VoidNavy.copy(alpha = 0.92f))))
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                GradientTitleText(
                    text = "CUTIE STUDIO",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Photo AI • MP4 Trim & Reels • Voice Cloning",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = VoidNavy.copy(alpha = 0.95f),
            contentColor = NeonCyan,
            indicator = { positions ->
                SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                    color = NeonCyan
                )
            }
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { onSelectTab(idx) },
                    text = { Text(title, maxLines = 1) },
                    selectedContentColor = NeonCyan,
                    unselectedContentColor = TextSecondary,
                    modifier = Modifier.testTag("studio_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> PhotoEditorTab(viewModel)
            1 -> VideoEditorTab(viewModel)
            else -> VoiceCloneTab(viewModel)
        }
    }
}

@Composable
private fun PhotoEditorTab(viewModel: CutieViewModel) {
    val editedBitmap by viewModel.editedBitmap.collectAsStateWithLifecycle()
    val photoAiState by viewModel.photoAiState.collectAsStateWithLifecycle()

    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var warmth by remember { mutableFloatStateOf(0f) }
    var aiPrompt by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { viewModel.loadPhotoFromUri(it) } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("photo_pick_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Pick Photo")
                }
                OutlinedButton(
                    onClick = { viewModel.saveEditedPhoto() },
                    enabled = editedBitmap != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("photo_save_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Save Gallery")
                }
            }
        }

        item {
            CutieGlassCard(modifier = Modifier.fillMaxWidth()) {
                val bmp = editedBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited Photo Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardNavy),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(6.dp))
                            Text("Gallery se photo select karein", color = TextSecondary)
                        }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PhotoPreset.entries, key = { it.name }) { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CardNavy)
                            .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable {
                                brightness = preset.brightness
                                contrast = preset.contrast
                                saturation = preset.saturation
                                warmth = preset.warmth
                                viewModel.applyPreset(preset)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(preset.label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }
        }

        item {
            CutieGlassCard {
                Text("Live Adjustments", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                AdjustSlider("Brightness", brightness, -60f..60f) {
                    brightness = it
                    viewModel.applyPhotoAdjustments(brightness, contrast, saturation, warmth)
                }
                AdjustSlider("Contrast", contrast, 0.5f..1.8f) {
                    contrast = it
                    viewModel.applyPhotoAdjustments(brightness, contrast, saturation, warmth)
                }
                AdjustSlider("Saturation", saturation, 0f..2f) {
                    saturation = it
                    viewModel.applyPhotoAdjustments(brightness, contrast, saturation, warmth)
                }
                AdjustSlider("Warmth", warmth, -35f..35f) {
                    warmth = it
                    viewModel.applyPhotoAdjustments(brightness, contrast, saturation, warmth)
                }
            }
        }

        item {
            CutieGlassCard(borderColor = NeonPink.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonPink, modifier = Modifier.size(18.dp))
                    Text("Cutie AI Photo Edit (Nano Banana)", style = MaterialTheme.typography.titleMedium, color = NeonPink)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = aiPrompt,
                    onValueChange = { aiPrompt = it },
                    placeholder = { Text("e.g. Cyberpunk neon sunset glow background", color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPink,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("photo_ai_prompt_input")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.runAiPhotoEdit(aiPrompt) },
                    enabled = photoAiState !is PhotoAiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = VoidNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("photo_ai_edit_button")
                ) {
                    if (photoAiState is PhotoAiState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VoidNavy)
                        Spacer(Modifier.size(8.dp))
                        Text("AI Editing (30-60s)...")
                    } else {
                        Text("Edit With Cutie AI", fontWeight = FontWeight.Bold)
                    }
                }
                when (val s = photoAiState) {
                    is PhotoAiState.Success -> {
                        Spacer(Modifier.height(6.dp))
                        Text(s.note, color = SafeMint, style = MaterialTheme.typography.bodyMedium)
                    }
                    is PhotoAiState.Error -> {
                        Spacer(Modifier.height(6.dp))
                        Text(s.message, color = AlertRed, style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun AdjustSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Text("%.2f".format(value), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
        )
    }
}

@Composable
private fun VideoEditorTab(viewModel: CutieViewModel) {
    val videoUri by viewModel.videoUri.collectAsStateWithLifecycle()
    val durationMs by viewModel.videoDurationMs.collectAsStateWithLifecycle()
    val isTrimming by viewModel.isTrimming.collectAsStateWithLifecycle()
    val planState by viewModel.videoPlanState.collectAsStateWithLifecycle()

    var trimRange by remember(durationMs) { mutableStateOf(0f..(durationMs / 1000f).coerceAtLeast(1f)) }
    var reelPrompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("Viral Reel") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { viewModel.loadVideoFromUri(it) } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                colors = ButtonDefaults.buttonColors(containerColor = EmberOrange, contentColor = TextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("video_pick_button")
            ) {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Select Video From Gallery")
            }
        }

        if (videoUri != null) {
            item {
                CutieGlassCard(borderColor = EmberOrange.copy(alpha = 0.5f)) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                            }
                        },
                        update = { vv ->
                            vv.setVideoURI(videoUri)
                            vv.start()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.height(10.dp))
                    val maxSec = (durationMs / 1000f).coerceAtLeast(1f)
                    Text(
                        text = "Trim: ${"%.1f".format(trimRange.start)}s → ${"%.1f".format(trimRange.endInclusive)}s (Total ${"%.1f".format(maxSec)}s)",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                    RangeSlider(
                        value = trimRange,
                        onValueChange = { trimRange = it },
                        valueRange = 0f..maxSec
                    )
                    Button(
                        onClick = {
                            viewModel.trimAndSaveVideo(
                                (trimRange.start * 1000L).toLong(),
                                (trimRange.endInclusive * 1000L).toLong()
                            )
                        },
                        enabled = !isTrimming,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("video_trim_save_button")
                    ) {
                        if (isTrimming) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VoidNavy)
                            Spacer(Modifier.size(8.dp))
                            Text("Saving Trimmed MP4...")
                        } else {
                            Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Cut & Save MP4 to Gallery", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            CutieGlassCard(borderColor = CyberViolet.copy(alpha = 0.5f)) {
                Text("Cutie AI Video Director", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Cut plan, transitions, BGM, Hinglish voiceover script aur viral hashtags banao.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Viral Reel", "Emotional Story", "Tech Review", "Motivation", "Vlog")) { st ->
                        val sel = selectedStyle == st
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) CyberViolet.copy(alpha = 0.35f) else CardNavy)
                                .border(1.dp, if (sel) NeonCyan else Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                                .clickable { selectedStyle = st }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(st, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reelPrompt,
                    onValueChange = { reelPrompt = it },
                    placeholder = { Text("Video topic (e.g. Late night bike ride reel)", color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_director_input")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.generateVideoPlan(reelPrompt, selectedStyle, 30) },
                    enabled = planState !is VideoPlanState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberViolet, contentColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("video_director_button")
                ) {
                    if (planState is VideoPlanState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TextPrimary)
                        Spacer(Modifier.size(8.dp))
                        Text("Planning Cuts...")
                    } else {
                        Text("Generate Edit Plan & Script")
                    }
                }
                when (val ps = planState) {
                    is VideoPlanState.Success -> {
                        Spacer(Modifier.height(10.dp))
                        Text(ps.plan, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    is VideoPlanState.Error -> {
                        Spacer(Modifier.height(8.dp))
                        Text(ps.message, style = MaterialTheme.typography.bodyMedium, color = AlertRed)
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun VoiceCloneTab(viewModel: CutieViewModel) {
    val context = LocalContext.current
    val isRecording by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val recordSec by viewModel.recordSeconds.collectAsStateWithLifecycle()
    val lastSample by viewModel.lastVoiceSample.collectAsStateWithLifecycle()
    val isCloning by viewModel.isCloning.collectAsStateWithLifecycle()
    val profiles by viewModel.voiceProfiles.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var voiceName by remember { mutableStateOf("Sweet Cutie Voice") }
    var pitch by remember { mutableFloatStateOf(settings.voicePitch) }
    var speed by remember { mutableFloatStateOf(settings.voiceRate) }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceSampleRecording()
        else viewModel.showToast("Recording ke liye Mic permission zaroori hai.")
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            CutieGlassCard(borderColor = NeonCyan.copy(alpha = 0.5f)) {
                Text("Record Voice Sample", style = MaterialTheme.typography.titleMedium, color = NeonCyan)
                Text(
                    "5-15 second saaf awaaz record karein. ElevenLabs API key dalne par real instant voice clone banega!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VoiceWaveformBars(active = isRecording, accent = NeonPink, barCount = 10, maxHeight = 36.dp)
                    Text(
                        text = "${recordSec}s",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isRecording) NeonPink else TextSecondary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            if (isRecording) {
                                viewModel.stopVoiceSampleRecording()
                            } else {
                                val ok = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (ok) viewModel.startVoiceSampleRecording()
                                else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) AlertRed else NeonCyan,
                            contentColor = if (isRecording) TextPrimary else VoidNavy
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_record_button")
                    ) {
                        Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(if (isRecording) "Stop" else "Record")
                    }
                    OutlinedButton(
                        onClick = { viewModel.playLastVoiceSample() },
                        enabled = lastSample != null && !isRecording,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_play_sample_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Play Sample")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = voiceName,
                    onValueChange = { voiceName = it },
                    label = { Text("Voice Profile Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                AdjustSlider("Sweetness Pitch", pitch, 0.9f..1.45f) { pitch = it }
                AdjustSlider("Madhur Speed", speed, 0.75f..1.18f) { speed = it }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.saveLocalVoiceProfile(voiceName, pitch, speed) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_save_local_button")
                    ) {
                        Text("Save Local")
                    }
                    Button(
                        onClick = { viewModel.cloneWithElevenLabs(voiceName) },
                        enabled = !isCloning && lastSample != null,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = VoidNavy),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_clone_elevenlabs_button")
                    ) {
                        if (isCloning) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VoidNavy)
                        else Text("Clone API", fontWeight = FontWeight.Bold)
                    }
                }
                if (settings.elevenLabsApiKey.isBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tip: Cloud voice cloning ke liye Settings → API Keys mein ElevenLabs key daalein.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        items(profiles, key = { it.id }) { profile ->
            CutieGlassCard(
                borderColor = if (profile.isActive) SafeMint else Color.White.copy(alpha = 0.14f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = if (profile.isActive) SafeMint else NeonCyan)
                        Column {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                if (profile.elevenLabsVoiceId.isNotBlank()) "ElevenLabs Clone • ID ${profile.elevenLabsVoiceId.take(8)}"
                                else "Local Sweet • Pitch ${"%.2f".format(profile.pitch)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Row {
                        OutlinedButton(onClick = { viewModel.activateVoiceProfile(profile) }) {
                            Text(if (profile.isActive) "Active" else "Use")
                        }
                        IconButton(onClick = { viewModel.deleteVoiceProfile(profile.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete voice profile", tint = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

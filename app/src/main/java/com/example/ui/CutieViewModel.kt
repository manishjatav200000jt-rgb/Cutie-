package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CutieAiRepository
import com.example.data.CallLogEntity
import com.example.data.ChatMessageEntity
import com.example.data.CutieDatabase
import com.example.data.CutieMood
import com.example.data.CutiePreferences
import com.example.data.CutieSettings
import com.example.data.GuardEventEntity
import com.example.data.MindEntryEntity
import com.example.data.VoiceProfileEntity
import com.example.location.CutieLocationShareService
import com.example.studio.PhotoEditorUtils
import com.example.studio.PhotoPreset
import com.example.studio.VideoTrimmerUtils
import com.example.voice.AudioRecorderHelper
import com.example.voice.SweetVoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

private const val TAG = "CutieViewModel"

sealed interface PhotoAiState {
    data object Idle : PhotoAiState
    data object Loading : PhotoAiState
    data class Success(val bitmap: Bitmap, val note: String) : PhotoAiState
    data class Error(val message: String) : PhotoAiState
}

sealed interface VideoPlanState {
    data object Idle : VideoPlanState
    data object Loading : VideoPlanState
    data class Success(val plan: String) : VideoPlanState
    data class Error(val message: String) : VideoPlanState
}

sealed interface VoiceActionResult {
    data object Handled : VoiceActionResult
    data class NavigateTab(val tabIndex: Int, val studioSubTab: Int = 0) : VoiceActionResult
    data object PassToAi : VoiceActionResult
}

class CutieViewModel(application: Application) : AndroidViewModel(application) {

    private val db = CutieDatabase.getInstance(application)
    private val dao = db.cutieDao()
    val prefs = CutiePreferences(application)
    val aiRepo = CutieAiRepository()
    val voiceEngine = SweetVoiceEngine(application)
    val recorder = AudioRecorderHelper(application)
    private val httpClient = OkHttpClient()

    val settings: StateFlow<CutieSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        CutieSettings()
    )

    val messages: StateFlow<List<ChatMessageEntity>> = dao.observeMessages().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val mindEntries: StateFlow<List<MindEntryEntity>> = dao.observeMindEntries().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val callLogs: StateFlow<List<CallLogEntity>> = dao.observeCallLogs().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val guardEvents: StateFlow<List<GuardEventEntity>> = dao.observeGuardEvents().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val voiceProfiles: StateFlow<List<VoiceProfileEntity>> = dao.observeVoiceProfiles().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking

    private val _activeMode = MutableStateFlow("Chat")
    val activeMode: StateFlow<String> = _activeMode.asStateFlow()

    private val _currentMood = MutableStateFlow(CutieMood.CARING)
    val currentMood: StateFlow<CutieMood> = _currentMood.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Photo Studio state
    private val _photoBitmap = MutableStateFlow<Bitmap?>(null)
    val photoBitmap: StateFlow<Bitmap?> = _photoBitmap.asStateFlow()
    private val _editedBitmap = MutableStateFlow<Bitmap?>(null)
    val editedBitmap: StateFlow<Bitmap?> = _editedBitmap.asStateFlow()
    private val _photoAiState = MutableStateFlow<PhotoAiState>(PhotoAiState.Idle)
    val photoAiState: StateFlow<PhotoAiState> = _photoAiState.asStateFlow()

    // Video Studio state
    private val _videoUri = MutableStateFlow<Uri?>(null)
    val videoUri: StateFlow<Uri?> = _videoUri.asStateFlow()
    private val _videoDurationMs = MutableStateFlow(0L)
    val videoDurationMs: StateFlow<Long> = _videoDurationMs.asStateFlow()
    private val _isTrimming = MutableStateFlow(false)
    val isTrimming: StateFlow<Boolean> = _isTrimming.asStateFlow()
    private val _videoPlanState = MutableStateFlow<VideoPlanState>(VideoPlanState.Idle)
    val videoPlanState: StateFlow<VideoPlanState> = _videoPlanState.asStateFlow()

    // Voice Clone & Recorder state
    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()
    private val _recordAmp = MutableStateFlow(0.1f)
    val recordAmp: StateFlow<Float> = _recordAmp.asStateFlow()
    private val _recordSeconds = MutableStateFlow(0)
    val recordSeconds: StateFlow<Int> = _recordSeconds.asStateFlow()
    private val _lastVoiceSample = MutableStateFlow<File?>(null)
    val lastVoiceSample: StateFlow<File?> = _lastVoiceSample.asStateFlow()
    private val _isCloning = MutableStateFlow(false)
    val isCloning: StateFlow<Boolean> = _isCloning.asStateFlow()
    private var recordMeterJob: Job? = null

    // API Key test state
    private val _apiTestStatus = MutableStateFlow<String?>(null)
    val apiTestStatus: StateFlow<String?> = _apiTestStatus.asStateFlow()
    private val _isTestingKey = MutableStateFlow(false)
    val isTestingKey: StateFlow<Boolean> = _isTestingKey.asStateFlow()

    // Call Assistant state
    private val _isCallRecording = MutableStateFlow(false)
    val isCallRecording: StateFlow<Boolean> = _isCallRecording.asStateFlow()
    private val _isSummarizingCall = MutableStateFlow(false)
    val isSummarizingCall: StateFlow<Boolean> = _isSummarizingCall.asStateFlow()
    private val _simCountdown = MutableStateFlow(0)
    val simCountdown: StateFlow<Int> = _simCountdown.asStateFlow()
    private var activeCallFile: File? = null
    private var callStartTimeMs: Long = 0L

    init {
        seedInitialDataIfEmpty()
    }

    private fun seedInitialDataIfEmpty() {
        viewModelScope.launch {
            val existingMind = dao.observeMindEntries().first()
            if (existingMind.isEmpty()) {
                dao.insertMindEntry(
                    MindEntryEntity(
                        title = "Sweet & Loyal Tone",
                        content = "Hamesha Boss ko pyaar aur respect se Boss keh kar bulao, aur bahut sweet madhur Hinglish me baat karo.",
                        category = "Personal"
                    )
                )
                dao.insertMindEntry(
                    MindEntryEntity(
                        title = "Emotional Empathy",
                        content = "Agar Boss sad ho to dil se udaas ho kar samjhao, aur agar gussa kare to ro kar maafi maango aur pyaar se manaao.",
                        category = "Mood"
                    )
                )
                dao.insertMindEntry(
                    MindEntryEntity(
                        title = "Urja Shield Rule",
                        content = "Chrome ya Google pe koi bhi gandi search ho to bolo: Boss, main aapko aapki urja khatam nahi hone dungi!",
                        category = "Rules"
                    )
                )
            }
            val existingChat = dao.observeMessages().first()
            if (existingChat.isEmpty()) {
                dao.insertMessage(
                    ChatMessageEntity(
                        isFromUser = false,
                        text = "Hey Boss! Main Cutie hoon — aapki personal AI companion. Boliye aaj kya karoon? Call lagana, gaana bajana, photo/video edit, ya dil ki baat...",
                        mood = CutieMood.HAPPY.name,
                        mode = "Chat"
                    )
                )
            }
        }
    }

    fun setMode(mode: String) {
        _activeMode.value = mode
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun dismissError() {
        _chatError.value = null
    }

    /**
     * Executes real Android actions requested by Boss's voice/text ("Jo mai bolu vo kare!").
     */
    fun processCommandOrChat(
        rawText: String,
        context: Context,
        onNavigate: (tab: Int, studioSubTab: Int) -> Unit
    ) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val lower = text.lowercase()

        when {
            // 1. Place real phone call ("call 9876543210", "mummy ko call lagao", "dial ...")
            lower.startsWith("call ") || lower.contains("call lagao") || lower.contains("call karo") || lower.startsWith("dial ") -> {
                val digits = text.filter { it.isDigit() || it == '+' }
                val targetName = text
                    .replace(Regex("""(call|dial|lagao|karo|ko|please|cutie|hey)""", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifBlank { digits.ifBlank { "dialer" } }
                placePhoneCall(context, digits)
                val reply = if (digits.length >= 3) {
                    "Haan Boss! Abhi $digits par call laga rahi hoon."
                } else {
                    "Haan Boss! Dialer khol rahi hoon taaki aap $targetName ko call kar sakein."
                }
                recordQuickAssistantReply(text, reply, CutieMood.HAPPY)
            }

            // 2. Open apps
            lower.contains("open youtube") || lower.contains("youtube kholo") -> {
                launchPackageOrUrl(context, "com.google.android.youtube", "https://www.youtube.com")
                recordQuickAssistantReply(text, "YouTube khol diya Boss!", CutieMood.HAPPY)
            }
            lower.contains("open whatsapp") || lower.contains("whatsapp kholo") -> {
                launchPackageOrUrl(context, "com.whatsapp", "https://wa.me/")
                recordQuickAssistantReply(text, "WhatsApp khol diya Boss!", CutieMood.HAPPY)
            }
            lower.contains("open chrome") || lower.contains("chrome kholo") -> {
                launchPackageOrUrl(context, "com.android.chrome", "https://www.google.com")
                recordQuickAssistantReply(text, "Chrome open kar diya Boss! Focus Guard active hai.", CutieMood.PROTECTIVE)
            }
            lower.contains("open instagram") || lower.contains("instagram kholo") || lower.contains("insta kholo") -> {
                launchPackageOrUrl(context, "com.instagram.android", "https://www.instagram.com/zx_manish_nx?fqnt=c3F2MTV6emZzdXNq")
                recordQuickAssistantReply(text, "Instagram khol rahi hoon Boss!", CutieMood.HAPPY)
            }
            lower.contains("open camera") || lower.contains("camera kholo") -> {
                runCatching { context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                recordQuickAssistantReply(text, "Camera open kar diya Boss!", CutieMood.HAPPY)
            }
            lower.contains("open maps") || lower.contains("maps kholo") -> {
                launchPackageOrUrl(context, "com.google.android.apps.maps", "https://maps.google.com")
                recordQuickAssistantReply(text, "Google Maps open ho gaya Boss!", CutieMood.HAPPY)
            }
            lower.contains("play music") || lower.contains("gaana") || lower.contains("song") -> {
                openMusicSearch(context, text)
                recordQuickAssistantReply(text, "Aapke liye music chala rahi hoon Boss!", CutieMood.EXCITED)
            }

            // 3. Lost phone / live location
            lower.contains("lost my phone") || lower.contains("location bhejo") || lower.contains("live location") -> {
                CutieLocationShareService.start8Hours(context, settings.value.bossName)
                recordQuickAssistantReply(text, "Boss, 8 ghante ke liye Live Location start kar di hai — screen off hone par bhi chalegi!", CutieMood.PROTECTIVE)
            }

            // 4. In-app navigation
            lower.contains("photo edit") || lower.contains("open studio") -> {
                onNavigate(1, 0)
                recordQuickAssistantReply(text, "Photo Editor khol diya Boss!", CutieMood.HAPPY)
            }
            lower.contains("video edit") -> {
                onNavigate(1, 1)
                recordQuickAssistantReply(text, "Video Editor ready hai Boss!", CutieMood.HAPPY)
            }
            lower.contains("voice clone") -> {
                onNavigate(1, 2)
                recordQuickAssistantReply(text, "Voice Clone studio open kar diya Boss!", CutieMood.HAPPY)
            }
            lower.contains("open calls") || lower.contains("call recording") -> {
                onNavigate(2, 0)
                recordQuickAssistantReply(text, "Call Manager & Recordings khol diye Boss!", CutieMood.CARING)
            }
            lower.contains("open mind") || lower.contains("open memory") -> {
                onNavigate(3, 0)
                recordQuickAssistantReply(text, "Mera Mind Memory bank open hai Boss!", CutieMood.CARING)
            }
            lower.contains("open settings") || lower.contains("setting kholo") -> {
                onNavigate(4, 0)
                recordQuickAssistantReply(text, "Settings & API Keys vault open kar diya Boss!", CutieMood.CARING)
            }

            // 5. General conversation / emotion / AI reasoning
            else -> sendUserMessage(text)
        }
    }

    fun placePhoneCall(context: Context, rawNumber: String) {
        val cleanNum = rawNumber.filter { it.isDigit() || it == '+' }
        if (cleanNum.length >= 3) {
            val hasCallPerm = ContextCompat.checkSelfPermission(
                context, Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED
            val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
            runCatching {
                context.startActivity(
                    Intent(action, Uri.parse("tel:$cleanNum")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        } else {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun launchPackageOrUrl(context: Context, pkg: String, fallbackUrl: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openMusicSearch(context: Context, query: String = "hindi romantic songs") {
        val cleaned = query
            .replace(Regex("""(play music|gaana bajao|gaana|song|bajao|cutie)""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { "latest hindi songs" }
        val musicIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(cleaned)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(musicIntent) }
    }

    private fun recordQuickAssistantReply(userText: String, reply: String, mood: CutieMood) {
        viewModelScope.launch {
            _currentMood.value = mood
            dao.insertMessage(ChatMessageEntity(isFromUser = true, text = userText, mood = mood.name, mode = _activeMode.value))
            dao.insertMessage(ChatMessageEntity(isFromUser = false, text = reply, mood = mood.name, mode = _activeMode.value))
            val s = prefs.getSnapshot()
            if (s.autoSpeakReplies) {
                voiceEngine.speakWithElevenLabsOrLocal(
                    text = reply,
                    mood = mood,
                    basePitch = s.voicePitch,
                    baseRate = s.voiceRate,
                    languageTag = s.languageTag,
                    elevenLabsKey = s.elevenLabsApiKey,
                    voiceId = s.elevenLabsVoiceId,
                    useElevenLabs = s.useElevenLabsVoice
                )
            }
        }
    }

    fun fetchQuickWeather() {
        viewModelScope.launch {
            val s = prefs.getSnapshot()
            val lat = if (s.lastSharedLat != 0.0) s.lastSharedLat else 28.6139
            val lng = if (s.lastSharedLng != 0.0) s.lastSharedLng else 77.2090
            try {
                val tempText = withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lng&current_weather=true")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("Weather HTTP ${resp.code}")
                        val cw = JSONObject(resp.body?.string().orEmpty()).optJSONObject("current_weather")
                        val t = cw?.optDouble("temperature") ?: 0.0
                        "${"%.0f".format(t)}°C Live"
                    }
                }
                prefs.setWeatherStatus(tempText)
                showToast("Weather updated: $tempText")
            } catch (e: Exception) {
                showToast("Weather check offline")
            }
        }
    }

    fun setUseHologramVideo(enabled: Boolean) {
        viewModelScope.launch { prefs.setUseHologramVideo(enabled) }
    }

    fun sendUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isGenerating.value) return
        _chatError.value = null

        viewModelScope.launch {
            val s = prefs.getSnapshot()
            val mode = _activeMode.value
            val userMood = aiRepo.detectUserMoodHeuristic(text, _currentMood.value)
            _currentMood.value = userMood

            dao.insertMessage(
                ChatMessageEntity(
                    isFromUser = true,
                    text = text,
                    mood = userMood.name,
                    mode = mode
                )
            )

            val historySnap = messages.value
            val activeMind = dao.getActiveMindEntries()

            _isGenerating.value = true
            _streamingReply.value = ""
            try {
                val reply = aiRepo.sendMessage(
                    userText = text,
                    history = historySnap,
                    mindEntries = activeMind,
                    bossName = s.bossName,
                    mode = mode,
                    customGeminiKey = s.customGeminiApiKey,
                    onPartial = { partial -> _streamingReply.value = partial }
                )
                _currentMood.value = reply.mood
                dao.insertMessage(
                    ChatMessageEntity(
                        isFromUser = false,
                        text = reply.text,
                        mood = reply.mood.name,
                        mode = mode
                    )
                )
                if (s.autoSpeakReplies) {
                    val voiceNote = voiceEngine.speakWithElevenLabsOrLocal(
                        text = reply.text,
                        mood = reply.mood,
                        basePitch = s.voicePitch,
                        baseRate = s.voiceRate,
                        languageTag = s.languageTag,
                        elevenLabsKey = s.elevenLabsApiKey,
                        voiceId = s.elevenLabsVoiceId,
                        useElevenLabs = s.useElevenLabsVoice
                    )
                    if (voiceNote != null) showToast(voiceNote)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cutie chat failed", e)
                _chatError.value = e.localizedMessage ?: "AI reply failed. Internet ya API key check karein."
            } finally {
                _isGenerating.value = false
                _streamingReply.value = ""
            }
        }
    }

    fun speakMessage(text: String, moodName: String) {
        viewModelScope.launch {
            val s = prefs.getSnapshot()
            val mood = runCatching { CutieMood.valueOf(moodName) }.getOrDefault(CutieMood.CARING)
            val err = voiceEngine.speakWithElevenLabsOrLocal(
                text = text,
                mood = mood,
                basePitch = s.voicePitch,
                baseRate = s.voiceRate,
                languageTag = s.languageTag,
                elevenLabsKey = s.elevenLabsApiKey,
                voiceId = s.elevenLabsVoiceId,
                useElevenLabs = s.useElevenLabsVoice
            )
            if (err != null) showToast(err)
        }
    }

    fun stopSpeaking() {
        voiceEngine.stop()
    }

    fun clearChat() {
        viewModelScope.launch {
            dao.clearMessages()
            dao.insertMessage(
                ChatMessageEntity(
                    isFromUser = false,
                    text = "Fresh start Boss! Cutie bilkul ready hai. Bataiye kya help karoon?",
                    mood = CutieMood.CARING.name,
                    mode = "Chat"
                )
            )
            _currentMood.value = CutieMood.CARING
        }
    }

    // ---- MIND BANK ----
    fun addMindEntry(title: String, content: String, category: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            dao.insertMindEntry(MindEntryEntity(title = title.trim(), content = content.trim(), category = category))
            showToast("Mind memory saved! Cutie hamesha yaad rakhegi.")
        }
    }

    fun toggleMindEntry(entry: MindEntryEntity) {
        viewModelScope.launch {
            dao.updateMindEntry(entry.copy(isActive = !entry.isActive, updatedAt = System.currentTimeMillis()))
        }
    }

    fun updateMindEntry(entry: MindEntryEntity, title: String, content: String, category: String) {
        viewModelScope.launch {
            dao.updateMindEntry(
                entry.copy(
                    title = title.trim(),
                    content = content.trim(),
                    category = category,
                    updatedAt = System.currentTimeMillis()
                )
            )
            showToast("Memory updated!")
        }
    }

    fun deleteMindEntry(id: Long) {
        viewModelScope.launch { dao.deleteMindEntry(id) }
    }

    // ---- PHOTO STUDIO ----
    fun loadPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmp = PhotoEditorUtils.loadScaledBitmap(getApplication(), uri)
            if (bmp != null) {
                _photoBitmap.value = bmp
                _editedBitmap.value = bmp
                _photoAiState.value = PhotoAiState.Idle
            } else {
                showToast("Photo load nahi ho payi.")
            }
        }
    }

    fun applyPhotoAdjustments(brightness: Float, contrast: Float, saturation: Float, warmth: Float) {
        val base = _photoBitmap.value ?: return
        viewModelScope.launch {
            _editedBitmap.value = PhotoEditorUtils.applyAdjustments(base, brightness, contrast, saturation, warmth)
        }
    }

    fun applyPreset(preset: PhotoPreset) {
        applyPhotoAdjustments(preset.brightness, preset.contrast, preset.saturation, preset.warmth)
    }

    fun saveEditedPhoto() {
        val target = (_photoAiState.value as? PhotoAiState.Success)?.bitmap ?: _editedBitmap.value ?: return
        viewModelScope.launch {
            val uri = PhotoEditorUtils.saveBitmapToGallery(getApplication(), target)
            if (uri != null) {
                showToast("Edited photo Gallery (Pictures/CutieStudio) me save ho gayi!")
            } else {
                showToast("Save failed. Storage check karein.")
            }
        }
    }

    fun runAiPhotoEdit(instruction: String) {
        val src = _editedBitmap.value ?: _photoBitmap.value
        if (src == null) {
            _photoAiState.value = PhotoAiState.Error("Pehle ek photo select karein.")
            return
        }
        if (instruction.isBlank()) {
            _photoAiState.value = PhotoAiState.Error("Edit instruction likhein (jaise: cyberpunk sunset glow).")
            return
        }
        viewModelScope.launch {
            _photoAiState.value = PhotoAiState.Loading
            try {
                val s = prefs.getSnapshot()
                val resultBmp = aiRepo.editPhotoWithAi(src, instruction.trim(), s.customGeminiApiKey)
                _editedBitmap.value = resultBmp
                _photoAiState.value = PhotoAiState.Success(resultBmp, "AI Edit ready!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI photo edit failed", e)
                _photoAiState.value = PhotoAiState.Error(
                    e.localizedMessage ?: "AI Photo Edit fail hua. Filter/adjust sliders turant kaam karte hain!"
                )
            }
        }
    }

    // ---- VIDEO STUDIO ----
    fun loadVideoFromUri(uri: Uri) {
        _videoUri.value = uri
        viewModelScope.launch {
            _videoDurationMs.value = VideoTrimmerUtils.getVideoDurationMs(getApplication(), uri)
        }
    }

    fun trimAndSaveVideo(startMs: Long, endMs: Long) {
        val uri = _videoUri.value ?: return
        viewModelScope.launch {
            _isTrimming.value = true
            try {
                VideoTrimmerUtils.trimAndSaveVideo(getApplication(), uri, startMs, endMs)
                showToast("Trimmed MP4 Gallery (Movies/CutieStudio) me save ho gaya!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video trim failed", e)
                showToast("Trim failed: ${e.localizedMessage}")
            } finally {
                _isTrimming.value = false
            }
        }
    }

    fun generateVideoPlan(prompt: String, style: String, durationSec: Int) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _videoPlanState.value = VideoPlanState.Loading
            try {
                val s = prefs.getSnapshot()
                val plan = aiRepo.generateVideoDirectorPlan(prompt.trim(), durationSec, style, s.customGeminiApiKey)
                _videoPlanState.value = VideoPlanState.Success(plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video plan failed", e)
                _videoPlanState.value = VideoPlanState.Error(e.localizedMessage ?: "Video edit plan fail hua.")
            }
        }
    }

    // ---- VOICE CLONE ----
    fun startVoiceSampleRecording() {
        val file = recorder.startRecording("voice_clone")
        if (file == null) {
            showToast("Mic recording start nahi ho payi. Permission check karein.")
            return
        }
        _isRecordingVoice.value = true
        _recordSeconds.value = 0
        recordMeterJob?.cancel()
        recordMeterJob = viewModelScope.launch {
            var ticks = 0
            while (_isRecordingVoice.value) {
                _recordAmp.value = recorder.getAmplitudeNormalized()
                delay(150L)
                ticks += 1
                if (ticks % 7 == 0) _recordSeconds.value += 1
            }
        }
    }

    fun stopVoiceSampleRecording() {
        _isRecordingVoice.value = false
        recordMeterJob?.cancel()
        val f = recorder.stopRecording()
        if (f != null) {
            _lastVoiceSample.value = f
            showToast("Voice sample recorded (${_recordSeconds.value}s)!")
        }
    }

    fun playLastVoiceSample() {
        val f = _lastVoiceSample.value ?: return
        voiceEngine.playAudioFile(f)
    }

    fun saveLocalVoiceProfile(name: String, pitch: Float, speed: Float) {
        viewModelScope.launch {
            val samplePath = _lastVoiceSample.value?.absolutePath.orEmpty()
            dao.insertVoiceProfile(
                VoiceProfileEntity(
                    name = name.ifBlank { "Sweet Cutie" },
                    samplePath = samplePath,
                    pitch = pitch,
                    speed = speed,
                    isActive = true
                )
            )
            val s = prefs.getSnapshot()
            prefs.saveVoiceSettings(pitch, speed, s.languageTag, s.autoSpeakReplies, false)
            showToast("Voice profile '$name' saved & active!")
        }
    }

    fun cloneWithElevenLabs(name: String) {
        val sample = _lastVoiceSample.value
        if (sample == null) {
            showToast("Pehle ek voice sample record karein.")
            return
        }
        viewModelScope.launch {
            _isCloning.value = true
            try {
                val s = prefs.getSnapshot()
                val voiceId = voiceEngine.cloneVoiceOnElevenLabs(s.elevenLabsApiKey, name, sample)
                prefs.saveElevenVoiceId(voiceId)
                dao.insertVoiceProfile(
                    VoiceProfileEntity(
                        name = name.ifBlank { "Cloned Cutie" },
                        samplePath = sample.absolutePath,
                        elevenLabsVoiceId = voiceId,
                        pitch = s.voicePitch,
                        speed = s.voiceRate,
                        isActive = true
                    )
                )
                showToast("Voice cloned successfully! Voice ID: ${voiceId.take(8)}...")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "ElevenLabs clone failed", e)
                showToast(e.localizedMessage ?: "Voice clone failed.")
            } finally {
                _isCloning.value = false
            }
        }
    }

    fun activateVoiceProfile(profile: VoiceProfileEntity) {
        viewModelScope.launch {
            dao.setActiveVoiceProfile(profile.id)
            val s = prefs.getSnapshot()
            if (profile.elevenLabsVoiceId.isNotBlank()) {
                prefs.saveElevenVoiceId(profile.elevenLabsVoiceId)
                prefs.saveVoiceSettings(profile.pitch, profile.speed, s.languageTag, s.autoSpeakReplies, true)
            } else {
                prefs.saveVoiceSettings(profile.pitch, profile.speed, s.languageTag, s.autoSpeakReplies, false)
            }
            showToast("${profile.name} voice active!")
        }
    }

    fun deleteVoiceProfile(id: Long) {
        viewModelScope.launch { dao.deleteVoiceProfile(id) }
    }

    // ---- CALL MANAGER & 20s AUTO-ANSWER TEST ----
    fun startSimulated20sMissedCall() {
        viewModelScope.launch {
            val s = prefs.getSnapshot()
            _simCountdown.value = 5 // quick 5s preview of the 20s unanswered flow
            while (_simCountdown.value > 0) {
                delay(1000L)
                _simCountdown.value -= 1
            }
            startCallAssistantRecording(speakGreetingFirst = true)
            showToast("Simulated answer active! Both voices now recording.")
        }
    }

    fun startCallAssistantRecording(speakGreetingFirst: Boolean) {
        viewModelScope.launch {
            val s = prefs.getSnapshot()
            if (speakGreetingFirst) {
                voiceEngine.speakLocal(
                    text = s.callGreetingScript,
                    mood = CutieMood.HAPPY,
                    basePitch = s.voicePitch,
                    baseRate = s.voiceRate,
                    languageTag = s.languageTag
                )
            }
            val file = recorder.startRecording("call_note")
            if (file != null) {
                activeCallFile = file
                callStartTimeMs = System.currentTimeMillis()
                _isCallRecording.value = true
            } else {
                showToast("Call recorder start nahi ho paya. Mic permission allow karein.")
            }
        }
    }

    fun stopAndSaveCallRecording(callerName: String, callerNumber: String, transcriptInput: String) {
        val recorded = recorder.stopRecording() ?: activeCallFile
        val durSec = ((System.currentTimeMillis() - callStartTimeMs) / 1000L).toInt().coerceAtLeast(1)
        _isCallRecording.value = false
        activeCallFile = null

        viewModelScope.launch {
            _isSummarizingCall.value = true
            try {
                val s = prefs.getSnapshot()
                val tx = transcriptInput.trim().ifBlank { "Dual-voice call audio recorded (${durSec}s). Playback available." }
                val aiSum = if (transcriptInput.isNotBlank()) {
                    aiRepo.summarizeCallTranscript(callerName.ifBlank { "Caller" }, tx, s.customGeminiApiKey)
                } else {
                    com.example.ai.CallSummaryResult(
                        summary = "Dual-voice recording (${durSec}s) saved. Sunne ke liye Play dabayein.",
                        actionTask = "Recording sun kar caller ka kaam dekhein"
                    )
                }
                dao.insertCallLog(
                    CallLogEntity(
                        callerName = callerName.trim().ifBlank { "Unknown Caller" },
                        callerNumber = callerNumber.trim().ifBlank { "AI Auto-Answered" },
                        direction = "20s Auto-Answered",
                        durationSeconds = durSec,
                        transcript = tx,
                        summary = aiSum.summary,
                        actionTask = aiSum.actionTask,
                        audioPath = recorded?.absolutePath.orEmpty()
                    )
                )
                showToast("Call recording & AI summary saved!")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Call summary failed", e)
                showToast("Saved without AI summary: ${e.localizedMessage}")
            } finally {
                _isSummarizingCall.value = false
            }
        }
    }

    fun playCallAudio(path: String) {
        if (path.isBlank()) {
            showToast("Is call ke liye audio file nahi hai.")
            return
        }
        voiceEngine.playAudioFile(File(path))
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch { dao.deleteCallLog(id) }
    }

    // ---- SETTINGS & API KEYS ----
    fun saveApiKeys(gemini: String, eleven: String, voiceId: String, extra: String) {
        viewModelScope.launch {
            prefs.saveApiKeys(gemini, eleven, voiceId, extra)
            showToast("API Keys securely saved on this phone!")
        }
    }

    fun testGeminiConnection(keyToTest: String) {
        viewModelScope.launch {
            _isTestingKey.value = true
            _apiTestStatus.value = "Testing connection..."
            try {
                val res = aiRepo.testGeminiKey(keyToTest.trim())
                _apiTestStatus.value = "Connected: $res"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _apiTestStatus.value = "Failed: ${e.localizedMessage}"
            } finally {
                _isTestingKey.value = false
            }
        }
    }

    fun saveVoicePrefs(pitch: Float, rate: Float, langTag: String, autoSpeak: Boolean, useEleven: Boolean) {
        viewModelScope.launch {
            prefs.saveVoiceSettings(pitch, rate, langTag, autoSpeak, useEleven)
        }
    }

    fun saveBossProfile(name: String, wakeWord: Boolean) {
        viewModelScope.launch { prefs.saveBossProfile(name, wakeWord) }
    }

    fun saveFocusGuard(enabled: Boolean, keywordsCsv: String) {
        viewModelScope.launch { prefs.saveFocusGuard(enabled, keywordsCsv) }
    }

    fun triggerUrjaWarningTest() {
        viewModelScope.launch {
            val s = prefs.getSnapshot()
            _currentMood.value = CutieMood.PROTECTIVE
            voiceEngine.speakLocal(
                text = "Boss, main aapko aapki urja khatam nahi hone dungi!",
                mood = CutieMood.PROTECTIVE,
                basePitch = s.voicePitch,
                baseRate = s.voiceRate,
                languageTag = s.languageTag
            )
            dao.insertGuardEvent(
                GuardEventEntity(
                    type = "FOCUS_BLOCK",
                    title = "Focus Shield test triggered",
                    detail = "Boss, main aapko aapki urja khatam nahi hone dungi!"
                )
            )
            showToast("Urja Shield warning spoken!")
        }
    }

    fun saveWhatsAppSettings(enabled: Boolean, trigger: String, contact: String) {
        viewModelScope.launch { prefs.saveWhatsAppSettings(enabled, trigger, contact) }
    }

    fun saveIntruderGuard(enabled: Boolean, passphrase: String, timeoutSec: Int) {
        viewModelScope.launch { prefs.saveIntruderGuard(enabled, passphrase, timeoutSec) }
    }

    fun saveCallSettings(
        autoGreet: Boolean,
        autoAnswer: Boolean = true,
        delaySec: Int = 20,
        dualSpeaker: Boolean = true,
        script: String
    ) {
        viewModelScope.launch { prefs.saveCallSettings(autoGreet, autoAnswer, delaySec, dualSpeaker, script) }
    }

    override fun onCleared() {
        recorder.stopRecording()
        voiceEngine.release()
        super.onCleared()
    }
}

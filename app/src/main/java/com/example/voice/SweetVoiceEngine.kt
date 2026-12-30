package com.example.voice

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.CutieMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "SweetVoiceEngine"

class SweetVoiceEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var mediaPlayer: MediaPlayer? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                selectSweetVoice("hi-IN")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            } else {
                Log.e(TAG, "TTS init failed with status $status")
            }
        }
    }

    private fun selectSweetVoice(languageTag: String) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(languageTag)
        engine.language = locale
        runCatching {
            val preferredVoices = engine.voices.orEmpty()
                .filter { v ->
                    v.locale.language.equals(locale.language, ignoreCase = true) ||
                        (languageTag.startsWith("hi") && v.locale.country.equals("IN", ignoreCase = true))
                }
            // Prefer female/sweet voice tags when reported by the device TTS engine
            val sweet = preferredVoices.firstOrNull { v ->
                val n = v.name.lowercase()
                "female" in n || "hi-in-x-hie" in n || "hi-in-x-hia" in n || "en-in-x-ene" in n || "en-in-x-end" in n
            } ?: preferredVoices.firstOrNull()
            if (sweet != null) {
                engine.voice = sweet
            }
        }
    }

    fun speakLocal(
        text: String,
        mood: CutieMood = CutieMood.CARING,
        basePitch: Float = 1.22f,
        baseRate: Float = 0.94f,
        languageTag: String = "hi-IN"
    ) {
        stop()
        if (!isTtsReady || text.isBlank()) return
        selectSweetVoice(languageTag)
        val cleanText = text
            .replace("*", "")
            .replace("#", "")
            .replace(Regex("""\[MOOD:[A-Z_]+\]"""), "")
            .replace(Regex("""[\uD83C-\uDBFF\uDC00-\uDFFF]+"""), "")
            .trim()

        val tunedPitch = ((basePitch + (mood.pitchBoost - 1.20f)) * 1f).coerceIn(0.85f, 1.45f)
        val tunedRate = (baseRate * (mood.rateFactor / 0.94f)).coerceIn(0.72f, 1.25f)
        tts?.setPitch(tunedPitch)
        tts?.setSpeechRate(tunedRate)
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        _isSpeaking.value = true
    }

    suspend fun speakWithElevenLabsOrLocal(
        text: String,
        mood: CutieMood,
        basePitch: Float,
        baseRate: Float,
        languageTag: String,
        elevenLabsKey: String,
        voiceId: String,
        useElevenLabs: Boolean
    ): String? {
        if (!useElevenLabs || elevenLabsKey.isBlank() || voiceId.isBlank()) {
            speakLocal(text, mood, basePitch, baseRate, languageTag)
            return null
        }
        return try {
            val audioFile = synthesizeElevenLabs(text, elevenLabsKey, voiceId)
            playAudioFile(audioFile)
            null
        } catch (e: Exception) {
            Log.e(TAG, "ElevenLabs TTS failed, falling back to sweet local voice", e)
            speakLocal(text, mood, basePitch, baseRate, languageTag)
            e.localizedMessage ?: "Cloned voice fallback to local sweet voice."
        }
    }

    private suspend fun synthesizeElevenLabs(
        text: String,
        apiKey: String,
        voiceId: String
    ): File = withContext(Dispatchers.IO) {
        val clean = text.replace("*", "").replace(Regex("""\[MOOD:[A-Z_]+\]"""), "").trim()
        val bodyJson = JSONObject().apply {
            put("text", clean)
            put("model_id", "eleven_multilingual_v2")
            put("voice_settings", JSONObject().apply {
                put("stability", 0.45)
                put("similarity_boost", 0.80)
                put("style", 0.55)
            })
        }
        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
            .addHeader("xi-api-key", apiKey)
            .addHeader("Accept", "audio/mpeg")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("ElevenLabs error HTTP ${resp.code}")
            }
            val bytes = resp.body?.bytes() ?: throw IllegalStateException("Empty audio response")
            val out = File(context.cacheDir, "cutie_tts_${System.currentTimeMillis()}.mp3")
            out.writeBytes(bytes)
            out
        }
    }

    suspend fun cloneVoiceOnElevenLabs(
        apiKey: String,
        voiceName: String,
        sampleFile: File
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IllegalStateException("Pehle Settings mein ElevenLabs API key daalein.")
        if (!sampleFile.exists() || sampleFile.length() < 1024) {
            throw IllegalStateException("Voice sample bahut chhota hai. Kam se kam 5-10 second record karein.")
        }
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("name", voiceName.ifBlank { "Cutie Clone" })
            .addFormDataPart("description", "Sweet personal AI voice cloned inside Cutie app")
            .addFormDataPart(
                "files",
                sampleFile.name,
                sampleFile.asRequestBody("audio/mp4".toMediaType())
            )
            .build()

        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/voices/add")
            .addHeader("xi-api-key", apiKey)
            .post(multipart)
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Voice clone failed (HTTP ${resp.code}): ${bodyStr.take(180)}")
            }
            val voiceId = JSONObject(bodyStr).optString("voice_id")
            if (voiceId.isBlank()) throw IllegalStateException("No voice_id returned by ElevenLabs.")
            voiceId
        }
    }

    fun playAudioFile(file: File, onDone: () -> Unit = {}) {
        stop()
        if (!file.exists()) {
            onDone()
            return
        }
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    _isSpeaking.value = false
                    onDone()
                }
                start()
                _isSpeaking.value = true
            }
        }.onFailure {
            Log.e(TAG, "Audio playback failed", it)
            _isSpeaking.value = false
            onDone()
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        _isSpeaking.value = false
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}

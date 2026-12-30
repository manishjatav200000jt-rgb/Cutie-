package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cutieDataStore by preferencesDataStore(name = "cutie_settings_prefs")

data class CutieSettings(
    // Identity & Visual
    val bossName: String = "Boss",
    val languageTag: String = "hi-IN",
    val voicePitch: Float = 1.22f,
    val voiceRate: Float = 0.94f,
    val autoSpeakReplies: Boolean = true,
    val useElevenLabsVoice: Boolean = false,
    val wakeWordEnabled: Boolean = true,
    val useHologramVideo: Boolean = true,
    val weatherStatus: String = "On Request",
    // API Key Vault (for portability across any phone)
    val customGeminiApiKey: String = "",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val customSearchApiKey: String = "",
    // Focus Guard (Urja Shield)
    val focusGuardEnabled: Boolean = true,
    val blockedKeywordsCsv: String = "porn,xxx,sex video,xnxx,xvideos,pornhub,adult site,hentai,nude,brazzers,redtube,sex search",
    val urjaBlocksCount: Int = 0,
    // WhatsApp Lost Phone + Live Location (8 hours, screen off)
    val waLocationEnabled: Boolean = true,
    val waTriggerWord: String = "lost my phone,location,find phone,where are you",
    val waTrustedContact: String = "",
    val waShareActiveUntilMs: Long = 0L,
    val lastSharedLat: Double = 0.0,
    val lastSharedLng: Double = 0.0,
    // 6s Intruder Guard
    val intruderGuardEnabled: Boolean = false,
    val bossPassphrase: String = "han cutie chalane do",
    val intruderTimeoutSec: Int = 6,
    // Call Manager & 20s Auto-Answer
    val callAutoGreetingEnabled: Boolean = true,
    val callAutoAnswerEnabled: Boolean = true,
    val callAutoAnswerDelaySec: Int = 20,
    val callSpeakerDualRecord: Boolean = true,
    val callGreetingScript: String = "Namaste! Mere Boss abhi 20 second se call answer nahi kar paye, main unki assistant Cutie bol rahi hoon. Bataiye kis liye call kiya aur kya kaam hai? Main Boss ko recording aur summary de dungi."
)

class CutiePreferences(private val context: Context) {

    private object Keys {
        val BOSS_NAME = stringPreferencesKey("boss_name")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val USE_ELEVEN = booleanPreferencesKey("use_eleven")
        val WAKE_WORD = booleanPreferencesKey("wake_word")
        val USE_HOLOGRAM = booleanPreferencesKey("use_hologram_video")
        val WEATHER_STATUS = stringPreferencesKey("weather_status")

        val GEMINI_KEY = stringPreferencesKey("custom_gemini_key")
        val ELEVEN_KEY = stringPreferencesKey("eleven_labs_key")
        val ELEVEN_VOICE_ID = stringPreferencesKey("eleven_labs_voice_id")
        val SEARCH_KEY = stringPreferencesKey("custom_search_key")

        val FOCUS_GUARD = booleanPreferencesKey("focus_guard")
        val BLOCKED_KEYWORDS = stringPreferencesKey("blocked_keywords")
        val URJA_BLOCKS = intPreferencesKey("urja_blocks")

        val WA_ENABLED = booleanPreferencesKey("wa_loc_enabled")
        val WA_TRIGGER = stringPreferencesKey("wa_trigger")
        val WA_CONTACT = stringPreferencesKey("wa_trusted_contact")
        val WA_UNTIL = longPreferencesKey("wa_until_ms")
        val LAST_LAT = stringPreferencesKey("last_lat")
        val LAST_LNG = stringPreferencesKey("last_lng")

        val INTRUDER_ENABLED = booleanPreferencesKey("intruder_enabled")
        val BOSS_PASS = stringPreferencesKey("boss_passphrase")
        val INTRUDER_TIMEOUT = intPreferencesKey("intruder_timeout")

        val CALL_AUTO_GREET = booleanPreferencesKey("call_auto_greet")
        val CALL_AUTO_ANSWER = booleanPreferencesKey("call_auto_answer")
        val CALL_DELAY_SEC = intPreferencesKey("call_delay_sec")
        val CALL_DUAL_SPEAKER = booleanPreferencesKey("call_dual_speaker")
        val CALL_SCRIPT = stringPreferencesKey("call_script")
    }

    val settingsFlow: Flow<CutieSettings> = context.cutieDataStore.data.map { p ->
        CutieSettings(
            bossName = p[Keys.BOSS_NAME] ?: "Boss",
            languageTag = p[Keys.LANGUAGE_TAG] ?: "hi-IN",
            voicePitch = p[Keys.VOICE_PITCH] ?: 1.22f,
            voiceRate = p[Keys.VOICE_RATE] ?: 0.94f,
            autoSpeakReplies = p[Keys.AUTO_SPEAK] ?: true,
            useElevenLabsVoice = p[Keys.USE_ELEVEN] ?: false,
            wakeWordEnabled = p[Keys.WAKE_WORD] ?: true,
            useHologramVideo = p[Keys.USE_HOLOGRAM] ?: true,
            weatherStatus = p[Keys.WEATHER_STATUS] ?: "On Request",
            customGeminiApiKey = p[Keys.GEMINI_KEY] ?: "",
            elevenLabsApiKey = p[Keys.ELEVEN_KEY] ?: "",
            elevenLabsVoiceId = p[Keys.ELEVEN_VOICE_ID] ?: "",
            customSearchApiKey = p[Keys.SEARCH_KEY] ?: "",
            focusGuardEnabled = p[Keys.FOCUS_GUARD] ?: true,
            blockedKeywordsCsv = p[Keys.BLOCKED_KEYWORDS]
                ?: "porn,xxx,sex video,xnxx,xvideos,pornhub,adult site,hentai,nude,brazzers,redtube,sex search",
            urjaBlocksCount = p[Keys.URJA_BLOCKS] ?: 0,
            waLocationEnabled = p[Keys.WA_ENABLED] ?: true,
            waTriggerWord = p[Keys.WA_TRIGGER] ?: "lost my phone,location,find phone,where are you",
            waTrustedContact = p[Keys.WA_CONTACT] ?: "",
            waShareActiveUntilMs = p[Keys.WA_UNTIL] ?: 0L,
            lastSharedLat = p[Keys.LAST_LAT]?.toDoubleOrNull() ?: 0.0,
            lastSharedLng = p[Keys.LAST_LNG]?.toDoubleOrNull() ?: 0.0,
            intruderGuardEnabled = p[Keys.INTRUDER_ENABLED] ?: false,
            bossPassphrase = p[Keys.BOSS_PASS] ?: "han cutie chalane do",
            intruderTimeoutSec = p[Keys.INTRUDER_TIMEOUT] ?: 6,
            callAutoGreetingEnabled = p[Keys.CALL_AUTO_GREET] ?: true,
            callAutoAnswerEnabled = p[Keys.CALL_AUTO_ANSWER] ?: true,
            callAutoAnswerDelaySec = p[Keys.CALL_DELAY_SEC] ?: 20,
            callSpeakerDualRecord = p[Keys.CALL_DUAL_SPEAKER] ?: true,
            callGreetingScript = p[Keys.CALL_SCRIPT]
                ?: "Namaste! Mere Boss abhi 20 second se call answer nahi kar paye, main unki assistant Cutie bol rahi hoon. Bataiye kis liye call kiya aur kya kaam hai? Main Boss ko recording aur summary de dungi."
        )
    }

    suspend fun getSnapshot(): CutieSettings = settingsFlow.first()

    suspend fun saveApiKeys(gemini: String, eleven: String, voiceId: String, extra: String) {
        context.cutieDataStore.edit {
            it[Keys.GEMINI_KEY] = gemini.trim()
            it[Keys.ELEVEN_KEY] = eleven.trim()
            it[Keys.ELEVEN_VOICE_ID] = voiceId.trim()
            it[Keys.SEARCH_KEY] = extra.trim()
        }
    }

    suspend fun saveElevenVoiceId(voiceId: String) {
        context.cutieDataStore.edit {
            it[Keys.ELEVEN_VOICE_ID] = voiceId.trim()
            if (voiceId.isNotBlank()) it[Keys.USE_ELEVEN] = true
        }
    }

    suspend fun saveVoiceSettings(pitch: Float, rate: Float, lang: String, autoSpeak: Boolean, useEleven: Boolean) {
        context.cutieDataStore.edit {
            it[Keys.VOICE_PITCH] = pitch
            it[Keys.VOICE_RATE] = rate
            it[Keys.LANGUAGE_TAG] = lang
            it[Keys.AUTO_SPEAK] = autoSpeak
            it[Keys.USE_ELEVEN] = useEleven
        }
    }

    suspend fun setUseHologramVideo(enabled: Boolean) {
        context.cutieDataStore.edit { it[Keys.USE_HOLOGRAM] = enabled }
    }

    suspend fun setWeatherStatus(status: String) {
        context.cutieDataStore.edit { it[Keys.WEATHER_STATUS] = status }
    }

    suspend fun saveBossProfile(name: String, wakeEnabled: Boolean) {
        context.cutieDataStore.edit {
            it[Keys.BOSS_NAME] = name.trim().ifEmpty { "Boss" }
            it[Keys.WAKE_WORD] = wakeEnabled
        }
    }

    suspend fun saveFocusGuard(enabled: Boolean, keywordsCsv: String) {
        context.cutieDataStore.edit {
            it[Keys.FOCUS_GUARD] = enabled
            it[Keys.BLOCKED_KEYWORDS] = keywordsCsv
        }
    }

    suspend fun incrementUrjaBlocks() {
        context.cutieDataStore.edit {
            val cur = it[Keys.URJA_BLOCKS] ?: 0
            it[Keys.URJA_BLOCKS] = cur + 1
        }
    }

    suspend fun saveWhatsAppSettings(enabled: Boolean, trigger: String, trustedContact: String) {
        context.cutieDataStore.edit {
            it[Keys.WA_ENABLED] = enabled
            it[Keys.WA_TRIGGER] = trigger.trim().ifEmpty { "lost my phone,location" }
            it[Keys.WA_CONTACT] = trustedContact.trim()
        }
    }

    suspend fun updateLiveLocationSession(untilMs: Long, lat: Double, lng: Double) {
        context.cutieDataStore.edit {
            it[Keys.WA_UNTIL] = untilMs
            it[Keys.LAST_LAT] = lat.toString()
            it[Keys.LAST_LNG] = lng.toString()
        }
    }

    suspend fun saveIntruderGuard(enabled: Boolean, passphrase: String, timeoutSec: Int) {
        context.cutieDataStore.edit {
            it[Keys.INTRUDER_ENABLED] = enabled
            it[Keys.BOSS_PASS] = passphrase.trim().ifEmpty { "han cutie chalane do" }
            it[Keys.INTRUDER_TIMEOUT] = timeoutSec.coerceIn(4, 15)
        }
    }

    suspend fun saveCallSettings(
        autoGreet: Boolean,
        autoAnswer: Boolean = true,
        delaySec: Int = 20,
        dualSpeaker: Boolean = true,
        script: String
    ) {
        context.cutieDataStore.edit {
            it[Keys.CALL_AUTO_GREET] = autoGreet
            it[Keys.CALL_AUTO_ANSWER] = autoAnswer
            it[Keys.CALL_DELAY_SEC] = delaySec.coerceIn(8, 35)
            it[Keys.CALL_DUAL_SPEAKER] = dualSpeaker
            it[Keys.CALL_SCRIPT] = script.trim()
        }
    }
}

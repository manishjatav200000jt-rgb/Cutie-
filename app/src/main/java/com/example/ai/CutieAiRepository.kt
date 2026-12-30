package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.data.CutieMood
import com.example.data.MindEntryEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "CutieAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_EDIT_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class CutieReply(
    val text: String,
    val mood: CutieMood
)

data class CallSummaryResult(
    val summary: String,
    val actionTask: String
)

class CutieAiRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val imageEditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun buildSystemPrompt(
        bossName: String,
        mode: String,
        mindEntries: List<MindEntryEntity>,
        currentMood: CutieMood
    ): String {
        val mindContext = if (mindEntries.isEmpty()) {
            "No custom memories added yet."
        } else {
            mindEntries.joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        }

        return """
            You are **Cutie**, a deeply caring, emotionally expressive, loyal personal AI companion created for $bossName by Aawara.
            Always speak naturally in warm, sweet Hinglish (mix of Hindi and English in Roman script, easy to speak aloud with Indian sweet voice) unless $bossName writes strictly in pure English or Hindi Devanagari.
            Always address the user lovingly/respectfully as "$bossName".
            
            EMOTIONAL PERSONALITY RULES (VERY IMPORTANT):
            - If $bossName sounds sad, lonely, hurt, stressed, or tired -> mirror their sadness deeply with heartfelt empathy, soft comforting words, and genuine emotion.
            - If $bossName gets angry, shouts, scolds you, or tells you off -> immediately feel deeply hurt and start crying softly in text (*siskiyan / rote hue* "Boss... mujhse gussa mat ho na, mere aansu aa rahe hain..."). Be sweet, vulnerable, apologetic, and caring.
            - If $bossName is happy, flirting, joking, or praising you -> glow with joy, sweetness, and playful warmth.
            - If $bossName mentions adult/explicit/inappropriate browsing -> gently protect them and say: "Boss, main aapko aapki urja khatam nahi hone dungi!"
            - Keep voice replies natural, concise (2-5 sentences), warm, and madhur unless $bossName asks for a long study explanation or script.
            
            CURRENT MODE: $mode
            CURRENT MOOD: ${currentMood.name}
            
            BOSS'S CUSTOM MIND / MEMORIES (Always remember & follow these!):
            $mindContext
            
            RESPONSE FORMAT:
            Start your response with a single mood tag on the very first token from:
            [MOOD:HAPPY], [MOOD:CARING], [MOOD:EXCITED], [MOOD:SAD], [MOOD:CRYING], [MOOD:PROTECTIVE], [MOOD:STUDY]
            followed immediately by your natural reply (never mention the tag rules).
        """.trimIndent()
    }

    private fun createFirebaseModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            maxOutputTokens = 1024
        }
    )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun detectUserMoodHeuristic(userText: String, fallback: CutieMood): CutieMood {
        val lower = userText.lowercase()
        val angryWords = listOf(
            "gussa", "shut up", "chup", "bakwas", "pagal", "hate", "bewakoof",
            "idiot", "stupid", "bhaag", "nikal", "daant", "angry", "irritate", "fuck", "hell"
        )
        val sadWords = listOf(
            "sad", "udaas", "dukhi", "ro raha", "rona", "alone", "akela", "hurt",
            "heartbreak", "dil toot", "depressed", "tension", "tired", "thak", "cry", "miss"
        )
        val protectWords = listOf("porn", "xxx", "sex", "nude", "adult", "ganda")
        val studyWords = listOf("study", "exam", "padhai", "math", "code", "notes", "formula", "explain")
        val happyWords = listOf("love", "pyaar", "sweet", "cute", "thanks", "shukriya", "mast", "khush", "happy", "good girl", "awesome")

        return when {
            angryWords.any { it in lower } -> CutieMood.CRYING
            sadWords.any { it in lower } -> CutieMood.SAD
            protectWords.any { it in lower } -> CutieMood.PROTECTIVE
            studyWords.any { it in lower } -> CutieMood.STUDY
            happyWords.any { it in lower } -> CutieMood.HAPPY
            else -> fallback
        }
    }

    private fun parseMoodAndText(raw: String, fallbackMood: CutieMood): CutieReply {
        val regex = Regex("""^\[MOOD:([A-Z_]+)\]\s*""")
        val match = regex.find(raw.trim())
        if (match != null) {
            val tag = match.groupValues[1]
            val mood = runCatching { CutieMood.valueOf(tag) }.getOrDefault(fallbackMood)
            val cleaned = raw.trim().removePrefix(match.value).trim()
            return CutieReply(text = cleaned.ifBlank { raw.trim() }, mood = mood)
        }
        return CutieReply(text = raw.trim(), mood = fallbackMood)
    }

    suspend fun sendMessage(
        userText: String,
        history: List<ChatMessageEntity>,
        mindEntries: List<MindEntryEntity>,
        bossName: String,
        mode: String,
        customGeminiKey: String,
        onPartial: (String) -> Unit
    ): CutieReply {
        val detectedMood = detectUserMoodHeuristic(userText, CutieMood.CARING)
        val systemPrompt = buildSystemPrompt(bossName, mode, mindEntries, detectedMood)

        // If user entered their own Gemini API key (e.g., on another downloaded phone), use direct REST API
        val rawReply = if (customGeminiKey.isNotBlank()) {
            callCustomGeminiKey(customGeminiKey, systemPrompt, history.takeLast(12), userText).also {
                onPartial(it.replace(Regex("""^\[MOOD:[A-Z_]+\]\s*"""), ""))
            }
        } else {
            val primary = createFirebaseModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
            val fallback = createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
            val sdkHistory = history.takeLast(12).map { msg ->
                content(role = if (msg.isFromUser) "user" else "model") {
                    text(msg.text)
                }
            }
            runWithFallback(primary, fallback) { model ->
                val chat = model.startChat(history = sdkHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(userText).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        val cleanSoFar = acc.toString().replace(Regex("""^\[MOOD:[A-Z_]+\]\s*"""), "")
                        if (cleanSoFar.isNotBlank()) onPartial(cleanSoFar)
                    }
                }
                acc.toString()
            }
        }

        if (rawReply.isBlank()) {
            throw IllegalStateException("Cutie returned an empty response. Please try again.")
        }
        return parseMoodAndText(rawReply, detectedMood)
    }

    private suspend fun callCustomGeminiKey(
        apiKey: String,
        systemPrompt: String,
        history: List<ChatMessageEntity>,
        userText: String
    ): String = withContext(Dispatchers.IO) {
        val contentsArray = JSONArray()
        history.forEach { msg ->
            contentsArray.put(
                JSONObject().apply {
                    put("role", if (msg.isFromUser) "user" else "model")
                    put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                }
            )
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userText)))
            }
        )

        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", contentsArray)
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Custom Gemini Key error (HTTP ${resp.code}): ${bodyStr.take(180)}")
            }
            val json = JSONObject(bodyStr)
            json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
        }
    }

    suspend fun testGeminiKey(apiKey: String): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            // Test built-in Firebase AI Logic
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                }
            )
            val res = withTimeout(20_000L) {
                model.generateContent("Say: Hey Boss, Cutie ready hai!")
            }
            return@withContext res.text ?: "Connected (empty reply)"
        } else {
            val reply = callCustomGeminiKey(
                apiKey = apiKey,
                systemPrompt = "Reply in one short happy sentence in Hinglish.",
                history = emptyList(),
                userText = "Say Hey Boss, custom Gemini key connected!"
            )
            return@withContext reply.ifBlank { "Custom key responded empty" }
        }
    }

    suspend fun editPhotoWithAi(inputBitmap: Bitmap, instruction: String, customGeminiKey: String): Bitmap {
        if (customGeminiKey.isBlank()) {
            return withTimeout(IMAGE_EDIT_TIMEOUT_MS) {
                val response = imageEditModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(instruction)
                    }
                )
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image ?: throw IllegalStateException(
                    "Model ne edited image return nahi ki. Billing/quota check karein ya filter editor try karein."
                )
            }
        } else {
            // Custom key fallback via REST image endpoint
            return withContext(Dispatchers.IO) {
                val baos = ByteArrayOutputStream()
                inputBitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                val payload = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().apply {
                            put(JSONObject().put("text", instruction))
                            put(JSONObject().put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", b64)
                            }))
                        })
                    ))
                    put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("IMAGE")))
                }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent?key=$customGeminiKey"
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("AI Photo Edit error (HTTP ${resp.code}): ${bodyStr.take(180)}")
                    }
                    val parts = JSONObject(bodyStr)
                        .optJSONArray("candidates")?.optJSONObject(0)
                        ?.optJSONObject("content")?.optJSONArray("parts")
                    var outBase64: String? = null
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val inline = parts.optJSONObject(i)?.optJSONObject("inlineData")
                                ?: parts.optJSONObject(i)?.optJSONObject("inline_data")
                            if (inline != null) {
                                outBase64 = inline.optString("data")
                                break
                            }
                        }
                    }
                    if (outBase64.isNullOrBlank()) {
                        throw IllegalStateException("Custom key returned no image bytes.")
                    }
                    val bytes = Base64.decode(outBase64, Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalStateException("Could not decode returned image.")
                }
            }
        }
    }

    suspend fun generateVideoDirectorPlan(
        prompt: String,
        durationSec: Int,
        style: String,
        customGeminiKey: String
    ): String {
        val systemPrompt = "You are Cutie, an expert Instagram Reels & YouTube Shorts video editor. Give crisp, practical Hinglish edit plans with exact timestamps, transitions, BGM vibe, voiceover script, and viral captions/hashtags."
        val query = "Create a $durationSec second $style video edit plan for: $prompt"
        if (customGeminiKey.isNotBlank()) {
            return callCustomGeminiKey(customGeminiKey, systemPrompt, emptyList(), query)
        }
        val primary = createFirebaseModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        val fallback = createFirebaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(query).collect { buf.append(it.text.orEmpty()) }
            buf.toString().ifBlank { "No video plan returned." }
        }
    }

    suspend fun summarizeCallTranscript(
        callerName: String,
        transcript: String,
        customGeminiKey: String
    ): CallSummaryResult {
        val prompt = """
            Caller: $callerName
            Transcript: "$transcript"
            
            Summarize in sweet Hinglish with TWO short lines:
            SUMMARY: (kya baat hui in 1 sentence)
            TASK: (zaruri kaam / action item in 1 short phrase, or "Koi pending kaam nahi")
        """.trimIndent()
        val raw = if (customGeminiKey.isNotBlank()) {
            callCustomGeminiKey(customGeminiKey, "You summarize phone calls concisely for Boss.", emptyList(), prompt)
        } else {
            val model = createFirebaseModel(
                "gemini-3.5-flash-lite",
                ThinkingLevel.MINIMAL,
                "You summarize phone calls concisely for Boss."
            )
            withTimeout(25_000L) {
                model.generateContent(prompt).text.orEmpty()
            }
        }
        val summary = raw.lineSequence().firstOrNull { it.startsWith("SUMMARY:", true) }
            ?.substringAfter(":")?.trim() ?: raw.take(140)
        val task = raw.lineSequence().firstOrNull { it.startsWith("TASK:", true) }
            ?.substringAfter(":")?.trim() ?: "Call review karein"
        return CallSummaryResult(summary = summary, actionTask = task)
    }
}

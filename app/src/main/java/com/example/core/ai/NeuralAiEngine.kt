package com.example.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NeuralAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

data class AssistantCommandPlan(
    val action: String,
    val target: String = "",
    val query: String = "",
    val reply: String = ""
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Real Gemini AI Engine powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (ThinkingLevel.LOW) with automatic split-timeout failover
 * to `gemini-3.5-flash-lite` (ThinkingLevel.MINIMAL) for low-latency streaming chat,
 * multimodal Scene/Screen Vision analysis, Hinglish/regional translation, and briefings.
 */
class NeuralAiEngine {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun buildSystemPrompt(
        coreMode: String,
        languageMode: String,
        translatorTarget: String?,
        memories: List<String>
    ): String {
        val persona = when (coreMode) {
            "COMPANION" -> "You are Mantu (in Kannada: ಮಾಂತು — NEVER write ಮಂಟು), a warm, friendly, empathetic AI companion speaking naturally."
            "FOCUS" -> "You are Mantu (in Kannada: ಮಾಂತು — NEVER write ಮಂಟು) in Focus Mode: ultra-concise, actionable, zero-fluff productivity intelligence."
            else -> "You are Mantu (in Kannada: ಮಾಂತು — NEVER write ಮಂಟು), an advanced futuristic Android AI assistant developed by Mantesha D."
        }
        val langDirective = if (!translatorTarget.isNullOrBlank()) {
            "TRANSLATOR MODE ACTIVE: Translate the user's message clearly into $translatorTarget and provide a brief phonetic pronunciation if helpful. Whenever writing the name Mantu in Kannada, always write ಮಾಂತು (never ಮಂಟು)."
        } else {
            when (languageMode) {
                "KANNADA" -> "Reply naturally in clear Kannada (ಕನ್ನಡ). CRITICAL: Always write the name as ಮಾಂತು (NEVER ಮಂಟು)."
                "HINDI" -> "Reply naturally in clear conversational Hindi (हिन्दी)."
                "TAMIL" -> "Reply naturally in clear Tamil (தமிழ்)."
                "TELUGU" -> "Reply naturally in clear Telugu (తెలుగు)."
                else -> "Reply naturally in crisp, spoken-friendly English."
            }
        }
        val memoryBlock = if (memories.isEmpty()) {
            "No saved user memories yet."
        } else {
            "Saved User Memories:\n" + memories.joinToString("\n") { "- $it" }
        }
        return "$persona\n$langDirective\nKeep spoken answers concise (2-4 sentences unless user asks for details). Never ask the user to open Chrome; answer directly.\n$memoryBlock"
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        systemPrompt: String,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Multi-turn streaming chat with persistent memory & persona injection.
     */
    suspend fun streamChatReply(
        historyPairs: List<Pair<String, String>>,
        userMessage: String,
        coreMode: String,
        languageMode: String,
        translatorTarget: String?,
        memories: List<String>,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val sys = buildSystemPrompt(coreMode, languageMode, translatorTarget, memories)
        val history: List<Content> = historyPairs.takeLast(12).map { (role, text) ->
            content(role) { text(text) }
        }
        return runWithFallback(sys) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    /**
     * Multimodal Vision: Scene Analysis (object recognition, OCR text reading, context comprehension)
     * & Gallery / Screen Photo Analysis.
     */
    suspend fun analyzeImageStream(
        bitmap: Bitmap,
        taskPrompt: String,
        languageMode: String,
        memories: List<String>,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val scaled = scaleBitmapSafely(bitmap, maxSidePx = 1024)
        val sys = buildSystemPrompt("ASSISTANT", languageMode, null, memories)
        val multimodalPrompt = content {
            image(scaled)
            text(taskPrompt)
        }
        return runWithFallback(sys) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    /**
     * Real-time Daily Briefing & Web Knowledge Answer.
     */
    suspend fun generateBriefingStream(
        city: String,
        weatherSummary: String,
        batteryPct: Int,
        languageMode: String,
        memories: List<String>,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val sys = buildSystemPrompt("ASSISTANT", languageMode, null, memories)
        val prompt = """
            Deliver a crisp spoken Mantu Neural Briefing for the user:
            - Current Location: $city
            - Live Weather: $weatherSummary
            - Battery Status: $batteryPct%
            - Include a quick motivational focus tip and 3 concise tech/world focus bullet highlights for today.
        """.trimIndent()
        return runWithFallback(sys) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    // --- Runtime AI Image Generation & Editing (Firebase AI Logic: gemini-nano-banana-2.1) ---

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    /**
     * Generates a brand-new image from a text prompt using Gemini Nano Banana 2.1.
     * Uses a realistic 60-second timeout and never returns mock/placeholder bitmaps.
     */
    suspend fun generateImage(promptText: String): Bitmap {
        val clean = promptText.trim()
        require(clean.isNotBlank()) { "Please describe the image you want to generate." }
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageModel.generateContent(clean)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: error("No image was returned by Gemini. Please try a different prompt.")
        }
    }

    /**
     * Edits an existing photo/image using natural-language instructions via Gemini Nano Banana 2.1.
     * Uses a realistic 60-second timeout and never returns mock/placeholder bitmaps.
     */
    suspend fun editImage(inputBitmap: Bitmap, editInstruction: String): Bitmap {
        val clean = editInstruction.trim()
        require(clean.isNotBlank()) { "Please describe how you want to edit the image." }
        val scaled = scaleBitmapSafely(inputBitmap, maxSidePx = 1024)
        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = imageModel.generateContent(
                content {
                    image(scaled)
                    text(clean)
                }
            )
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: error("Gemini did not return an edited image. Try clarifying your edit instruction.")
        }
    }

    // --- Structured JSON Universal Personal Assistant Command Planner ---

    private val commandPlanSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "CHAT",
                    "GENERATE_IMAGE",
                    "EDIT_IMAGE",
                    "SEND_SMS",
                    "SEND_WHATSAPP",
                    "SEND_PHOTO",
                    "SEND_VIDEO",
                    "SHOPPING",
                    "ORDER_FOOD",
                    "INSTAGRAM",
                    "FACEBOOK",
                    "YOUTUBE",
                    "SPOTIFY",
                    "TELEGRAM",
                    "CALL",
                    "OPEN_APP",
                    "CAMERA",
                    "LIVE_MAP",
                    "TORCH",
                    "ALARM",
                    "TIMER"
                ),
                description = "The exact device or AI action requested by the user. Use CHAT for general questions or conversation."
            ),
            "target" to Schema.string(
                description = "Recipient name/phone for messages/calls, or platform name (AMAZON, FLIPKART, MYNTRA, BLINKIT, MEESHO, SWIGGY, ZOMATO, DOMINOS, WHATSAPP, INSTAGRAM, FACEBOOK, TELEGRAM, YOUTUBE, ON, OFF, SELFIE, VIDEO), or app name."
            ),
            "query" to Schema.string(
                description = "The core payload: message text, image generation prompt, image edit instruction, product to buy, food item to order, search query, Instagram username, or numeric time/minutes."
            ),
            "reply" to Schema.string(
                description = "Short 1-sentence friendly confirmation in the user's language (in Kannada always write ಮಾಂತು, never ಮಂಟು)."
            )
        ),
        optionalProperties = listOf("target", "query")
    )

    private fun plannerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val plannerSystemPrompt = content {
        text(
            """
            You are Mantu's Android Personal Assistant Command Router.
            Classify the user's message into ONE executable action so the phone performs the user's work immediately.
            Rules:
            - GENERATE_IMAGE: user wants to generate, create, draw, make, or design a picture/image/wallpaper/logo/art. Put the full descriptive image prompt in `query`.
            - EDIT_IMAGE: user wants to edit, modify, transform, remove background, restyle, or enhance a photo/image (especially when hasAttachedImage=true). Put the edit instruction in `query`.
            - SEND_WHATSAPP: user wants to send a WhatsApp text message. Put contact name or phone in `target`, message body in `query`.
            - SEND_SMS: user wants to send a text message / SMS. Put contact name or phone in `target`, message body in `query`.
            - SEND_PHOTO: user wants to send/share/post a photo or picture (to WhatsApp, Instagram, Facebook, Telegram, or general share). Put platform in `target`, optional caption in `query`.
            - SEND_VIDEO: user wants to send/share/post a video (to WhatsApp, Instagram, Facebook, YouTube, Telegram, or general share). Put platform in `target`, optional caption in `query`.
            - ORDER_FOOD: user wants to order food, snacks, meals, biryani, pizza, dosa, coffee, etc. Put SWIGGY, ZOMATO, BLINKIT, or DOMINOS in `target` (default SWIGGY) and food item in `query`.
            - SHOPPING: user wants to shop, buy, order a product/clothes/electronics/groceries. Put AMAZON, FLIPKART, MYNTRA, BLINKIT, or MEESHO in `target` (default AMAZON) and product name in `query`.
            - INSTAGRAM / FACEBOOK / YOUTUBE / SPOTIFY / TELEGRAM: user wants to open, watch, play, or search on that app. Put search/username/song in `query`.
            - CALL: dial a contact or phone number (`target`).
            - OPEN_APP: open any other installed app (`target`).
            - CAMERA: open camera (`target` = REAR, SELFIE, or VIDEO).
            - LIVE_MAP: open map / navigation / location.
            - TORCH: flashlight (`target` = ON, OFF, or TOGGLE).
            - ALARM / TIMER: set alarm or countdown timer (`query` = hour or minutes).
            - CHAT: general questions, advice, translation, news, explanations, greetings, or anything not requiring an app/tool action.
            """.trimIndent()
        )
    }

    private val primaryPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = plannerConfig(ThinkingLevel.LOW),
            systemInstruction = plannerSystemPrompt
        )
    }

    private val fallbackPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = plannerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = plannerSystemPrompt
        )
    }

    /**
     * Uses Gemini structured JSON output (streamed + split-timeout failover) to classify any
     * natural-language request into an actionable AssistantCommandPlan.
     */
    suspend fun planAssistantAction(
        userMessage: String,
        languageMode: String,
        hasAttachedImage: Boolean,
        hasAttachedVideo: Boolean,
        favoriteContacts: List<String>
    ): AssistantCommandPlan {
        val prompt = buildString {
            appendLine("User language preference: $languageMode")
            appendLine("hasAttachedImage: $hasAttachedImage")
            appendLine("hasAttachedVideo: $hasAttachedVideo")
            if (favoriteContacts.isNotEmpty()) {
                appendLine("Saved contacts: ${favoriteContacts.joinToString(", ")}")
            }
            appendLine("User message: $userMessage")
        }
        val jsonText = runWithExplicitFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonText.isBlank()) return AssistantCommandPlan(action = "CHAT")
        val obj = JSONObject(jsonText)
        return AssistantCommandPlan(
            action = obj.optString("action", "CHAT").uppercase(),
            target = obj.optString("target", "").trim(),
            query = obj.optString("query", "").trim(),
            reply = obj.optString("reply", "").trim()
        )
    }

    private suspend fun <T> runWithExplicitFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary structured model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun scaleBitmapSafely(source: Bitmap, maxSidePx: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSidePx && h <= maxSidePx) return source
        val ratio = maxSidePx.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}

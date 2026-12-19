package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "GeminiMatchService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
    "deadline exceeded",
)

private const val SYSTEM_PROMPT_AR = """
أنت محلل كرة قدم ومساعد تقني ذكي داخل تطبيق "كورة لايف" لمشاهدة المباريات عبر روابط HLS/m3u8.
أجب دائماً باللغة العربية الواضحة والمنظمة وبأسلوب رياضي احترافي ومختصر.
عندما يُطلب منك تشخيص خطأ في رابط m3u8، وضّح السبب المحتمل بدقة مع خطوات عملية لحل المشكلة (مثل Header User-Agent، Referer، Origin، انتهاء صلاحية Token، أو حظر جغرافي/HTTP).
لا تخترع نتائج مباريات حالية غير مؤكدة أو تدّعي وجود بث مباشر غير حقيقي.
"""

data class CategorizedEntryUpdate(
    val index: Int,
    val cleanTitle: String,
    val category: StreamCategory
)

class GeminiMatchService {

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SYSTEM_PROMPT_AR) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val categorizeSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                description = "List of categorized football/sports channels",
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "0-based index matching input list"),
                        "cleanTitle" to Schema.string(description = "Clean short Arabic or concise display title"),
                        "category" to Schema.enumeration(
                            values = listOf("MATCH", "SPORTS", "UCL", "LOCAL", "OTHER"),
                            description = "Best matching category"
                        )
                    )
                )
            )
        )
    )

    private fun createCategorizeModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = categorizeSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryCategorizeModel by lazy {
        createCategorizeModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackCategorizeModel by lazy {
        createCategorizeModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        history: List<ChatMessage>,
        userPrompt: String,
        onChunk: (String) -> Unit
    ): String {
        val sdkHistory: List<Content> = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(12)
            .map { msg ->
                content(if (msg.isUser) "user" else "model") { text(msg.text) }
            }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamDiagnosis(
        streamTitle: String,
        streamUrl: String,
        errorSummary: String,
        hasCustomHeaders: Boolean,
        onChunk: (String) -> Unit
    ): String {
        val safeUrlHost = runCatching {
            val uri = android.net.Uri.parse(streamUrl)
            "${uri.scheme ?: "?"}://${uri.host ?: "unknown"}${uri.path?.take(60).orEmpty()}"
        }.getOrDefault(streamUrl.take(80))

        val prompt = """
            فشل تشغيل رابط بث HLS/m3u8 في المشغل. شخّص المشكلة واقترح حلولاً عملية ومختصرة بالعربية:
            - اسم القناة/المباراة: $streamTitle
            - بنية الرابط (بدون توكنات حساسة): $safeUrlHost
            - رسالة الخطأ من ExoPlayer: $errorSummary
            - هل تم ضبط Headers مخصصة؟ ${if (hasCustomHeaders) "نعم" else "لا"}
        """.trimIndent()

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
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

    suspend fun categorizePlaylistEntries(
        entries: List<ParsedM3uEntry>
    ): List<CategorizedEntryUpdate> {
        val sample = entries.take(30)
        if (sample.isEmpty()) return emptyList()

        val promptBuilder = StringBuilder()
        promptBuilder.appendLine(
            "Clean up and categorize each IPTV/football stream entry below into MATCH, SPORTS, UCL, LOCAL, or OTHER. Keep cleanTitle concise (max 45 chars)."
        )
        sample.forEachIndexed { idx, entry ->
            promptBuilder.appendLine("$idx | title=\"${entry.title}\" | group=\"${entry.groupTitle}\"")
        }

        val jsonText = runWithFallback(primaryCategorizeModel, fallbackCategorizeModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptBuilder.toString()).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) return emptyList()

        val root = JSONObject(jsonText)
        val array = root.optJSONArray("items") ?: return emptyList()
        val results = mutableListOf<CategorizedEntryUpdate>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val idx = obj.optInt("index", -1)
            val cleanTitle = obj.optString("cleanTitle").trim().take(120)
            val cat = StreamCategory.fromRaw(obj.optString("category"))
            if (idx in sample.indices && cleanTitle.isNotBlank()) {
                results.add(CategorizedEntryUpdate(idx, cleanTitle, cat))
            }
        }
        return results
    }
}

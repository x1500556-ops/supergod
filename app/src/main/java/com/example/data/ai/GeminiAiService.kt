package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiService"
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

class GeminiAiService {

    private fun buildModel(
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

    private val defaultPrimaryModel by lazy {
        buildModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are Clawdia, a fun, helpful lobster personal assistant."
        )
    }

    private val defaultFallbackModel by lazy {
        buildModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are Clawdia, a fun, helpful lobster personal assistant."
        )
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
            Log.w(TAG, "Primary Gemini model timed out; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamChat(
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String
    ): Flow<String> = flow {
        val primary = if (systemPrompt.isBlank()) {
            defaultPrimaryModel
        } else {
            buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        }
        val fallback = if (systemPrompt.isBlank()) {
            defaultFallbackModel
        } else {
            buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        }

        val chatHistory: List<Content> = history.takeLast(12).map { (role, text) ->
            val mappedRole = if (role == "assistant" || role == "model") "model" else "user"
            content(mappedRole) { text(text) }
        }

        val chunks = mutableListOf<String>()
        runWithFallback(primary = primary, fallback = fallback) { model ->
            chunks.clear()
            val chat = model.startChat(history = chatHistory)
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    chunks.add(delta)
                }
            }
        }
        // Emit accumulated chunks safely outside withTimeout scope if needed, or stream directly
        if (chunks.isEmpty()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        chunks.forEach { emit(it) }
    }
}

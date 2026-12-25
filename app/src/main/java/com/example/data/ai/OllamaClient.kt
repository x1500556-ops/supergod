package com.example.data.ai

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class OllamaModelInfo(
    val name: String,
    val sizeGb: String
)

data class OllamaProbeResult(
    val isReachable: Boolean,
    val activeUrl: String,
    val models: List<OllamaModelInfo>,
    val statusMessage: String
)

class OllamaException(message: String, cause: Throwable? = null) : IOException(message, cause)

class OllamaClient {

    private val probeHttp = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val streamHttp = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun probeAndDiscover(preferredUrl: String): OllamaProbeResult = withContext(Dispatchers.IO) {
        val candidates = buildList {
            val cleanPreferred = preferredUrl.trim().trimEnd('/')
            if (cleanPreferred.isNotEmpty()) add(cleanPreferred)
            listOf(
                "http://127.0.0.1:11434",
                "http://localhost:11434",
                "http://10.0.2.2:11434"
            ).forEach { candidate ->
                if (!contains(candidate)) add(candidate)
            }
        }

        var lastError = "No Ollama daemon detected on localhost, Termux, or host bridge."
        for (url in candidates) {
            val attempt = probeSingle(url)
            if (attempt.isReachable) {
                return@withContext attempt
            }
            lastError = attempt.statusMessage
        }

        OllamaProbeResult(
            isReachable = false,
            activeUrl = preferredUrl.trim().ifEmpty { "http://127.0.0.1:11434" },
            models = emptyList(),
            statusMessage = lastError
        )
    }

    suspend fun probeSingle(baseUrl: String): OllamaProbeResult = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext OllamaProbeResult(
                isReachable = false,
                activeUrl = cleanUrl,
                models = emptyList(),
                statusMessage = "Invalid URL '$cleanUrl'. Include http:// or https://"
            )
        }

        val request = Request.Builder()
            .url("$cleanUrl/api/tags")
            .get()
            .build()

        try {
            probeHttp.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext OllamaProbeResult(
                        isReachable = false,
                        activeUrl = cleanUrl,
                        models = emptyList(),
                        statusMessage = "Ollama HTTP ${response.code} at $cleanUrl"
                    )
                }

                val json = JSONObject(bodyText)
                val modelsArr = json.optJSONArray("models") ?: JSONArray()
                val parsed = buildList {
                    for (i in 0 until modelsArr.length()) {
                        val item = modelsArr.optJSONObject(i) ?: continue
                        val name = item.optString("name").ifBlank { continue }
                        val sizeBytes = item.optLong("size", 0L)
                        val sizeLabel = if (sizeBytes > 0L) {
                            String.format("%.1f GB", sizeBytes / (1024.0 * 1024.0 * 1024.0))
                        } else {
                            "Local"
                        }
                        add(OllamaModelInfo(name = name, sizeGb = sizeLabel))
                    }
                }

                val msg = if (parsed.isEmpty()) {
                    "Connected to $cleanUrl, but 0 models pulled. Run: ollama pull llama3.2"
                } else {
                    "Connected to $cleanUrl (${parsed.size} local model${if (parsed.size == 1) "" else "s"})"
                }

                OllamaProbeResult(
                    isReachable = true,
                    activeUrl = cleanUrl,
                    models = parsed,
                    statusMessage = msg
                )
            }
        } catch (e: Exception) {
            OllamaProbeResult(
                isReachable = false,
                activeUrl = cleanUrl,
                models = emptyList(),
                statusMessage = "Unreachable at $cleanUrl (${e.javaClass.simpleName}: ${e.localizedMessage ?: "connection refused"})"
            )
        }
    }

    fun streamChat(
        baseUrl: String,
        model: String,
        systemPrompt: String,
        history: List<Pair<String, String>>,
        userMessage: String
    ): Flow<String> = flow {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isEmpty()) {
            throw OllamaException("Ollama endpoint URL is empty. Configure it in Vault or Setup CLI.")
        }
        if (model.isBlank()) {
            throw OllamaException("No Ollama model selected. Run 'ollama pull llama3.2' and probe again.")
        }

        val messagesJson = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            history.takeLast(12).forEach { (role, text) ->
                put(JSONObject().apply {
                    put("role", role)
                    put("content", text)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userMessage)
            })
        }

        val payload = JSONObject().apply {
            put("model", model.trim())
            put("messages", messagesJson)
            put("stream", true)
        }

        val request = Request.Builder()
            .url("$cleanUrl/api/chat")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            streamHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    val parsedErr = runCatching {
                        JSONObject(errBody).optString("error").ifBlank { errBody }
                    }.getOrDefault(errBody)
                    throw OllamaException(
                        "Ollama error ${response.code}: ${parsedErr.ifBlank { response.message }}"
                    )
                }

                val source = response.body?.source()
                    ?: throw OllamaException("Ollama returned an empty stream.")

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (line.isBlank()) continue
                    val chunkJson = JSONObject(line)
                    if (chunkJson.has("error")) {
                        throw OllamaException(chunkJson.optString("error"))
                    }
                    val messageObj = chunkJson.optJSONObject("message")
                    val delta = messageObj?.optString("content").orEmpty()
                    if (delta.isNotEmpty()) {
                        emit(delta)
                    }
                    if (chunkJson.optBoolean("done", false)) {
                        break
                    }
                }
            }
        } catch (e: OllamaException) {
            throw e
        } catch (e: Exception) {
            throw OllamaException(
                "Could not reach local Ollama at $cleanUrl (${e.localizedMessage ?: "connection failed"}). Start Ollama with OLLAMA_HOST=0.0.0.0:11434 or enable Gemini fallback in Vault.",
                e
            )
        }
    }.flowOn(Dispatchers.IO)
}

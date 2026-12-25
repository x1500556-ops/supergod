package com.example.data.bridges

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class BridgeTestResult(
    val success: Boolean,
    val handleLabel: String = "",
    val detail: String,
    val discoveredChatId: String = ""
)

data class IncomingTelegramMessage(
    val updateId: Long,
    val chatId: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long
)

class ChatBridgeClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyTelegramBot(rawToken: String): BridgeTestResult = withContext(Dispatchers.IO) {
        val token = rawToken.trim()
        if (!token.contains(":")) {
            return@withContext BridgeTestResult(
                success = false,
                detail = "Telegram bot tokens use the format 123456:ABC... Create one with @BotFather."
            )
        }
        val req = Request.Builder()
            .url("https://api.telegram.org/bot$token/getMe")
            .get()
            .build()
        try {
            client.newCall(req).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (response.isSuccessful && json?.optBoolean("ok") == true) {
                    val result = json.optJSONObject("result")
                    val username = result?.optString("username").orEmpty()
                    val firstName = result?.optString("first_name").orEmpty()
                    val handle = if (username.isNotBlank()) "@$username" else firstName
                    val chatId = peekLatestTelegramChatId(token)
                    BridgeTestResult(
                        success = true,
                        handleLabel = handle,
                        discoveredChatId = chatId,
                        detail = if (chatId.isNotEmpty()) {
                            "Verified Telegram bot $handle (Chat ID $chatId detected)."
                        } else {
                            "Verified Telegram bot $handle. Message $handle on Telegram, then tap Sync Inbox."
                        }
                    )
                } else {
                    val desc = json?.optString("description").orEmpty().ifBlank { "HTTP ${response.code}" }
                    BridgeTestResult(success = false, detail = "Telegram error: $desc")
                }
            }
        } catch (e: Exception) {
            BridgeTestResult(success = false, detail = "Telegram network error: ${e.localizedMessage ?: "unreachable"}")
        }
    }

    private fun peekLatestTelegramChatId(token: String): String {
        val req = Request.Builder()
            .url("https://api.telegram.org/bot$token/getUpdates?limit=5")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("result") ?: JSONArray()
                if (arr.length() > 0) {
                    val msg = arr.getJSONObject(arr.length() - 1).optJSONObject("message")
                    msg?.optJSONObject("chat")?.optLong("id")?.toString().orEmpty()
                } else ""
            }
        }.getOrDefault("")
    }

    suspend fun fetchTelegramUpdates(rawToken: String): Result<List<IncomingTelegramMessage>> =
        withContext(Dispatchers.IO) {
            val token = rawToken.trim()
            if (token.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Telegram bot token missing."))
            }
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/getUpdates?limit=15")
                .get()
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (!resp.isSuccessful || !json.optBoolean("ok")) {
                        val desc = json.optString("description").ifBlank { "HTTP ${resp.code}" }
                        return@withContext Result.failure(IllegalStateException(desc))
                    }
                    val arr = json.optJSONArray("result") ?: JSONArray()
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val msg = item.optJSONObject("message") ?: continue
                            val text = msg.optString("text")
                            if (text.isBlank()) continue
                            val from = msg.optJSONObject("from")
                            val sender = from?.optString("first_name").orEmpty()
                                .ifBlank { from?.optString("username").orEmpty() }
                                .ifBlank { "Telegram User" }
                            add(
                                IncomingTelegramMessage(
                                    updateId = item.optLong("update_id"),
                                    chatId = msg.optJSONObject("chat")?.optLong("id")?.toString().orEmpty(),
                                    senderName = sender,
                                    text = text,
                                    timestampMs = msg.optLong("date", System.currentTimeMillis() / 1000L) * 1000L
                                )
                            )
                        }
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun sendTelegramMessage(rawToken: String, rawChatId: String, text: String): BridgeTestResult =
        withContext(Dispatchers.IO) {
            val token = rawToken.trim()
            val chatId = rawChatId.trim()
            if (token.isEmpty() || chatId.isEmpty()) {
                return@withContext BridgeTestResult(success = false, detail = "Telegram Bot Token and Chat ID required.")
            }
            val body = JSONObject().put("chat_id", chatId).put("text", text).toString()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$token/sendMessage")
                .post(body.toRequestBody(jsonMediaType))
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    if (resp.isSuccessful && json?.optBoolean("ok") == true) {
                        BridgeTestResult(success = true, detail = "Sent to Telegram chat $chatId.")
                    } else {
                        val desc = json?.optString("description").orEmpty().ifBlank { "HTTP ${resp.code}" }
                        BridgeTestResult(success = false, detail = "Telegram send failed: $desc")
                    }
                }
            } catch (e: Exception) {
                BridgeTestResult(success = false, detail = "Telegram send error: ${e.localizedMessage}")
            }
        }

    suspend fun sendDiscordWebhook(rawWebhookUrl: String, content: String): BridgeTestResult =
        withContext(Dispatchers.IO) {
            val url = rawWebhookUrl.trim()
            if (!url.startsWith("https://discord.com/api/webhooks/") &&
                !url.startsWith("https://discordapp.com/api/webhooks/")
            ) {
                return@withContext BridgeTestResult(
                    success = false,
                    detail = "Enter a valid Discord Webhook URL starting with https://discord.com/api/webhooks/."
                )
            }
            val body = JSONObject()
                .put("username", "Clawdia LobsterAI")
                .put("content", content.take(1900))
                .toString()
            val req = Request.Builder()
                .url(url)
                .post(body.toRequestBody(jsonMediaType))
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        BridgeTestResult(
                            success = true,
                            handleLabel = "Discord Webhook",
                            detail = "Delivered message to Discord (HTTP ${resp.code})."
                        )
                    } else {
                        BridgeTestResult(success = false, detail = "Discord returned HTTP ${resp.code}.")
                    }
                }
            } catch (e: Exception) {
                BridgeTestResult(success = false, detail = "Discord network error: ${e.localizedMessage}")
            }
        }

    suspend fun sendSlackWebhook(rawWebhookUrl: String, text: String): BridgeTestResult =
        withContext(Dispatchers.IO) {
            val url = rawWebhookUrl.trim()
            if (!url.startsWith("https://hooks.slack.com/")) {
                return@withContext BridgeTestResult(
                    success = false,
                    detail = "Enter a valid Slack Incoming Webhook URL starting with https://hooks.slack.com/."
                )
            }
            val body = JSONObject().put("text", text).toString()
            val req = Request.Builder()
                .url(url)
                .post(body.toRequestBody(jsonMediaType))
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        BridgeTestResult(
                            success = true,
                            handleLabel = "Slack Channel",
                            detail = "Delivered message to Slack workspace."
                        )
                    } else {
                        BridgeTestResult(success = false, detail = "Slack returned HTTP ${resp.code}.")
                    }
                }
            } catch (e: Exception) {
                BridgeTestResult(success = false, detail = "Slack network error: ${e.localizedMessage}")
            }
        }

    suspend fun verifyWhatsAppCloud(rawPhoneId: String, rawToken: String): BridgeTestResult =
        withContext(Dispatchers.IO) {
            val phoneId = rawPhoneId.trim()
            val token = rawToken.trim()
            if (phoneId.isEmpty() || token.isEmpty()) {
                return@withContext BridgeTestResult(
                    success = false,
                    detail = "Enter Phone Number ID and Cloud Token, or save a personal phone number for direct WhatsApp launch."
                )
            }
            val req = Request.Builder()
                .url("https://graph.facebook.com/v20.0/$phoneId?fields=display_phone_number,verified_name")
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()
            try {
                client.newCall(req).execute().use { resp ->
                    val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                    if (resp.isSuccessful && json != null) {
                        val number = json.optString("display_phone_number").ifBlank { phoneId }
                        val name = json.optString("verified_name").ifBlank { "WhatsApp Business" }
                        BridgeTestResult(
                            success = true,
                            handleLabel = "$name ($number)",
                            detail = "Verified WhatsApp Cloud API for $name ($number)."
                        )
                    } else {
                        val msg = json?.optJSONObject("error")?.optString("message").orEmpty().ifBlank { "HTTP ${resp.code}" }
                        BridgeTestResult(success = false, detail = "WhatsApp API error: $msg")
                    }
                }
            } catch (e: Exception) {
                BridgeTestResult(success = false, detail = "WhatsApp Cloud network error: ${e.localizedMessage}")
            }
        }

    suspend fun sendWhatsAppCloudMessage(
        rawPhoneId: String,
        rawToken: String,
        recipientDigits: String,
        text: String
    ): BridgeTestResult = withContext(Dispatchers.IO) {
        val phoneId = rawPhoneId.trim()
        val token = rawToken.trim()
        val to = recipientDigits.filter { it.isDigit() }
        if (phoneId.isEmpty() || token.isEmpty() || to.isEmpty()) {
            return@withContext BridgeTestResult(
                success = false,
                detail = "Phone ID, access token, and recipient phone digits are required."
            )
        }
        val body = JSONObject()
            .put("messaging_product", "whatsapp")
            .put("to", to)
            .put("type", "text")
            .put("text", JSONObject().put("body", text))
            .toString()
        val req = Request.Builder()
            .url("https://graph.facebook.com/v20.0/$phoneId/messages")
            .addHeader("Authorization", "Bearer $token")
            .post(body.toRequestBody(jsonMediaType))
            .build()
        try {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    BridgeTestResult(success = true, detail = "Delivered via WhatsApp Cloud API to +$to.")
                } else {
                    BridgeTestResult(success = false, detail = "WhatsApp Cloud send HTTP ${resp.code}.")
                }
            }
        } catch (e: Exception) {
            BridgeTestResult(success = false, detail = "WhatsApp send error: ${e.localizedMessage}")
        }
    }
}

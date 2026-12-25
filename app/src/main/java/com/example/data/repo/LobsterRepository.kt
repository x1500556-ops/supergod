package com.example.data.repo

import com.example.data.ai.GeminiAiService
import com.example.data.ai.LocalLobsterBrain
import com.example.data.ai.OllamaClient
import com.example.data.ai.OllamaProbeResult
import com.example.data.bridges.BridgeTestResult
import com.example.data.bridges.ChatBridgeClient
import com.example.data.local.BrainMode
import com.example.data.local.BridgeConfigEntity
import com.example.data.local.BridgePlatform
import com.example.data.local.ChatChannel
import com.example.data.local.ChatMessageEntity
import com.example.data.local.LobsterDao
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MessageRole
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

sealed interface StreamReplyEvent {
    data class Delta(val accumulated: String, val brainLabel: String) : StreamReplyEvent
    data class Completed(val fullText: String, val brainLabel: String) : StreamReplyEvent
}

class LobsterRepository(
    private val dao: LobsterDao,
    val prefs: UserPreferencesRepository,
    val ollamaClient: OllamaClient = OllamaClient(),
    private val geminiService: GeminiAiService = GeminiAiService(),
    val bridgeClient: ChatBridgeClient = ChatBridgeClient()
) {

    val messagesFlow: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val memoriesFlow: Flow<List<MemoryFactEntity>> = dao.observeMemories()
    val bridgesFlow: Flow<List<BridgeConfigEntity>> = dao.observeBridges()
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow

    suspend fun ensureSeeded() {
        val existingBridges = dao.observeBridges().first()
        if (existingBridges.isEmpty()) {
            BridgePlatform.entries.forEach { platform ->
                dao.upsertBridge(
                    BridgeConfigEntity(
                        platform = platform.name,
                        isConnected = false,
                        lastStatusMessage = when (platform) {
                            BridgePlatform.TELEGRAM -> "Add a @BotFather token to chat via Telegram."
                            BridgePlatform.DISCORD -> "Paste a Discord server webhook URL to relay messages."
                            BridgePlatform.SLACK -> "Paste a Slack Incoming Webhook URL to connect a channel."
                            BridgePlatform.WHATSAPP -> "Add a WhatsApp Cloud API token or personal phone number."
                        }
                    )
                )
            }
        }

        val existingMsgs = dao.getRecentMessages(1)
        if (existingMsgs.isEmpty()) {
            dao.insertMessage(
                ChatMessageEntity(
                    channel = ChatChannel.APP.name,
                    role = MessageRole.ASSISTANT.name,
                    senderLabel = "Clawdia",
                    content = "Snap-snap! Welcome to your private LobsterAI shell. " +
                        "All chats, memories, and bridge keys stay right here on your device.\n\n" +
                        "• Head to Setup CLI and run `lobster init` to link Ollama & your chat apps.\n" +
                        "• Tap the Mic anytime to talk hands-free.\n" +
                        "• Check Vault to switch between Local Ollama and Gemini AI Logic.",
                    brainSource = "Offline Lobster Shell",
                    deliveryStatus = "LOCAL"
                )
            )
        }
    }

    suspend fun probeOllama(preferredUrl: String): OllamaProbeResult {
        val result = ollamaClient.probeAndDiscover(preferredUrl)
        if (result.isReachable) {
            val current = prefs.settingsFlow.first()
            val pickedModel = if (result.models.isNotEmpty() &&
                result.models.none { it.name == current.ollamaModel }
            ) {
                result.models.first().name
            } else {
                current.ollamaModel
            }
            prefs.setOllamaConfig(result.activeUrl, pickedModel)
        }
        return result
    }

    fun generateReplyStream(
        userText: String,
        channel: ChatChannel
    ): Flow<StreamReplyEvent> = flow {
        val settings = prefs.settingsFlow.first()
        val memories = dao.getAllMemoriesOnce()
        val bridges = dao.observeBridges().first()

        // 1. Check local slash commands first
        val slashOutput = LocalLobsterBrain.tryHandleSlashCommand(
            input = userText,
            settings = settings,
            memories = memories,
            bridges = bridges
        )
        if (slashOutput != null) {
            emit(StreamReplyEvent.Completed(slashOutput, "Offline Lobster Shell"))
            return@flow
        }

        // 2. Build system instruction enriched with private local memories
        val memoryBlock = if (memories.isEmpty()) {
            "No custom memory facts saved yet."
        } else {
            memories.take(16).joinToString("\n") { "- ${it.factKey}: ${it.factValue}" }
        }
        val channelHint = if (channel == ChatChannel.VOICE) {
            "The user is speaking via voice; keep your response natural, concise, and easy to listen to aloud."
        } else {
            "Active channel: ${channel.displayName}."
        }
        val fullSystemPrompt = """
            ${settings.persona.systemPrompt}
            $channelHint
            Private User Memory Vault (on-device):
            $memoryBlock
        """.trimIndent()

        // 3. Gather recent local history
        val recent = dao.getRecentMessages(14)
            .reversed()
            .filter { it.role != MessageRole.SYSTEM.name }
            .map { msg ->
                val role = if (msg.role == MessageRole.USER.name) "user" else "assistant"
                role to msg.content
            }

        when (settings.brainMode) {
            BrainMode.OLLAMA_ONLY -> {
                val label = "Ollama (${settings.ollamaModel})"
                val acc = StringBuilder()
                ollamaClient.streamChat(
                    baseUrl = settings.ollamaBaseUrl,
                    model = settings.ollamaModel,
                    systemPrompt = fullSystemPrompt,
                    history = recent,
                    userMessage = userText
                ).collect { delta ->
                    acc.append(delta)
                    emit(StreamReplyEvent.Delta(acc.toString(), label))
                }
                val final = acc.toString().trim()
                if (final.isEmpty()) {
                    throw IllegalStateException("Ollama returned an empty response.")
                }
                emit(StreamReplyEvent.Completed(final, label))
            }

            BrainMode.GEMINI_CLOUD -> {
                val label = "Gemini AI Logic"
                val acc = StringBuilder()
                geminiService.streamChat(
                    systemPrompt = fullSystemPrompt,
                    history = recent,
                    userMessage = userText
                ).collect { delta ->
                    acc.append(delta)
                    emit(StreamReplyEvent.Delta(acc.toString(), label))
                }
                emit(StreamReplyEvent.Completed(acc.toString().trim(), label))
            }

            BrainMode.OLLAMA_WITH_GEMINI_FALLBACK -> {
                val probe = ollamaClient.probeSingle(settings.ollamaBaseUrl)
                if (probe.isReachable) {
                    val label = "Ollama (${settings.ollamaModel})"
                    val acc = StringBuilder()
                    ollamaClient.streamChat(
                        baseUrl = settings.ollamaBaseUrl,
                        model = settings.ollamaModel,
                        systemPrompt = fullSystemPrompt,
                        history = recent,
                        userMessage = userText
                    ).collect { delta ->
                        acc.append(delta)
                        emit(StreamReplyEvent.Delta(acc.toString(), label))
                    }
                    emit(StreamReplyEvent.Completed(acc.toString().trim(), label))
                } else {
                    val label = "Gemini AI Logic (Fallback)"
                    val acc = StringBuilder()
                    geminiService.streamChat(
                        systemPrompt = fullSystemPrompt,
                        history = recent,
                        userMessage = userText
                    ).collect { delta ->
                        acc.append(delta)
                        emit(StreamReplyEvent.Delta(acc.toString(), label))
                    }
                    emit(StreamReplyEvent.Completed(acc.toString().trim(), label))
                }
            }
        }
    }

    suspend fun saveMessage(
        channel: ChatChannel,
        role: MessageRole,
        senderLabel: String,
        content: String,
        brainSource: String,
        deliveryStatus: String = "LOCAL"
    ) {
        dao.insertMessage(
            ChatMessageEntity(
                channel = channel.name,
                role = role.name,
                senderLabel = senderLabel,
                content = content,
                brainSource = brainSource,
                deliveryStatus = deliveryStatus
            )
        )
    }

    suspend fun clearConversation() {
        dao.clearMessages()
        ensureSeeded()
    }

    suspend fun addMemory(key: String, value: String, category: String = "PERSONAL") {
        if (key.isBlank() || value.isBlank()) return
        dao.insertMemory(
            MemoryFactEntity(
                factKey = key.trim(),
                factValue = value.trim(),
                category = category
            )
        )
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

    suspend fun clearAllMemories() = dao.clearMemories()

    suspend fun configureAndTestBridge(
        platform: BridgePlatform,
        endpointOrToken: String,
        secondaryTarget: String
    ): BridgeTestResult {
        val result = when (platform) {
            BridgePlatform.TELEGRAM -> bridgeClient.verifyTelegramBot(endpointOrToken)
            BridgePlatform.DISCORD -> bridgeClient.sendDiscordWebhook(
                endpointOrToken,
                "🦞 Clawdia (LobsterAI) connected! Local-first bridge is ready."
            )
            BridgePlatform.SLACK -> bridgeClient.sendSlackWebhook(
                endpointOrToken,
                "🦞 Clawdia (LobsterAI) connected! Local-first bridge is ready."
            )
            BridgePlatform.WHATSAPP -> {
                if (endpointOrToken.isNotBlank() && secondaryTarget.isNotBlank() && !endpointOrToken.startsWith("+")) {
                    bridgeClient.verifyWhatsAppCloud(endpointOrToken, secondaryTarget)
                } else {
                    val digits = endpointOrToken.filter { it.isDigit() || it == '+' }
                    if (digits.length >= 7) {
                        BridgeTestResult(
                            success = true,
                            handleLabel = digits,
                            detail = "Saved personal WhatsApp number $digits for one-tap WhatsApp messaging."
                        )
                    } else {
                        BridgeTestResult(
                            success = false,
                            detail = "Enter a valid phone number (e.g. +18085550199) or Cloud Phone ID + Token."
                        )
                    }
                }
            }
        }

        val resolvedSecondary = if (platform == BridgePlatform.TELEGRAM &&
            secondaryTarget.isBlank() &&
            result.discoveredChatId.isNotEmpty()
        ) {
            result.discoveredChatId
        } else {
            secondaryTarget.trim()
        }

        dao.upsertBridge(
            BridgeConfigEntity(
                platform = platform.name,
                isConnected = result.success,
                endpointOrToken = endpointOrToken.trim(),
                secondaryTarget = resolvedSecondary,
                handleLabel = result.handleLabel,
                lastVerifiedAt = if (result.success) System.currentTimeMillis() else 0L,
                lastStatusMessage = result.detail
            )
        )
        return result
    }

    suspend fun disconnectBridge(platform: BridgePlatform) {
        dao.upsertBridge(
            BridgeConfigEntity(
                platform = platform.name,
                isConnected = false,
                endpointOrToken = "",
                secondaryTarget = "",
                handleLabel = "",
                lastVerifiedAt = 0L,
                lastStatusMessage = "Disconnected by user"
            )
        )
    }

    suspend fun syncTelegramInbox(): BridgeTestResult {
        val tg = dao.getBridge(BridgePlatform.TELEGRAM.name)
            ?: return BridgeTestResult(false, detail = "Configure Telegram first.")
        if (tg.endpointOrToken.isBlank()) {
            return BridgeTestResult(false, detail = "Telegram Bot Token is empty.")
        }
        val updatesResult = bridgeClient.fetchTelegramUpdates(tg.endpointOrToken)
        return updatesResult.fold(
            onSuccess = { items ->
                val existing = dao.getRecentMessages(50)
                var imported = 0
                var latestChatId = tg.secondaryTarget
                items.forEach { msg ->
                    if (msg.chatId.isNotBlank()) latestChatId = msg.chatId
                    val alreadySaved = existing.any {
                        it.channel == ChatChannel.TELEGRAM.name &&
                            it.content == msg.text &&
                            it.senderLabel == msg.senderName
                    }
                    if (!alreadySaved) {
                        dao.insertMessage(
                            ChatMessageEntity(
                                channel = ChatChannel.TELEGRAM.name,
                                role = MessageRole.USER.name,
                                senderLabel = msg.senderName,
                                content = msg.text,
                                brainSource = "Telegram Inbox",
                                deliveryStatus = "RECEIVED",
                                timestamp = msg.timestampMs
                            )
                        )
                        imported++
                    }
                }
                if (latestChatId != tg.secondaryTarget) {
                    dao.upsertBridge(tg.copy(secondaryTarget = latestChatId))
                }
                BridgeTestResult(
                    success = true,
                    detail = if (imported > 0) {
                        "Pulled $imported new Telegram message${if (imported == 1) "" else "s"} into your unified thread!"
                    } else {
                        "Telegram inbox is up to date (${items.size} recent update${if (items.size == 1) "" else "s"} checked)."
                    }
                )
            },
            onFailure = { err ->
                BridgeTestResult(false, detail = "Telegram sync failed: ${err.localizedMessage}")
            }
        )
    }

    suspend fun relayToBridge(platform: BridgePlatform, text: String): BridgeTestResult {
        val cfg = dao.getBridge(platform.name)
            ?: return BridgeTestResult(false, detail = "${platform.displayName} is not configured.")
        if (!cfg.isConnected || cfg.endpointOrToken.isBlank()) {
            return BridgeTestResult(false, detail = "Connect ${platform.displayName} in Chat Apps first.")
        }
        return when (platform) {
            BridgePlatform.TELEGRAM -> bridgeClient.sendTelegramMessage(
                cfg.endpointOrToken,
                cfg.secondaryTarget,
                text
            )
            BridgePlatform.DISCORD -> bridgeClient.sendDiscordWebhook(cfg.endpointOrToken, text)
            BridgePlatform.SLACK -> bridgeClient.sendSlackWebhook(cfg.endpointOrToken, text)
            BridgePlatform.WHATSAPP -> {
                if (!cfg.endpointOrToken.startsWith("+") && cfg.secondaryTarget.isNotBlank()) {
                    bridgeClient.sendWhatsAppCloudMessage(
                        rawPhoneId = cfg.endpointOrToken,
                        rawToken = cfg.secondaryTarget,
                        recipientDigits = cfg.endpointOrToken,
                        text = text
                    )
                } else {
                    BridgeTestResult(
                        success = true,
                        detail = "WHATSAPP_DEEPLINK:${cfg.endpointOrToken}"
                    )
                }
            }
        }
    }

    fun buildCompanionBootstrapScript(settings: UserSettings): String = """
        #!/usr/bin/env bash
        # LobsterAI Local Gateway & Guided Account Bridge Setup
        # Works on macOS, Linux, WSL2, or Android Termux
        set -euo pipefail

        echo "🦞 Clawdia Local Gateway Setup"
        echo "1) Checking Ollama..."
        if ! command -v ollama >/dev/null 2>&1; then
          echo "Install Ollama from https://ollama.com (or 'pkg install ollama' in Termux)"
          exit 1
        fi

        echo "2) Starting Ollama bound for your phone on LAN..."
        export OLLAMA_HOST=0.0.0.0:11434
        nohup ollama serve >/tmp/lobster-ollama.log 2>&1 &
        sleep 2
        ollama pull ${settings.ollamaModel}

        echo "3) Optional Telegram / Discord / Slack Bridge Env:"
        read -rp "Telegram Bot Token (@BotFather, blank to skip): " TG_TOKEN
        read -rp "Discord Webhook URL (blank to skip): " DC_HOOK
        read -rp "Slack Webhook URL (blank to skip): " SL_HOOK

        mkdir -p ~/.lobsterai
        cat > ~/.lobsterai/bridges.env <<EOF
        OLLAMA_BASE_URL=http://127.0.0.1:11434
        OLLAMA_MODEL=${settings.ollamaModel}
        TELEGRAM_BOT_TOKEN=${'$'}TG_TOKEN
        DISCORD_WEBHOOK_URL=${'$'}DC_HOOK
        SLACK_WEBHOOK_URL=${'$'}SL_HOOK
        EOF

        echo "✅ Saved to ~/.lobsterai/bridges.env"
        echo "📱 On your Android or iPhone, point LobsterAI to this machine's LAN IP on port 11434!"
    """.trimIndent()
}

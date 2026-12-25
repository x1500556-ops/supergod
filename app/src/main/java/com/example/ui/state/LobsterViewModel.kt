package com.example.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.OllamaModelInfo
import com.example.data.local.BrainMode
import com.example.data.local.BridgeConfigEntity
import com.example.data.local.BridgePlatform
import com.example.data.local.ChatChannel
import com.example.data.local.ChatMessageEntity
import com.example.data.local.LobsterDatabase
import com.example.data.local.LobsterPersona
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MessageRole
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserSettings
import com.example.data.repo.LobsterRepository
import com.example.data.repo.StreamReplyEvent
import com.example.data.voice.VoiceEngine
import com.example.data.voice.VoiceUiState
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "LobsterViewModel"

data class CliLine(
    val id: Long = System.nanoTime(),
    val isCommand: Boolean,
    val text: String,
    val isSuccess: Boolean = false,
    val isError: Boolean = false
)

enum class GuidedWizardStage(val stepNumber: Int, val title: String) {
    IDLE(0, "Ready"),
    BRAIN_OLLAMA(1, "Local Brain (Ollama)"),
    CHAT_BRIDGES(2, "Chat Apps (WA/TG/DC/SL)"),
    PERSONA_VOICE(3, "Lobster Voice & Style"),
    CROSS_DEVICE(4, "Android & iPhone Ready")
}

data class LobsterUiState(
    val settings: UserSettings = UserSettings(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val memories: List<MemoryFactEntity> = emptyList(),
    val bridges: List<BridgeConfigEntity> = emptyList(),
    val selectedChannel: ChatChannel = ChatChannel.ALL,
    val composerChannel: ChatChannel = ChatChannel.APP,
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val activeBrainLabel: String = "",
    val aiError: String? = null,
    val isProbingOllama: Boolean = false,
    val ollamaReachable: Boolean = false,
    val ollamaStatusMessage: String = "Tap Probe Local Node to scan 127.0.0.1:11434 or LAN.",
    val discoveredOllamaModels: List<OllamaModelInfo> = emptyList(),
    val testingBridgePlatform: BridgePlatform? = null,
    val bridgeBannerMessage: String? = null,
    val wizardStage: GuidedWizardStage = GuidedWizardStage.IDLE,
    val cliLines: List<CliLine> = listOf(
        CliLine(
            isCommand = false,
            text = "🦞 Claw CLI v1.0 — Type `lobster init` (or tap the button below) for guided setup."
        )
    )
)

sealed interface UiEffect {
    data class ShowMessage(val message: String) : UiEffect
    data class CopyText(val label: String, val text: String) : UiEffect
    data class OpenUrl(val url: String) : UiEffect
}

class LobsterViewModel(application: Application) : AndroidViewModel(application) {

    private val database = LobsterDatabase.getInstance(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val repository = LobsterRepository(database.lobsterDao(), prefsRepo)
    private val voiceEngine = VoiceEngine(application)

    private val _uiState = MutableStateFlow(LobsterUiState())
    val uiState: StateFlow<LobsterUiState> = _uiState.asStateFlow()

    val voiceState: StateFlow<VoiceUiState> = voiceEngine.state

    private val _effects = MutableSharedFlow<UiEffect>()
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            // Perform a quiet initial local Ollama probe so local status is accurate right away
            val initialProbe = repository.probeOllama("http://127.0.0.1:11434")
            _uiState.update {
                it.copy(
                    ollamaReachable = initialProbe.isReachable,
                    ollamaStatusMessage = initialProbe.statusMessage,
                    discoveredOllamaModels = initialProbe.models
                )
            }
        }

        viewModelScope.launch {
            combine(
                repository.settingsFlow,
                repository.messagesFlow,
                repository.memoriesFlow,
                repository.bridgesFlow
            ) { settings, messages, memories, bridges ->
                Tuple4(settings, messages, memories, bridges)
            }.collect { (settings, messages, memories, bridges) ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        messages = messages,
                        memories = memories,
                        bridges = bridges
                    )
                }
            }
        }
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun selectChannelFilter(channel: ChatChannel) {
        _uiState.update {
            val nextComposer = if (channel == ChatChannel.ALL) it.composerChannel else channel
            it.copy(selectedChannel = channel, composerChannel = nextComposer)
        }
    }

    fun selectComposerChannel(channel: ChatChannel) {
        if (channel == ChatChannel.ALL) return
        _uiState.update { it.copy(composerChannel = channel) }
    }

    fun clearAiError() {
        _uiState.update { it.copy(aiError = null) }
    }

    fun clearBridgeBanner() {
        _uiState.update { it.copy(bridgeBannerMessage = null) }
    }

    fun sendChatMessage(rawText: String, channelOverride: ChatChannel? = null) {
        val text = rawText.trim()
        if (text.isEmpty() || _uiState.value.isGenerating) return

        val channel = channelOverride ?: _uiState.value.composerChannel
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    streamingText = "",
                    aiError = null,
                    activeBrainLabel = it.settings.brainMode.label
                )
            }

            repository.saveMessage(
                channel = channel,
                role = MessageRole.USER,
                senderLabel = "You",
                content = text,
                brainSource = channel.displayName
            )

            try {
                var finalReply = ""
                var finalBrain = ""
                repository.generateReplyStream(text, channel).collect { event ->
                    when (event) {
                        is StreamReplyEvent.Delta -> {
                            _uiState.update {
                                it.copy(
                                    streamingText = event.accumulated,
                                    activeBrainLabel = event.brainLabel
                                )
                            }
                        }
                        is StreamReplyEvent.Completed -> {
                            finalReply = event.fullText
                            finalBrain = event.brainLabel
                        }
                    }
                }

                if (finalReply.isNotBlank()) {
                    repository.saveMessage(
                        channel = channel,
                        role = MessageRole.ASSISTANT,
                        senderLabel = "Clawdia",
                        content = finalReply,
                        brainSource = finalBrain
                    )
                    if (_uiState.value.settings.autoSpeakVoice || channel == ChatChannel.VOICE) {
                        voiceEngine.speak(finalReply)
                    }
                } else {
                    _uiState.update { it.copy(aiError = "Assistant returned an empty response.") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation error", e)
                val msg = e.localizedMessage ?: "Failed to generate reply."
                _uiState.update { it.copy(aiError = msg) }
            } finally {
                _uiState.update { it.copy(isGenerating = false, streamingText = "") }
            }
        }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        _uiState.update { it.copy(isGenerating = false, streamingText = "") }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearConversation()
            _effects.emit(UiEffect.ShowMessage("Local chat shell cleared."))
        }
    }

    // Voice Controls
    fun startVoiceListening(autoSend: Boolean = true) {
        voiceEngine.startListening { spoken ->
            if (autoSend) {
                sendChatMessage(spoken, channelOverride = ChatChannel.VOICE)
            }
        }
    }

    fun stopVoiceListening() = voiceEngine.stopListening()

    fun speakOutLoud(text: String) = voiceEngine.speak(text)

    fun stopSpeaking() = voiceEngine.stopSpeaking()

    fun clearVoiceError() = voiceEngine.clearError()

    // Ollama & Brain Config
    fun probeOllama(customUrl: String? = null) {
        viewModelScope.launch {
            val targetUrl = customUrl ?: _uiState.value.settings.ollamaBaseUrl
            _uiState.update { it.copy(isProbingOllama = true) }
            val result = repository.probeOllama(targetUrl)
            _uiState.update {
                it.copy(
                    isProbingOllama = false,
                    ollamaReachable = result.isReachable,
                    ollamaStatusMessage = result.statusMessage,
                    discoveredOllamaModels = result.models
                )
            }
            _effects.emit(UiEffect.ShowMessage(result.statusMessage))
        }
    }

    fun saveOllamaConfig(url: String, model: String) {
        viewModelScope.launch {
            repository.prefs.setOllamaConfig(url, model)
            probeOllama(url)
        }
    }

    fun setBrainMode(mode: BrainMode) {
        viewModelScope.launch {
            repository.prefs.setBrainMode(mode)
            _effects.emit(UiEffect.ShowMessage("Brain switched to ${mode.label}"))
        }
    }

    fun setPersona(persona: LobsterPersona) {
        viewModelScope.launch {
            repository.prefs.setPersona(persona)
        }
    }

    fun setAutoSpeakVoice(enabled: Boolean) {
        viewModelScope.launch { repository.prefs.setAutoSpeakVoice(enabled) }
    }

    fun setAlwaysOnReady(enabled: Boolean) {
        viewModelScope.launch { repository.prefs.setAlwaysOnReady(enabled) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.prefs.setThemeMode(mode) }
    }

    // Local Memory Vault
    fun addMemory(key: String, value: String, category: String = "PERSONAL") {
        viewModelScope.launch {
            repository.addMemory(key, value, category)
            _effects.emit(UiEffect.ShowMessage("Saved '$key' to private on-device vault."))
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            repository.clearAllMemories()
            _effects.emit(UiEffect.ShowMessage("Local memory vault wiped."))
        }
    }

    // Chat Bridges
    fun configureAndTestBridge(
        platform: BridgePlatform,
        endpointOrToken: String,
        secondaryTarget: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(testingBridgePlatform = platform, bridgeBannerMessage = null) }
            val result = repository.configureAndTestBridge(platform, endpointOrToken, secondaryTarget)
            _uiState.update {
                it.copy(
                    testingBridgePlatform = null,
                    bridgeBannerMessage = result.detail
                )
            }
            _effects.emit(UiEffect.ShowMessage(result.detail))
        }
    }

    fun disconnectBridge(platform: BridgePlatform) {
        viewModelScope.launch {
            repository.disconnectBridge(platform)
            _effects.emit(UiEffect.ShowMessage("${platform.displayName} disconnected."))
        }
    }

    fun syncTelegramInbox() {
        viewModelScope.launch {
            _uiState.update { it.copy(testingBridgePlatform = BridgePlatform.TELEGRAM) }
            val res = repository.syncTelegramInbox()
            _uiState.update {
                it.copy(testingBridgePlatform = null, bridgeBannerMessage = res.detail)
            }
            _effects.emit(UiEffect.ShowMessage(res.detail))
        }
    }

    fun relayMessageToBridge(platform: BridgePlatform, text: String) {
        viewModelScope.launch {
            val res = repository.relayToBridge(platform, text)
            if (res.success && res.detail.startsWith("WHATSAPP_DEEPLINK:")) {
                val phone = res.detail.removePrefix("WHATSAPP_DEEPLINK:").filter { it.isDigit() }
                val encoded = java.net.URLEncoder.encode(text, "UTF-8")
                _effects.emit(UiEffect.OpenUrl("https://wa.me/$phone?text=$encoded"))
            } else {
                _effects.emit(UiEffect.ShowMessage(res.detail))
            }
        }
    }

    fun copyCompanionBootstrapScript() {
        viewModelScope.launch {
            val script = repository.buildCompanionBootstrapScript(_uiState.value.settings)
            _effects.emit(UiEffect.CopyText("lobster-onboard.sh", script))
        }
    }

    // Guided Setup Interactive CLI
    fun runCliCommand(rawInput: String) {
        val cmd = rawInput.trim()
        if (cmd.isEmpty()) return

        appendCliLine(CliLine(isCommand = true, text = "$ $cmd"))

        viewModelScope.launch {
            val lower = cmd.lowercase()
            val stage = _uiState.value.wizardStage

            // Wizard step shortcuts
            if (lower == "lobster init" || lower == "claw init" || lower == "init") {
                startGuidedWizard()
                return@launch
            }

            if (lower == "next" && stage != GuidedWizardStage.IDLE) {
                advanceWizardStage()
                return@launch
            }

            if (lower == "clear") {
                _uiState.update { it.copy(cliLines = emptyList()) }
                return@launch
            }

            if (lower == "help") {
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        text = """
                        Available Guided Commands:
                        • lobster init          — Start 4-step interactive account & local AI setup
                        • ollama probe          — Scan localhost / Termux / emulator host for Ollama
                        • ollama url <http://..>— Point to your Mac/PC/Termux Ollama IP
                        • ollama model <name>   — Set local model (e.g. llama3.2, qwen2.5)
                        • brain <ollama|hybrid|gemini> — Switch reasoning engine
                        • connect telegram <token>     — Verify & bind Telegram Bot
                        • connect discord <webhook>    — Test & bind Discord Webhook
                        • connect slack <webhook>      — Test & bind Slack Webhook
                        • connect whatsapp <+phone>    — Save personal WhatsApp handoff
                        • memory add <key>=<value>     — Save private on-device fact
                        • ios-voice             — Show iPhone Siri Shortcut + voice bridge guide
                        • export-script         — Copy bash/Termux companion script
                        • next                  — Advance guided wizard step
                        """.trimIndent()
                    )
                )
                return@launch
            }

            if (lower == "status") {
                val s = _uiState.value.settings
                val connected = _uiState.value.bridges.count { it.isConnected }
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = true,
                        text = "Brain: ${s.brainMode.label} | Ollama: ${s.ollamaBaseUrl} (${s.ollamaModel}) | Bridges: $connected/4 | Memories: ${_uiState.value.memories.size}"
                    )
                )
                return@launch
            }

            if (lower == "ollama probe" || lower == "probe") {
                appendCliLine(CliLine(isCommand = false, text = "Probing local Ollama nodes..."))
                val res = repository.probeOllama(_uiState.value.settings.ollamaBaseUrl)
                _uiState.update {
                    it.copy(
                        ollamaReachable = res.isReachable,
                        ollamaStatusMessage = res.statusMessage,
                        discoveredOllamaModels = res.models
                    )
                }
                val modelList = if (res.models.isEmpty()) "" else "\nModels: " + res.models.joinToString(", ") { it.name }
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = res.isReachable,
                        isError = !res.isReachable,
                        text = "${res.statusMessage}$modelList"
                    )
                )
                return@launch
            }

            if (lower.startsWith("ollama url ")) {
                val newUrl = cmd.substringAfter("ollama url ").trim()
                repository.prefs.setOllamaConfig(newUrl, _uiState.value.settings.ollamaModel)
                appendCliLine(CliLine(isCommand = false, text = "Saved Ollama URL: $newUrl. Probing..."))
                val res = repository.probeOllama(newUrl)
                _uiState.update {
                    it.copy(
                        ollamaReachable = res.isReachable,
                        ollamaStatusMessage = res.statusMessage,
                        discoveredOllamaModels = res.models
                    )
                }
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = res.isReachable,
                        isError = !res.isReachable,
                        text = res.statusMessage
                    )
                )
                return@launch
            }

            if (lower.startsWith("ollama model ")) {
                val model = cmd.substringAfter("ollama model ").trim()
                repository.prefs.setOllamaConfig(_uiState.value.settings.ollamaBaseUrl, model)
                appendCliLine(CliLine(isCommand = false, isSuccess = true, text = "Selected local model: $model"))
                return@launch
            }

            if (lower.startsWith("brain ")) {
                val arg = lower.removePrefix("brain ").trim()
                val target = when (arg) {
                    "ollama", "local" -> BrainMode.OLLAMA_ONLY
                    "hybrid", "auto" -> BrainMode.OLLAMA_WITH_GEMINI_FALLBACK
                    "gemini", "cloud" -> BrainMode.GEMINI_CLOUD
                    else -> null
                }
                if (target == null) {
                    appendCliLine(CliLine(isCommand = false, isError = true, text = "Use: brain ollama | hybrid | gemini"))
                } else {
                    repository.prefs.setBrainMode(target)
                    appendCliLine(CliLine(isCommand = false, isSuccess = true, text = "Brain set to ${target.label}"))
                }
                return@launch
            }

            if (lower.startsWith("connect telegram ") || lower.startsWith("tg ")) {
                val token = cmd.substringAfter(" ").trim().removePrefix("telegram ").trim()
                appendCliLine(CliLine(isCommand = false, text = "Verifying Telegram bot with api.telegram.org..."))
                val res = repository.configureAndTestBridge(BridgePlatform.TELEGRAM, token, "")
                appendCliLine(CliLine(isCommand = false, isSuccess = res.success, isError = !res.success, text = res.detail))
                return@launch
            }

            if (lower.startsWith("connect discord ") || lower.startsWith("dc ")) {
                val hook = cmd.substringAfter(" ").trim().removePrefix("discord ").trim()
                appendCliLine(CliLine(isCommand = false, text = "Testing Discord webhook..."))
                val res = repository.configureAndTestBridge(BridgePlatform.DISCORD, hook, "")
                appendCliLine(CliLine(isCommand = false, isSuccess = res.success, isError = !res.success, text = res.detail))
                return@launch
            }

            if (lower.startsWith("connect slack ") || lower.startsWith("sl ")) {
                val hook = cmd.substringAfter(" ").trim().removePrefix("slack ").trim()
                appendCliLine(CliLine(isCommand = false, text = "Testing Slack webhook..."))
                val res = repository.configureAndTestBridge(BridgePlatform.SLACK, hook, "")
                appendCliLine(CliLine(isCommand = false, isSuccess = res.success, isError = !res.success, text = res.detail))
                return@launch
            }

            if (lower.startsWith("connect whatsapp ") || lower.startsWith("wa ")) {
                val phone = cmd.substringAfter(" ").trim().removePrefix("whatsapp ").trim()
                val res = repository.configureAndTestBridge(BridgePlatform.WHATSAPP, phone, "")
                appendCliLine(CliLine(isCommand = false, isSuccess = res.success, isError = !res.success, text = res.detail))
                return@launch
            }

            if (lower.startsWith("memory add ")) {
                val pair = cmd.substringAfter("memory add ").trim()
                val key = pair.substringBefore("=").trim()
                val value = pair.substringAfter("=", "").trim()
                if (key.isBlank() || value.isBlank()) {
                    appendCliLine(CliLine(isCommand = false, isError = true, text = "Format: memory add role=Founder in Honolulu"))
                } else {
                    repository.addMemory(key, value)
                    appendCliLine(CliLine(isCommand = false, isSuccess = true, text = "Saved local fact: $key = $value"))
                }
                return@launch
            }

            if (lower == "memory list") {
                val mems = _uiState.value.memories
                val text = if (mems.isEmpty()) "Vault is empty." else mems.joinToString("\n") { "• ${it.factKey}: ${it.factValue}" }
                appendCliLine(CliLine(isCommand = false, text = text))
                return@launch
            }

            if (lower == "ios-voice" || lower == "ios") {
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = true,
                        text = """
                        📱 Talking on iPhone & Android:
                        • Android: Use the Mic button right in Claw Chat (native SpeechRecognizer + TTS).
                        • iPhone (Siri Shortcut -> Your Local Brain):
                          1. Run Ollama on your Mac/PC with OLLAMA_HOST=0.0.0.0:11434
                          2. In Apple Shortcuts: 'Dictate Text' -> 'Get Contents of URL'
                             POST http://<YOUR_LAN_OR_TAILSCALE_IP>:11434/api/generate
                             JSON: {"model":"${_uiState.value.settings.ollamaModel}","prompt":"[Dictated Text]","stream":false}
                          3. 'Get Dictionary Value (response)' -> 'Speak Text'!
                        """.trimIndent()
                    )
                )
                return@launch
            }

            if (lower == "export-script") {
                copyCompanionBootstrapScript()
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = true,
                        text = "Copied `lobster-onboard.sh` to clipboard! Run it on Mac/Linux/Termux to start your local gateway."
                    )
                )
                return@launch
            }

            if (stage == GuidedWizardStage.PERSONA_VOICE && lower in listOf("1", "2", "3")) {
                val picked = when (lower) {
                    "1" -> LobsterPersona.SNAPPY_LOBSTER
                    "2" -> LobsterPersona.DEEP_SEA_SCHOLAR
                    else -> LobsterPersona.CHILL_REEF
                }
                repository.prefs.setPersona(picked)
                appendCliLine(CliLine(isCommand = false, isSuccess = true, text = "Persona set to ${picked.title}. Type `next` to finish."))
                return@launch
            }

            appendCliLine(
                CliLine(
                    isCommand = false,
                    isError = true,
                    text = "Unknown command '$cmd'. Type `help` or `lobster init`."
                )
            )
        }
    }

    private suspend fun startGuidedWizard() {
        _uiState.update { it.copy(wizardStage = GuidedWizardStage.BRAIN_OLLAMA) }
        appendCliLine(
            CliLine(
                isCommand = false,
                text = "[Step 1/4] 🦞 Scanning for local Ollama node..."
            )
        )
        val probe = repository.probeOllama(_uiState.value.settings.ollamaBaseUrl)
        _uiState.update {
            it.copy(
                ollamaReachable = probe.isReachable,
                ollamaStatusMessage = probe.statusMessage,
                discoveredOllamaModels = probe.models
            )
        }
        appendCliLine(
            CliLine(
                isCommand = false,
                isSuccess = probe.isReachable,
                text = if (probe.isReachable) {
                    "${probe.statusMessage}\nType `next` to connect your chat apps, or `ollama model <name>`."
                } else {
                    "Ollama not detected yet on localhost/10.0.2.2.\nTip: Run `ollama url http://<YOUR_PC_IP>:11434`, `brain hybrid` (uses Gemini fallback when away), or `next` to continue."
                }
            )
        )
    }

    private suspend fun advanceWizardStage() {
        when (_uiState.value.wizardStage) {
            GuidedWizardStage.BRAIN_OLLAMA -> {
                _uiState.update { it.copy(wizardStage = GuidedWizardStage.CHAT_BRIDGES) }
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        text = """
                        [Step 2/4] 💬 Connect your daily chat apps (or type `next` to skip):
                        • Telegram: `connect telegram <BOT_TOKEN>`
                        • Discord:  `connect discord <WEBHOOK_URL>`
                        • Slack:    `connect slack <WEBHOOK_URL>`
                        • WhatsApp: `connect whatsapp <+PHONE>`
                        """.trimIndent()
                    )
                )
            }
            GuidedWizardStage.CHAT_BRIDGES -> {
                _uiState.update { it.copy(wizardStage = GuidedWizardStage.PERSONA_VOICE) }
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        text = """
                        [Step 3/4] 🎭 Pick your lobster personality (type 1, 2, or 3, then `next`):
                        1. Clawdia (Snappy Lobster — quirky & sharp)
                        2. Baron Molt (Deep-Sea Analyst — technical & calm)
                        3. Shelly (Chill Reef Buddy — conversational & voice-friendly)
                        """.trimIndent()
                    )
                )
            }
            GuidedWizardStage.PERSONA_VOICE -> {
                _uiState.update { it.copy(wizardStage = GuidedWizardStage.CROSS_DEVICE) }
                repository.prefs.setSetupCompleted(true)
                appendCliLine(
                    CliLine(
                        isCommand = false,
                        isSuccess = true,
                        text = "[Step 4/4] ✅ Setup complete! Your lobster is always on and private. Run `ios-voice` for iPhone Siri setup or tap Claw Chat to begin."
                    )
                )
            }
            GuidedWizardStage.CROSS_DEVICE, GuidedWizardStage.IDLE -> {
                _uiState.update { it.copy(wizardStage = GuidedWizardStage.IDLE) }
            }
        }
    }

    private fun appendCliLine(line: CliLine) {
        _uiState.update { state ->
            state.copy(cliLines = (state.cliLines + line).takeLast(80))
        }
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}

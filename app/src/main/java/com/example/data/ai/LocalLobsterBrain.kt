package com.example.data.ai

import com.example.data.local.BridgeConfigEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.UserSettings

object LocalLobsterBrain {

    fun tryHandleSlashCommand(
        input: String,
        settings: UserSettings,
        memories: List<MemoryFactEntity>,
        bridges: List<BridgeConfigEntity>
    ): String? {
        val trimmed = input.trim()
        if (!trimmed.startsWith("/")) return null
        val cmd = trimmed.lowercase().substringBefore(" ")

        return when (cmd) {
            "/help" -> """
                *Snap-snap!* Local Shell Commands:
                • /status — Brain, Ollama node, & bridge telemetry
                • /memory — View facts stored on your device
                • /bridges — Check WhatsApp, Telegram, Discord, Slack status
                • /voice — Android & iPhone voice bridge instructions
                • /setup — Open the Guided Setup CLI (`lobster init`)
            """.trimIndent()

            "/status" -> {
                val connectedCount = bridges.count { it.isConnected }
                """
                Claw Status: ALWAYS READY
                • Brain Mode: ${settings.brainMode.label}
                • Ollama Node: ${settings.ollamaBaseUrl} (Model: ${settings.ollamaModel})
                • Persona: ${settings.persona.title}
                • Local Memory Facts: ${memories.size} stored privately in Room SQLite
                • Chat Bridges Connected: $connectedCount / 4
                """.trimIndent()
            }

            "/memory" -> {
                if (memories.isEmpty()) {
                    "Your local shell memory vault is empty. Head to Vault or type `/remember key = value` via Setup CLI to teach me something privately!"
                } else {
                    val lines = memories.take(8).joinToString("\n") { "• ${it.factKey}: ${it.factValue}" }
                    "Local On-Device Memory (${memories.size} facts):\n$lines"
                }
            }

            "/bridges" -> {
                val lines = if (bridges.isEmpty()) {
                    "No chat bridges configured yet."
                } else {
                    bridges.joinToString("\n") { b ->
                        val state = if (b.isConnected) "ONLINE (${b.handleLabel.ifBlank { "Ready" }})" else "Setup needed"
                        "• ${b.platform}: $state"
                    }
                }
                "Bridge Roster:\n$lines\n\nOpen the Chat Apps tab to connect WhatsApp, Telegram, Discord, or Slack."
            }

            "/voice" -> """
                Voice Mode Ready (Android + iPhone):
                • On this Android phone: Tap the Mic button right next to the chat bar for live SpeechRecognizer dictation + optional Text-to-Speech lobster replies.
                • On iPhone: Open Setup CLI and run `ios-voice` to copy the Siri Shortcut -> local Ollama/Gateway webhook flow!
            """.trimIndent()

            else -> null
        }
    }

    fun buildOfflineFallbackNotice(ollamaUrl: String, errorDetail: String): String =
        "Claws paused: local Ollama node at $ollamaUrl isn't responding yet ($errorDetail).\n\n" +
            "Quick fixes:\n" +
            "1. On your computer or Termux, run:\n" +
            "   OLLAMA_HOST=0.0.0.0:11434 ollama serve\n" +
            "2. Open Vault -> Probe Local Node (or enter your Mac/PC LAN IP).\n" +
            "3. Or switch Brain Mode to 'Local First + Gemini Fallback' in Vault to use Firebase AI Logic when away from your local node."
}

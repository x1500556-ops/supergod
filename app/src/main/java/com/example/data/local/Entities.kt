package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ChatChannel(val displayName: String, val tag: String) {
    ALL("All Channels", "ALL"),
    APP("Shell Chat", "APP"),
    WHATSAPP("WhatsApp", "WA"),
    TELEGRAM("Telegram", "TG"),
    DISCORD("Discord", "DC"),
    SLACK("Slack", "SL"),
    VOICE("Voice", "MIC")
}

enum class MessageRole {
    USER,
    ASSISTANT,
    SYSTEM
}

enum class BrainSource(val label: String) {
    OLLAMA_LOCAL("Ollama Local"),
    GEMINI_CLOUD("Gemini AI Logic"),
    LOCAL_SHELL("Offline Lobster Shell")
}

enum class BridgePlatform(val displayName: String, val shortCode: String) {
    WHATSAPP("WhatsApp", "WA"),
    TELEGRAM("Telegram", "TG"),
    DISCORD("Discord", "DC"),
    SLACK("Slack", "SL")
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channel: String,
    val role: String,
    val senderLabel: String,
    val content: String,
    val brainSource: String,
    val deliveryStatus: String = "LOCAL",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val factKey: String,
    val factValue: String,
    val category: String = "PERSONAL",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bridge_configs")
data class BridgeConfigEntity(
    @PrimaryKey val platform: String,
    val isConnected: Boolean = false,
    val endpointOrToken: String = "",
    val secondaryTarget: String = "",
    val handleLabel: String = "",
    val lastVerifiedAt: Long = 0L,
    val lastStatusMessage: String = "Not configured yet"
)

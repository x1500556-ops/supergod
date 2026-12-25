package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lobsterDataStore: DataStore<Preferences> by preferencesDataStore(name = "lobster_prefs")

enum class BrainMode(val label: String, val subtitle: String) {
    OLLAMA_ONLY(
        label = "Local Ollama Only",
        subtitle = "100% on-device / LAN reasoning. Zero external cloud calls."
    ),
    OLLAMA_WITH_GEMINI_FALLBACK(
        label = "Local First + Gemini Fallback",
        subtitle = "Uses local Ollama first; falls back to Firebase Gemini if offline from LAN."
    ),
    GEMINI_CLOUD(
        label = "Gemini AI Logic",
        subtitle = "Streaming Firebase AI Logic (gemini-4-hydrogen) with zero API key."
    )
}

enum class LobsterPersona(val title: String, val tagline: String, val systemPrompt: String) {
    SNAPPY_LOBSTER(
        title = "Clawdia (Snappy Lobster)",
        tagline = "Quirky, sharp-clawed, privacy-obsessed reef sidekick.",
        systemPrompt = "You are Clawdia, a fun, quirky, razor-sharp personal AI lobster assistant living inside the user's own devices. Keep replies concise, genuinely helpful, and sprinkle light ocean/lobster wit (like snapping onto tasks, guarding the shell, keeping data local) without getting annoying or vague. Never invent facts, tool outputs, or credentials."
    ),
    DEEP_SEA_SCHOLAR(
        title = "Baron Molt (Deep-Sea Analyst)",
        tagline = "Methodical, technical, calm under abyssal pressure.",
        systemPrompt = "You are Baron Molt, a thoughtful, technically precise lobster assistant running on the user's personal hardware. Provide structured, clear answers with a subtle dry crustacean charm. Never fabricate network results or secrets."
    ),
    CHILL_REEF(
        title = "Shelly (Chill Reef Buddy)",
        tagline = "Warm, conversational, ready for voice & daily chats.",
        systemPrompt = "You are Shelly, a warm, upbeat, conversational lobster friend across WhatsApp, Telegram, Discord, Slack, and voice. Speak naturally like a real person texting or talking—short sentences, helpful energy, light lobster flair."
    )
}

data class UserSettings(
    val brainMode: BrainMode = BrainMode.OLLAMA_ONLY,
    val ollamaBaseUrl: String = "http://127.0.0.1:11434",
    val ollamaModel: String = "llama3.2",
    val persona: LobsterPersona = LobsterPersona.SNAPPY_LOBSTER,
    val autoSpeakVoice: Boolean = false,
    val alwaysOnReady: Boolean = true,
    val setupCompleted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.REEF_DARK
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val BRAIN_MODE = stringPreferencesKey("brain_mode")
        val OLLAMA_URL = stringPreferencesKey("ollama_url")
        val OLLAMA_MODEL = stringPreferencesKey("ollama_model")
        val PERSONA = stringPreferencesKey("persona")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_voice")
        val ALWAYS_ON = booleanPreferencesKey("always_on_ready")
        val SETUP_DONE = booleanPreferencesKey("setup_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.lobsterDataStore.data.map { prefs ->
        UserSettings(
            brainMode = runCatching {
                BrainMode.valueOf(prefs[Keys.BRAIN_MODE] ?: BrainMode.OLLAMA_ONLY.name)
            }.getOrDefault(BrainMode.OLLAMA_ONLY),
            ollamaBaseUrl = prefs[Keys.OLLAMA_URL] ?: "http://127.0.0.1:11434",
            ollamaModel = prefs[Keys.OLLAMA_MODEL] ?: "llama3.2",
            persona = runCatching {
                LobsterPersona.valueOf(prefs[Keys.PERSONA] ?: LobsterPersona.SNAPPY_LOBSTER.name)
            }.getOrDefault(LobsterPersona.SNAPPY_LOBSTER),
            autoSpeakVoice = prefs[Keys.AUTO_SPEAK] ?: false,
            alwaysOnReady = prefs[Keys.ALWAYS_ON] ?: true,
            setupCompleted = prefs[Keys.SETUP_DONE] ?: false,
            themeMode = runCatching {
                AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.REEF_DARK.name)
            }.getOrDefault(AppThemeMode.REEF_DARK)
        )
    }

    suspend fun setBrainMode(mode: BrainMode) {
        context.lobsterDataStore.edit { it[Keys.BRAIN_MODE] = mode.name }
    }

    suspend fun setOllamaConfig(baseUrl: String, model: String) {
        context.lobsterDataStore.edit {
            it[Keys.OLLAMA_URL] = baseUrl.trim().trimEnd('/')
            it[Keys.OLLAMA_MODEL] = model.trim()
        }
    }

    suspend fun setPersona(persona: LobsterPersona) {
        context.lobsterDataStore.edit { it[Keys.PERSONA] = persona.name }
    }

    suspend fun setAutoSpeakVoice(enabled: Boolean) {
        context.lobsterDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setAlwaysOnReady(enabled: Boolean) {
        context.lobsterDataStore.edit { it[Keys.ALWAYS_ON] = enabled }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.lobsterDataStore.edit { it[Keys.SETUP_DONE] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.lobsterDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}

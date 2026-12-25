package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.PhoneIphone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BridgeConfigEntity
import com.example.data.local.BridgePlatform
import com.example.ui.state.LobsterUiState
import com.example.ui.theme.DiscordIndigo
import com.example.ui.theme.LocalLobsterColors
import com.example.ui.theme.SlackRose
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.WhatsAppGreen

@Composable
fun BridgesScreen(
    uiState: LobsterUiState,
    onConfigureBridge: (BridgePlatform, String, String) -> Unit,
    onDisconnectBridge: (BridgePlatform) -> Unit,
    onSyncTelegramInbox: () -> Unit,
    onSendTestPing: (BridgePlatform, String) -> Unit,
    onOpenSetupCli: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLobsterColors.current
    var editingPlatform by remember { mutableStateOf<BridgePlatform?>(null) }

    val connectedCount = uiState.bridges.count { it.isConnected }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chat App Bridges",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Message Clawdia directly from WhatsApp, Telegram, Discord, or Slack like talking to a real friend.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (connectedCount > 0) ext.mintContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "$connectedCount / 4 LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (connectedCount > 0) ext.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenSetupCli,
                        modifier = Modifier.testTag("bridges_guided_cli_button")
                    ) {
                        Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Prefer terminal? Run `lobster init`")
                    }
                }
            }
        }

        if (uiState.bridgeBannerMessage != null) {
            item {
                Surface(
                    color = ext.cyanContainer,
                    border = BorderStroke(1.dp, ext.cyan),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.bridgeBannerMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        items(BridgePlatform.entries, key = { it.name }) { platform ->
            val config = uiState.bridges.firstOrNull { it.platform == platform.name }
                ?: BridgeConfigEntity(platform = platform.name)
            val isTesting = uiState.testingBridgePlatform == platform

            BridgeCard(
                platform = platform,
                config = config,
                isTesting = isTesting,
                onConnectClick = { editingPlatform = platform },
                onSyncTelegram = onSyncTelegramInbox,
                onSendTestPing = {
                    onSendTestPing(
                        platform,
                        "🦞 Snap-snap! Live test ping from your private LobsterAI app."
                    )
                },
                onDisconnect = { onDisconnectBridge(platform) }
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneIphone,
                            contentDescription = null,
                            tint = ext.cyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Cross-Device Voice (Android + iPhone)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Android: Tap the Mic button in Claw Chat for native SpeechRecognizer + Text-to-Speech.\n" +
                            "• iPhone: Use Apple Shortcuts 'Dictate Text' -> POST to your local Ollama /api/generate endpoint -> 'Speak Text'. Run `ios-voice` in Setup CLI for the exact shortcut payload.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    editingPlatform?.let { platform ->
        val existing = uiState.bridges.firstOrNull { it.platform == platform.name }
        BridgeConfigDialog(
            platform = platform,
            initialEndpoint = existing?.endpointOrToken.orEmpty(),
            initialSecondary = existing?.secondaryTarget.orEmpty(),
            onDismiss = { editingPlatform = null },
            onSaveAndTest = { endpoint, secondary ->
                editingPlatform = null
                onConfigureBridge(platform, endpoint, secondary)
            }
        )
    }
}

@Composable
private fun BridgeCard(
    platform: BridgePlatform,
    config: BridgeConfigEntity,
    isTesting: Boolean,
    onConnectClick: () -> Unit,
    onSyncTelegram: () -> Unit,
    onSendTestPing: () -> Unit,
    onDisconnect: () -> Unit
) {
    val ext = LocalLobsterColors.current
    val brandColor = when (platform) {
        BridgePlatform.WHATSAPP -> WhatsAppGreen
        BridgePlatform.TELEGRAM -> TelegramBlue
        BridgePlatform.DISCORD -> DiscordIndigo
        BridgePlatform.SLACK -> SlackRose
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (config.isConnected) brandColor.copy(alpha = 0.6f) else ext.cardBorder
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bridge_card_${platform.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(brandColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = platform.shortCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = brandColor
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = platform.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (config.isConnected) {
                            config.handleLabel.ifBlank { "Connected" }
                        } else {
                            "Not connected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (config.isConnected) ext.mint else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Surface(
                        color = if (config.isConnected) ext.mintContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (config.isConnected) "ACTIVE" else "SETUP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (config.isConnected) ext.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = config.lastStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onConnectClick,
                    modifier = Modifier.testTag("configure_${platform.name.lowercase()}_button")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (config.isConnected) "Edit" else "Connect")
                }

                if (config.isConnected && platform == BridgePlatform.TELEGRAM) {
                    OutlinedButton(onClick = onSyncTelegram) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync")
                    }
                }

                if (config.isConnected) {
                    OutlinedButton(onClick = onSendTestPing) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ping")
                    }
                    OutlinedButton(onClick = onDisconnect) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = "Disconnect", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeConfigDialog(
    platform: BridgePlatform,
    initialEndpoint: String,
    initialSecondary: String,
    onDismiss: () -> Unit,
    onSaveAndTest: (String, String) -> Unit
) {
    var field1 by remember { mutableStateOf(initialEndpoint) }
    var field2 by remember { mutableStateOf(initialSecondary) }

    val (guide, label1, label2) = when (platform) {
        BridgePlatform.TELEGRAM -> Triple(
            "1. Open @BotFather on Telegram -> /newbot.\n2. Paste the Bot Token below.\n3. Optionally add your Chat ID (auto-detected after you message the bot).",
            "Telegram Bot Token (123456:ABC...)",
            "Chat ID (optional, auto-detected)"
        )
        BridgePlatform.DISCORD -> Triple(
            "In Discord: Server Settings -> Integrations -> Webhooks -> New Webhook -> Copy Webhook URL.",
            "Discord Webhook URL",
            ""
        )
        BridgePlatform.SLACK -> Triple(
            "In Slack: Apps -> Incoming Webhooks -> Add to Slack -> Copy Webhook URL.",
            "Slack Incoming Webhook URL",
            ""
        )
        BridgePlatform.WHATSAPP -> Triple(
            "Enter a personal phone number (e.g. +18085550199) for direct WhatsApp launch, OR enter Meta Cloud Phone Number ID + Access Token.",
            "Phone (+1...) or Cloud Phone ID",
            "Cloud API Token (blank for personal)"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect ${platform.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = guide,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = field1,
                    onValueChange = { field1 = it },
                    label = { Text(label1) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (label2.isNotEmpty()) {
                    OutlinedTextField(
                        value = field2,
                        onValueChange = { field2 = it },
                        label = { Text(label2) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveAndTest(field1, field2) }) {
                Text("Verify & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

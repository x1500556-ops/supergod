package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.BrainMode
import com.example.data.local.ChatChannel
import com.example.data.voice.VoiceUiState
import com.example.ui.theme.DiscordIndigo
import com.example.ui.theme.GeminiViolet
import com.example.ui.theme.LobsterCoral
import com.example.ui.theme.LocalLobsterColors
import com.example.ui.theme.SlackRose
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TideCyan
import com.example.ui.theme.WhatsAppGreen

@Composable
fun channelAccentColor(channel: ChatChannel): Color = when (channel) {
    ChatChannel.ALL -> MaterialTheme.colorScheme.primary
    ChatChannel.APP -> LobsterCoral
    ChatChannel.WHATSAPP -> WhatsAppGreen
    ChatChannel.TELEGRAM -> TelegramBlue
    ChatChannel.DISCORD -> DiscordIndigo
    ChatChannel.SLACK -> SlackRose
    ChatChannel.VOICE -> TideCyan
}

@Composable
fun LobsterMascotAvatar(
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_lobster_mascot_1798237343846)
    } else {
        null
    }
    AsyncImage(
        model = R.drawable.img_lobster_mascot_1798237343846,
        contentDescription = "Clawdia the Lobster AI Mascot",
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
    )
}

@Composable
fun LobsterStatusHeader(
    brainMode: BrainMode,
    ollamaReachable: Boolean,
    ollamaModel: String,
    alwaysOnReady: Boolean,
    isSpeaking: Boolean,
    onStopSpeaking: () -> Unit,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLobsterColors.current
    val pulseTransition = rememberInfiniteTransition(label = "ready_pulse")
    val dotScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_scale"
    )

    val (statusLabel, statusColor) = when {
        brainMode == BrainMode.GEMINI_CLOUD -> "Gemini AI Logic" to GeminiViolet
        ollamaReachable -> "Local · $ollamaModel" to ext.mint
        brainMode == BrainMode.OLLAMA_WITH_GEMINI_FALLBACK -> "Hybrid Ready" to ext.cyan
        else -> "Local Shell (Ollama Offline)" to ext.amber
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LobsterMascotAvatar(sizeDp = 46)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Clawdia",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (alwaysOnReady) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = ext.mintContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .scale(dotScale)
                                        .clip(CircleShape)
                                        .background(ext.mint)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "ALWAYS ON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mint
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isSpeaking) {
                IconButton(
                    onClick = onStopSpeaking,
                    modifier = Modifier.testTag("stop_tts_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = "Stop speaking",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onOpenSetup,
                modifier = Modifier.testTag("header_setup_cli_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Terminal,
                    contentDescription = "Open Guided Setup CLI",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChannelChipStrip(
    selectedChannel: ChatChannel,
    onSelectChannel: (ChatChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChatChannel.entries.forEach { channel ->
            val selected = channel == selectedChannel
            val accent = channelAccentColor(channel)
            FilterChip(
                selected = selected,
                onClick = { onSelectChannel(channel) },
                label = {
                    Text(
                        text = channel.displayName,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.18f),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = accent
                ),
                modifier = Modifier.testTag("channel_chip_${channel.name.lowercase()}")
            )
        }
    }
}

@Composable
fun VoiceListeningBanner(
    voiceState: VoiceUiState,
    onStopListening: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLobsterColors.current
    AnimatedVisibility(visible = voiceState.isListening || voiceState.lastError != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = if (voiceState.isListening) ext.cyanContainer else MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (voiceState.isListening) ext.cyan else MaterialTheme.colorScheme.error
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (voiceState.isListening) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    tint = if (voiceState.isListening) ext.cyan else MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (voiceState.isListening) {
                            voiceState.partialTranscript.ifBlank { "Listening... speak naturally to Clawdia" }
                        } else {
                            voiceState.lastError.orEmpty()
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (voiceState.isListening) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.25f + (voiceState.rmsLevel * 0.75f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ext.cyan)
                        )
                    }
                }
                if (voiceState.isListening) {
                    IconButton(onClick = onStopListening) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "Stop listening",
                            tint = ext.cyan
                        )
                    }
                }
            }
        }
    }
}

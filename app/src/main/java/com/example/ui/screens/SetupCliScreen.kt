package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.state.CliLine
import com.example.ui.state.GuidedWizardStage
import com.example.ui.state.LobsterUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLobsterColors

@Composable
fun SetupCliScreen(
    uiState: LobsterUiState,
    onRunCommand: (String) -> Unit,
    onCopyCompanionScript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLobsterColors.current
    var commandInput by rememberSaveable { mutableStateOf("") }
    val cliListState = rememberLazyListState()

    val previewBanner = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_reef_banner_1798237345049)
    } else {
        null
    }

    LaunchedEffect(uiState.cliLines.size) {
        if (uiState.cliLines.isNotEmpty()) {
            cliListState.animateScrollToItem(uiState.cliLines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Banner + Guided Setup Actions
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_reef_banner_1798237345049,
                        contentDescription = "LobsterAI Deep Reef Command Banner",
                        placeholder = previewBanner,
                        error = previewBanner,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 5.5f)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    )
                    Surface(
                        color = Color(0xCC0B0E14),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Guided Setup CLI · ${uiState.wizardStage.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.mint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 4-step indicator bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            GuidedWizardStage.BRAIN_OLLAMA to "1. Brain",
                            GuidedWizardStage.CHAT_BRIDGES to "2. Apps",
                            GuidedWizardStage.PERSONA_VOICE to "3. Voice",
                            GuidedWizardStage.CROSS_DEVICE to "4. Ready"
                        ).forEach { (stage, label) ->
                            val active = uiState.wizardStage.stepNumber >= stage.stepNumber &&
                                uiState.wizardStage != GuidedWizardStage.IDLE
                            Surface(
                                color = if (active) ext.mintContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) ext.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onRunCommand("lobster init") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("run_lobster_init_button")
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run `lobster init`")
                        }
                        OutlinedButton(
                            onClick = onCopyCompanionScript,
                            modifier = Modifier.testTag("copy_onboard_script_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy .sh")
                        }
                    }
                }
            }
        }

        // Quick command chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "ollama probe",
                "next",
                "ios-voice",
                "status",
                "export-script",
                "help",
                "clear"
            ).forEach { quickCmd ->
                AssistChip(
                    onClick = { onRunCommand(quickCmd) },
                    label = {
                        Text(
                            text = quickCmd,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        // Terminal output viewport
        Surface(
            color = ext.terminalBg,
            border = BorderStroke(1.dp, ext.cardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = cliListState,
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.cliLines, key = { it.id }) { line ->
                    CliTerminalRow(line = line)
                }
            }
        }

        // Terminal command input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = {
                    Text(
                        text = "$ lobster init  (or connect telegram <token>)",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cli_command_input")
            )
            Button(
                onClick = {
                    if (commandInput.isNotBlank()) {
                        val toRun = commandInput
                        commandInput = ""
                        onRunCommand(toRun)
                    }
                },
                modifier = Modifier
                    .height(52.dp)
                    .testTag("cli_run_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Execute command")
            }
        }
    }
}

@Composable
private fun CliTerminalRow(line: CliLine) {
    val ext = LocalLobsterColors.current
    val textColor = when {
        line.isCommand -> Color.White
        line.isError -> MaterialTheme.colorScheme.error
        line.isSuccess -> ext.mint
        else -> Color(0xFFCBD5E1)
    }
    Text(
        text = line.text,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = if (line.isCommand) FontWeight.Bold else FontWeight.Normal,
        style = MaterialTheme.typography.bodySmall,
        color = textColor
    )
}

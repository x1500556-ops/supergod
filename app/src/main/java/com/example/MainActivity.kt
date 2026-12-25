package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.configureAppCheck
import com.example.ui.screens.BridgesScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.SetupCliScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.state.LobsterViewModel
import com.example.ui.state.UiEffect
import com.example.ui.theme.LobsterTheme

const val ROUTE_CHAT = "chat"
const val ROUTE_BRIDGES = "bridges"
const val ROUTE_SETUP_CLI = "setup_cli"
const val ROUTE_VAULT = "vault"

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(ROUTE_CHAT, "Claw Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    NavTab(ROUTE_BRIDGES, "Chat Apps", Icons.Filled.Forum, Icons.Outlined.Forum),
    NavTab(ROUTE_SETUP_CLI, "Setup CLI", Icons.Filled.Terminal, Icons.Outlined.Terminal),
    NavTab(ROUTE_VAULT, "Vault", Icons.Filled.Shield, Icons.Outlined.Shield)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            LobsterAppShell()
        }
    }
}

@Composable
fun LobsterAppShell(
    viewModel: LobsterViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is UiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is UiEffect.CopyText -> {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(effect.label, effect.text))
                    snackbarHostState.showSnackbar("Copied ${effect.label} to clipboard!")
                }
                is UiEffect.OpenUrl -> {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)))
                    }.onFailure {
                        snackbarHostState.showSnackbar("Could not open ${effect.url}")
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_CHAT

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LobsterTheme(themeMode = uiState.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NAV_TABS.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_CHAT,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 880.dp)
                        ) {
                            composable(ROUTE_CHAT) {
                                ChatScreen(
                                    uiState = uiState,
                                    voiceState = voiceState,
                                    onSelectChannel = viewModel::selectChannelFilter,
                                    onSendMessage = { text -> viewModel.sendChatMessage(text) },
                                    onCancelGeneration = viewModel::cancelGeneration,
                                    onStartVoice = { viewModel.startVoiceListening(autoSend = true) },
                                    onStopVoice = viewModel::stopVoiceListening,
                                    onSpeakText = viewModel::speakOutLoud,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onRelayToBridge = viewModel::relayMessageToBridge,
                                    onProbeOllama = { viewModel.probeOllama() },
                                    onSwitchBrainMode = viewModel::setBrainMode,
                                    onClearError = viewModel::clearAiError,
                                    onClearChat = viewModel::clearChatHistory,
                                    onOpenSetupCli = { navigateTo(ROUTE_SETUP_CLI) }
                                )
                            }

                            composable(ROUTE_BRIDGES) {
                                BridgesScreen(
                                    uiState = uiState,
                                    onConfigureBridge = viewModel::configureAndTestBridge,
                                    onDisconnectBridge = viewModel::disconnectBridge,
                                    onSyncTelegramInbox = viewModel::syncTelegramInbox,
                                    onSendTestPing = viewModel::relayMessageToBridge,
                                    onOpenSetupCli = { navigateTo(ROUTE_SETUP_CLI) }
                                )
                            }

                            composable(ROUTE_SETUP_CLI) {
                                SetupCliScreen(
                                    uiState = uiState,
                                    onRunCommand = viewModel::runCliCommand,
                                    onCopyCompanionScript = viewModel::copyCompanionBootstrapScript
                                )
                            }

                            composable(ROUTE_VAULT) {
                                VaultScreen(
                                    uiState = uiState,
                                    onSelectBrainMode = viewModel::setBrainMode,
                                    onSaveOllamaConfig = viewModel::saveOllamaConfig,
                                    onProbeOllama = viewModel::probeOllama,
                                    onSelectPersona = viewModel::setPersona,
                                    onToggleAutoSpeak = viewModel::setAutoSpeakVoice,
                                    onToggleAlwaysOn = viewModel::setAlwaysOnReady,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onAddMemory = viewModel::addMemory,
                                    onDeleteMemory = viewModel::deleteMemory,
                                    onClearAllMemories = viewModel::clearAllMemories
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

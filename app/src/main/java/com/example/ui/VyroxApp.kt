package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HistoryDrawerContent
import com.example.ui.components.VyroxLogoMark
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.VyroxThemeTokens
import com.example.viewmodel.VyroxTab
import com.example.viewmodel.VyroxViewModel
import kotlinx.coroutines.launch

private data class NavDestination(
  val tab: VyroxTab,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val VyroxDestinations = listOf(
  NavDestination(VyroxTab.CHAT, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
  NavDestination(VyroxTab.TOOLS, Icons.Filled.Build, Icons.Outlined.Build, "nav_tools"),
  NavDestination(VyroxTab.NOTES, Icons.Filled.Description, Icons.Outlined.Description, "nav_notes"),
  NavDestination(VyroxTab.MODELS, Icons.Filled.Hub, Icons.Outlined.Hub, "nav_models"),
)

@Composable
fun VyroxApp(viewModel: VyroxViewModel) {
  val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
  val conversations by viewModel.conversations.collectAsStateWithLifecycle()
  val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
  val conversationSearch by viewModel.conversationSearchQuery.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
  val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
  val composerText by viewModel.composerText.collectAsStateWithLifecycle()
  val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
  val providers by viewModel.providers.collectAsStateWithLifecycle()
  val selectedProviderId by viewModel.selectedProviderId.collectAsStateWithLifecycle()
  val backendUrlInput by viewModel.backendUrlInput.collectAsStateWithLifecycle()
  val selectedModelName by viewModel.selectedModelName.collectAsStateWithLifecycle()
  val backendTokenInput by viewModel.backendTokenInput.collectAsStateWithLifecycle()
  val healthCheckResult by viewModel.healthCheckResult.collectAsStateWithLifecycle()
  val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
  val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
  val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
  val ttsError by viewModel.ttsError.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  val notes by viewModel.notes.collectAsStateWithLifecycle()
  val noteSearch by viewModel.noteSearchQuery.collectAsStateWithLifecycle()
  val fileReport by viewModel.fileReport.collectAsStateWithLifecycle()
  val isAnalyzingFile by viewModel.isAnalyzingFile.collectAsStateWithLifecycle()
  val fileAnalysisError by viewModel.fileAnalysisError.collectAsStateWithLifecycle()

  val activeProvider = remember(providers, selectedProviderId) {
    providers.firstOrNull { it.id == selectedProviderId } ?: providers.first()
  }

  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val ext = VyroxThemeTokens.colors

  LaunchedEffect(snackbarMessage) {
    snackbarMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  LaunchedEffect(ttsError) {
    ttsError?.let { err ->
      snackbarHostState.showSnackbar(err)
      viewModel.clearTtsError()
    }
  }

  // Handle back navigation smoothly across tabs and drawer
  BackHandler(enabled = drawerState.isOpen) {
    scope.launch { drawerState.close() }
  }
  BackHandler(enabled = !drawerState.isOpen && activeTab != VyroxTab.CHAT) {
    viewModel.selectTab(VyroxTab.CHAT)
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 840.dp

    val mainContent: @Composable (Boolean) -> Unit = { showMenuButton ->
      when (activeTab) {
        VyroxTab.CHAT -> ChatScreen(
          messages = messages,
          streamingState = streamingState,
          isGenerating = isGenerating,
          composerText = composerText,
          languageMode = languageMode,
          activeProvider = activeProvider,
          isOnline = isOnline,
          speakingMessageId = speakingMessageId,
          showMenuButton = showMenuButton,
          onOpenMenu = { scope.launch { drawerState.open() } },
          onNewChat = { viewModel.startNewChat() },
          onOpenModels = { viewModel.selectTab(VyroxTab.MODELS) },
          onComposerChange = viewModel::updateComposerText,
          onSend = { viewModel.sendMessage() },
          onSendPrompt = { prompt, lang ->
            viewModel.selectLanguageMode(lang)
            viewModel.sendMessage(prompt)
          },
          onStopGeneration = viewModel::stopGeneration,
          onRegenerate = viewModel::regenerateLastResponse,
          onSelectLanguage = viewModel::selectLanguageMode,
          onSpeakMessage = viewModel::speakMessage,
          onSaveMessageToNote = viewModel::saveMessageToNotes,
          onNotify = viewModel::notifyMessage,
        )

        VyroxTab.TOOLS -> ToolsScreen(
          fileReport = fileReport,
          isAnalyzingFile = isAnalyzingFile,
          fileAnalysisError = fileAnalysisError,
          isSpeechAvailable = viewModel.voiceController.isSpeechRecognitionAvailable,
          isOnline = isOnline,
          onPickFile = viewModel::analyzeFile,
          onClearFile = viewModel::clearFileReport,
          onSendPromptToChat = viewModel::appendPromptAndOpenChat,
          onSaveTextToNotes = { title, body, category ->
            viewModel.saveNote(title = title, content = body, category = category)
          },
          onTestTts = {
            viewModel.speakMessage(
              "tts_tool_test",
              "VYROX AI on-device speech engine is ready. Namaste!",
            )
          },
          onOpenModels = { viewModel.selectTab(VyroxTab.MODELS) },
        )

        VyroxTab.NOTES -> NotesScreen(
          notes = notes,
          searchQuery = noteSearch,
          onSearchChange = viewModel::updateNoteSearch,
          onSaveNote = { id, title, content, category ->
            viewModel.saveNote(id = id, title = title, content = content, category = category)
          },
          onTogglePin = viewModel::togglePinNote,
          onDeleteNote = viewModel::deleteNote,
          onSendNoteToChat = viewModel::appendPromptAndOpenChat,
          onNotify = viewModel::notifyMessage,
        )

        VyroxTab.MODELS -> ModelsScreen(
          providers = providers,
          selectedProviderId = selectedProviderId,
          backendUrlInput = backendUrlInput,
          selectedModelName = selectedModelName,
          backendTokenInput = backendTokenInput,
          healthCheckResult = healthCheckResult,
          isCheckingHealth = isCheckingHealth,
          isOnline = isOnline,
          transformerConfig = viewModel.transformerConfig,
          onSelectProvider = viewModel::selectProvider,
          onSaveBackendConfig = viewModel::saveBackendConfig,
          onSaveAndCheckHealth = viewModel::saveAndCheckBackend,
        )
      }
    }

    if (isExpanded) {
      // Adaptive Tablet/Desktop layout: NavigationRail + persistent History sidebar on Chat + Content
      Row(modifier = Modifier.fillMaxSize()) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.background,
          modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
          Spacer(modifier = Modifier.height(10.dp))
          VyroxLogoMark(size = 36.dp, invert = true)
          Spacer(modifier = Modifier.height(18.dp))
          VyroxDestinations.forEach { dest ->
            val selected = activeTab == dest.tab
            NavigationRailItem(
              selected = selected,
              onClick = { viewModel.selectTab(dest.tab) },
              icon = {
                Icon(
                  imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                  contentDescription = dest.tab.label,
                )
              },
              label = { Text(dest.tab.label, style = MaterialTheme.typography.labelSmall) },
              colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary,
                unselectedIconColor = ext.mutedText,
                unselectedTextColor = ext.mutedText,
              ),
              modifier = Modifier.testTag(dest.testTag),
            )
          }
        }
        VerticalDivider(color = ext.borderLight)
        if (activeTab == VyroxTab.CHAT) {
          HistoryDrawerContent(
            conversations = conversations,
            activeConversationId = activeConversationId,
            searchQuery = conversationSearch,
            isOnline = isOnline,
            onSearchChange = viewModel::updateConversationSearch,
            onNewChat = viewModel::startNewChat,
            onSelectConversation = viewModel::openConversation,
            onRenameConversation = viewModel::renameConversation,
            onDeleteConversation = viewModel::deleteConversation,
          )
        }
        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          modifier = Modifier.weight(1f),
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            mainContent(false)
          }
        }
      }
    } else {
      // Compact Mobile layout: Modal History Drawer + Bottom Navigation Bar
      ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = activeTab == VyroxTab.CHAT,
        drawerContent = {
          HistoryDrawerContent(
            conversations = conversations,
            activeConversationId = activeConversationId,
            searchQuery = conversationSearch,
            isOnline = isOnline,
            onSearchChange = viewModel::updateConversationSearch,
            onNewChat = viewModel::startNewChat,
            onSelectConversation = viewModel::openConversation,
            onRenameConversation = viewModel::renameConversation,
            onDeleteConversation = viewModel::deleteConversation,
            onCloseDrawer = { scope.launch { drawerState.close() } },
          )
        },
      ) {
        Scaffold(
          containerColor = MaterialTheme.colorScheme.background,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          bottomBar = {
            Box {
              HorizontalDivider(color = ext.borderLight, thickness = 1.dp)
              NavigationBar(
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets.navigationBars,
              ) {
                VyroxDestinations.forEach { dest ->
                  val selected = activeTab == dest.tab
                  NavigationBarItem(
                    selected = selected,
                    onClick = { viewModel.selectTab(dest.tab) },
                    icon = {
                      Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.tab.label,
                      )
                    },
                    label = { Text(dest.tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                      selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                      selectedTextColor = MaterialTheme.colorScheme.primary,
                      indicatorColor = MaterialTheme.colorScheme.primary,
                      unselectedIconColor = ext.mutedText,
                      unselectedTextColor = ext.mutedText,
                    ),
                    modifier = Modifier.testTag(dest.testTag),
                  )
                }
              }
            }
          },
        ) { innerPadding ->
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            mainContent(true)
          }
        }
      }
    }
  }
}

package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiLanguageMode
import com.example.data.ai.AiProviderDescriptor
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.ChatMessageInput
import com.example.data.ai.HealthCheckResult
import com.example.data.ai.VyroxTransformerConfig
import com.example.data.local.ConversationSummary
import com.example.data.local.LocalRepository
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.VyroxDatabase
import com.example.data.local.VyroxPreferences
import com.example.data.system.ConnectivityMonitor
import com.example.data.system.FileAnalysisReport
import com.example.data.system.LocalFileAnalyzer
import com.example.data.system.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class VyroxTab(val label: String) {
  CHAT("Chat"),
  TOOLS("Tools"),
  NOTES("Notes"),
  MODELS("Models"),
}

data class StreamingMessageState(
  val conversationId: String,
  val messageId: String,
  val partialText: String,
  val providerLabel: String,
  val isSamplePreview: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VyroxViewModel(
  application: Application,
  val localRepository: LocalRepository,
  val preferences: VyroxPreferences,
  val connectivityMonitor: ConnectivityMonitor,
  val voiceController: VoiceController,
  val fileAnalyzer: LocalFileAnalyzer,
) : AndroidViewModel(application) {

  val aiRepository = AiRepository(
    preferences = preferences,
    isOnlineProvider = { connectivityMonitor.refresh() },
  )

  private val _activeTab = MutableStateFlow(VyroxTab.CHAT)
  val activeTab: StateFlow<VyroxTab> = _activeTab.asStateFlow()

  private val _activeConversationId = MutableStateFlow<String?>(null)
  val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

  private val _conversationSearchQuery = MutableStateFlow("")
  val conversationSearchQuery: StateFlow<String> = _conversationSearchQuery.asStateFlow()

  val conversations: StateFlow<List<ConversationSummary>> = _conversationSearchQuery
    .flatMapLatest { q -> localRepository.observeConversations(q) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val messages: StateFlow<List<MessageEntity>> = _activeConversationId
    .flatMapLatest { id ->
      if (id == null) flowOf(emptyList()) else localRepository.observeMessages(id)
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _noteSearchQuery = MutableStateFlow("")
  val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

  val notes: StateFlow<List<NoteEntity>> = _noteSearchQuery
    .flatMapLatest { q -> localRepository.observeNotes(q) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _composerText = MutableStateFlow("")
  val composerText: StateFlow<String> = _composerText.asStateFlow()

  private val _languageMode = MutableStateFlow(AiLanguageMode.fromCode(preferences.languageMode))
  val languageMode: StateFlow<AiLanguageMode> = _languageMode.asStateFlow()

  private val _providers = MutableStateFlow(aiRepository.getProviders().map { it.descriptor })
  val providers: StateFlow<List<AiProviderDescriptor>> = _providers.asStateFlow()

  private val _selectedProviderId = MutableStateFlow(preferences.selectedProviderId)
  val selectedProviderId: StateFlow<String> = _selectedProviderId.asStateFlow()

  private val _backendUrlInput = MutableStateFlow(preferences.backendBaseUrl)
  val backendUrlInput: StateFlow<String> = _backendUrlInput.asStateFlow()

  private val _selectedModelName = MutableStateFlow(preferences.selectedModelName)
  val selectedModelName: StateFlow<String> = _selectedModelName.asStateFlow()

  private val _backendTokenInput = MutableStateFlow(preferences.backendAppToken)
  val backendTokenInput: StateFlow<String> = _backendTokenInput.asStateFlow()

  private val _isGenerating = MutableStateFlow(false)
  val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

  private val _streamingState = MutableStateFlow<StreamingMessageState?>(null)
  val streamingState: StateFlow<StreamingMessageState?> = _streamingState.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  private val _healthCheckResult = MutableStateFlow<HealthCheckResult?>(null)
  val healthCheckResult: StateFlow<HealthCheckResult?> = _healthCheckResult.asStateFlow()

  private val _isCheckingHealth = MutableStateFlow(false)
  val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth.asStateFlow()

  private val _fileReport = MutableStateFlow<FileAnalysisReport?>(null)
  val fileReport: StateFlow<FileAnalysisReport?> = _fileReport.asStateFlow()

  private val _fileAnalysisError = MutableStateFlow<String?>(null)
  val fileAnalysisError: StateFlow<String?> = _fileAnalysisError.asStateFlow()

  private val _isAnalyzingFile = MutableStateFlow(false)
  val isAnalyzingFile: StateFlow<Boolean> = _isAnalyzingFile.asStateFlow()

  val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnline
  val speakingMessageId: StateFlow<String?> = voiceController.speakingMessageId
  val ttsError: StateFlow<String?> = voiceController.ttsError
  val transformerConfig: VyroxTransformerConfig = aiRepository.getVyroxTransformerConfig()

  private var activeGenerationJob: Job? = null

  init {
    connectivityMonitor.start()
    refreshProviders()
  }

  override fun onCleared() {
    activeGenerationJob?.cancel()
    connectivityMonitor.stop()
    voiceController.shutdown()
    super.onCleared()
  }

  fun selectTab(tab: VyroxTab) {
    _activeTab.value = tab
  }

  fun updateComposerText(text: String) {
    _composerText.value = text
  }

  fun appendPromptAndOpenChat(prompt: String) {
    _composerText.value = prompt
    _activeTab.value = VyroxTab.CHAT
  }

  fun selectLanguageMode(mode: AiLanguageMode) {
    _languageMode.value = mode
    preferences.languageMode = mode.code
  }

  fun updateConversationSearch(query: String) {
    _conversationSearchQuery.value = query
  }

  fun updateNoteSearch(query: String) {
    _noteSearchQuery.value = query
  }

  fun startNewChat() {
    stopGeneration()
    _activeConversationId.value = null
    _composerText.value = ""
    _activeTab.value = VyroxTab.CHAT
  }

  fun openConversation(conversationId: String) {
    stopGeneration()
    _activeConversationId.value = conversationId
    _activeTab.value = VyroxTab.CHAT
  }

  fun renameConversation(id: String, newTitle: String) {
    viewModelScope.launch {
      localRepository.renameConversation(id, newTitle)
      _snackbarMessage.value = "Conversation renamed"
    }
  }

  fun deleteConversation(id: String) {
    viewModelScope.launch {
      if (_activeConversationId.value == id) {
        stopGeneration()
        _activeConversationId.value = null
      }
      localRepository.deleteConversation(id)
      _snackbarMessage.value = "Conversation deleted"
    }
  }

  fun sendMessage(overridePrompt: String? = null) {
    val rawPrompt = (overridePrompt ?: _composerText.value).trim()
    if (rawPrompt.isEmpty() || _isGenerating.value) return

    if (overridePrompt == null) {
      _composerText.value = ""
    }

    viewModelScope.launch {
      val provider = aiRepository.getActiveProvider()
      val convId = _activeConversationId.value ?: UUID.randomUUID().toString()
      val titlePreview = rawPrompt.replace(Regex("\\s+"), " ").take(46)
      localRepository.ensureConversationExists(
        id = convId,
        title = titlePreview,
        languageMode = _languageMode.value.code,
        providerId = provider.descriptor.id,
      )
      _activeConversationId.value = convId

      val userMsg = MessageEntity(
        conversationId = convId,
        role = "user",
        content = rawPrompt,
        providerId = provider.descriptor.id,
      )
      localRepository.insertMessage(userMsg)
      localRepository.touchConversation(convId, provider.descriptor.id)

      val history = localRepository.getMessagesOnce(convId)
      runAssistantStream(convId, history)
    }
  }

  fun regenerateLastResponse() {
    val convId = _activeConversationId.value ?: return
    if (_isGenerating.value) return
    viewModelScope.launch {
      val history = localRepository.getMessagesOnce(convId)
      val lastUserIdx = history.indexOfLast { it.role == "user" }
      if (lastUserIdx < 0) return@launch

      val trailingAssistant = history.drop(lastUserIdx + 1)
      trailingAssistant.forEach { localRepository.deleteMessage(it.id) }

      val contextUpToUser = history.take(lastUserIdx + 1)
      runAssistantStream(convId, contextUpToUser)
    }
  }

  fun stopGeneration() {
    val partial = _streamingState.value
    activeGenerationJob?.cancel()
    activeGenerationJob = null
    _isGenerating.value = false
    if (partial != null && partial.partialText.isNotBlank()) {
      viewModelScope.launch {
        localRepository.insertMessage(
          MessageEntity(
            id = partial.messageId,
            conversationId = partial.conversationId,
            role = "assistant",
            content = partial.partialText + "\n\n*(Stopped by user)*",
            providerId = _selectedProviderId.value,
            providerLabel = partial.providerLabel,
            isSamplePreview = partial.isSamplePreview,
          )
        )
      }
    }
    _streamingState.value = null
  }

  private fun runAssistantStream(conversationId: String, history: List<MessageEntity>) {
    val provider = aiRepository.getActiveProvider()
    val assistantId = UUID.randomUUID().toString()
    val apiHistory = history
      .filter { !it.isError && (it.role == "user" || it.role == "assistant") }
      .map { ChatMessageInput(role = it.role, content = it.content) }

    activeGenerationJob?.cancel()
    _isGenerating.value = true
    _streamingState.value = StreamingMessageState(
      conversationId = conversationId,
      messageId = assistantId,
      partialText = "",
      providerLabel = provider.descriptor.shortName,
      isSamplePreview = provider.descriptor.isSamplePreview,
    )

    activeGenerationJob = viewModelScope.launch {
      val buffer = StringBuilder()
      try {
        aiRepository.streamChat(
          messages = apiHistory,
          languageMode = _languageMode.value,
        ).collect { event ->
          when (event) {
            is AiStreamEvent.Started -> Unit
            is AiStreamEvent.Delta -> {
              buffer.append(event.text)
              _streamingState.value = StreamingMessageState(
                conversationId = conversationId,
                messageId = assistantId,
                partialText = buffer.toString(),
                providerLabel = provider.descriptor.shortName,
                isSamplePreview = provider.descriptor.isSamplePreview,
              )
            }
            is AiStreamEvent.Completed -> {
              localRepository.insertMessage(
                MessageEntity(
                  id = assistantId,
                  conversationId = conversationId,
                  role = "assistant",
                  content = event.fullText,
                  providerId = event.providerId,
                  providerLabel = event.providerLabel,
                  isSamplePreview = event.isSamplePreview,
                )
              )
              localRepository.touchConversation(conversationId, event.providerId)
            }
            is AiStreamEvent.Error -> {
              localRepository.insertMessage(
                MessageEntity(
                  id = assistantId,
                  conversationId = conversationId,
                  role = "assistant",
                  content = event.message,
                  providerId = provider.descriptor.id,
                  providerLabel = provider.descriptor.shortName,
                  isSamplePreview = false,
                  isError = true,
                )
              )
              localRepository.touchConversation(conversationId, provider.descriptor.id)
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        localRepository.insertMessage(
          MessageEntity(
            id = assistantId,
            conversationId = conversationId,
            role = "assistant",
            content = e.localizedMessage ?: "Unexpected error while streaming response.",
            providerId = provider.descriptor.id,
            providerLabel = provider.descriptor.shortName,
            isError = true,
          )
        )
      } finally {
        _isGenerating.value = false
        _streamingState.value = null
      }
    }
  }

  fun selectProvider(providerId: String) {
    preferences.selectedProviderId = providerId
    _selectedProviderId.value = providerId
    refreshProviders()
    val name = aiRepository.getProviderById(providerId)?.descriptor?.shortName ?: providerId
    _snackbarMessage.value = "Active adapter: $name"
  }

  fun saveBackendConfig(baseUrl: String, modelName: String, appToken: String = preferences.backendAppToken) {
    val cleanUrl = baseUrl.trim().trimEnd('/')
    val cleanToken = appToken.trim()
    preferences.backendBaseUrl = cleanUrl
    preferences.selectedModelName = modelName.trim().ifBlank { "auto" }
    preferences.backendAppToken = cleanToken
    _backendUrlInput.value = cleanUrl
    _selectedModelName.value = preferences.selectedModelName
    _backendTokenInput.value = cleanToken
    aiRepository.clearBackendHealthCache()
    _healthCheckResult.value = null
    refreshProviders()
    _snackbarMessage.value = if (cleanUrl.isBlank()) {
      "Backend URL cleared"
    } else {
      "Backend configuration saved"
    }
  }

  fun saveAndCheckBackend(baseUrl: String, modelName: String, appToken: String) {
    saveBackendConfig(baseUrl, modelName, appToken)
    runBackendHealthCheck(com.example.data.ai.VyroxBackendProvider.PROVIDER_ID)
  }

  fun runBackendHealthCheck(providerId: String = _selectedProviderId.value) {
    viewModelScope.launch {
      _isCheckingHealth.value = true
      val result = aiRepository.checkProviderHealth(providerId)
      _healthCheckResult.value = result
      refreshProviders()
      _isCheckingHealth.value = false
    }
  }

  private fun refreshProviders() {
    _providers.value = aiRepository.getProviders().map { it.descriptor }
  }

  fun saveNote(
    id: String? = null,
    title: String,
    content: String,
    category: String = "General",
    sourceConversationId: String? = null,
  ) {
    if (title.isBlank() && content.isBlank()) return
    viewModelScope.launch {
      val note = NoteEntity(
        id = id ?: UUID.randomUUID().toString(),
        title = title.trim().ifBlank { "Untitled Note" },
        content = content.trim(),
        category = category.trim().ifBlank { "General" },
        sourceConversationId = sourceConversationId,
      )
      localRepository.saveNote(note)
      _snackbarMessage.value = "Saved to offline notes"
    }
  }

  fun saveMessageToNotes(message: MessageEntity) {
    val snippetTitle = message.content
      .replace(Regex("[#>*`_]"), "")
      .trim()
      .lineSequence()
      .firstOrNull { it.isNotBlank() }
      ?.take(48) ?: "Saved AI Note"
    saveNote(
      title = snippetTitle,
      content = message.content,
      category = "From Chat",
      sourceConversationId = message.conversationId,
    )
  }

  fun togglePinNote(note: NoteEntity) {
    viewModelScope.launch {
      localRepository.togglePinNote(note)
    }
  }

  fun deleteNote(noteId: String) {
    viewModelScope.launch {
      localRepository.deleteNote(noteId)
      _snackbarMessage.value = "Note deleted"
    }
  }

  fun analyzeFile(uri: Uri) {
    viewModelScope.launch {
      _isAnalyzingFile.value = true
      _fileAnalysisError.value = null
      val result = fileAnalyzer.analyze(uri)
      result
        .onSuccess { report -> _fileReport.value = report }
        .onFailure { err ->
          _fileAnalysisError.value = err.localizedMessage ?: "Failed to read selected file."
        }
      _isAnalyzingFile.value = false
    }
  }

  fun clearFileReport() {
    _fileReport.value = null
    _fileAnalysisError.value = null
  }

  fun speakMessage(messageId: String, text: String) {
    voiceController.speak(messageId, text, _languageMode.value.code)
  }

  fun stopSpeaking() {
    voiceController.stop()
  }

  fun notifyMessage(message: String) {
    _snackbarMessage.value = message
  }

  fun clearSnackbar() {
    _snackbarMessage.value = null
  }

  fun clearTtsError() {
    voiceController.clearError()
  }
}

class VyroxViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    val db = VyroxDatabase.getInstance(application)
    return VyroxViewModel(
      application = application,
      localRepository = LocalRepository(db.vyroxDao()),
      preferences = VyroxPreferences(application),
      connectivityMonitor = ConnectivityMonitor(application),
      voiceController = VoiceController(application),
      fileAnalyzer = LocalFileAnalyzer(application),
    ) as T
  }
}

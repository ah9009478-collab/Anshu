package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ai.AiLanguageMode
import com.example.data.ai.AiProviderDescriptor
import com.example.data.ai.ProviderStatus
import com.example.data.local.MessageEntity
import com.example.ui.components.MarkdownText
import com.example.ui.components.ProviderStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.VyroxLogoMark
import com.example.ui.theme.VyroxThemeTokens
import com.example.viewmodel.StreamingMessageState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class StarterPrompt(
  val title: String,
  val subtitle: String,
  val prompt: String,
  val language: AiLanguageMode,
)

private val StarterPrompts = listOf(
  StarterPrompt(
    title = "System Architecture",
    subtitle = "Modular AI adapters",
    prompt = "Explain how to design a clean, replaceable AI provider architecture with server-side API keys.",
    language = AiLanguageMode.ENGLISH,
  ),
  StarterPrompt(
    title = "हिन्दी सहायता",
    subtitle = "Devanagari chat",
    prompt = "एक सुरक्षित बैकएंड API और ऑफ़लाइन नोट्स ऐप कैसे बनाया जाए? सरल हिंदी में समझाइए।",
    language = AiLanguageMode.HINDI,
  ),
  StarterPrompt(
    title = "Hinglish Mode",
    subtitle = "Natural mixed reply",
    prompt = "Mujhe Kotlin Jetpack Compose aur Room offline storage ka crisp example samjhao.",
    language = AiLanguageMode.HINGLISH,
  ),
  StarterPrompt(
    title = "Code Formatting",
    subtitle = "Markdown & snippets",
    prompt = "Show a Kotlin coroutine Flow example for streaming text deltas with proper error handling.",
    language = AiLanguageMode.ENGLISH,
  ),
)

@Suppress("DEPRECATION")
@Composable
fun ChatScreen(
  messages: List<MessageEntity>,
  streamingState: StreamingMessageState?,
  isGenerating: Boolean,
  composerText: String,
  languageMode: AiLanguageMode,
  activeProvider: AiProviderDescriptor,
  isOnline: Boolean,
  speakingMessageId: String?,
  showMenuButton: Boolean,
  onOpenMenu: () -> Unit,
  onNewChat: () -> Unit,
  onOpenModels: () -> Unit,
  onComposerChange: (String) -> Unit,
  onSend: () -> Unit,
  onSendPrompt: (String, AiLanguageMode) -> Unit,
  onStopGeneration: () -> Unit,
  onRegenerate: () -> Unit,
  onSelectLanguage: (AiLanguageMode) -> Unit,
  onSpeakMessage: (String, String) -> Unit,
  onSaveMessageToNote: (MessageEntity) -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val ext = VyroxThemeTokens.colors
  val listState = rememberLazyListState()
  val hasContent = messages.isNotEmpty() || streamingState != null

  val voiceLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
      if (!spoken.isNullOrBlank()) {
        val next = if (composerText.isBlank()) spoken else "$composerText $spoken"
        onComposerChange(next)
      }
    }
  }

  val startSpeechIntent = {
    val langTag = when (languageMode) {
      AiLanguageMode.HINDI -> "hi-IN"
      AiLanguageMode.HINGLISH -> "en-IN"
      else -> "en-US"
    }
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to VYROX AI")
    }
    runCatching { voiceLauncher.launch(intent) }
      .onFailure { onNotify("Voice recognition service is unavailable on this device.") }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      startSpeechIntent()
    } else {
      onNotify("Microphone permission denied. You can still type your prompt.")
    }
  }

  val onMicClick: () -> Unit = {
    val granted = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
    if (granted) {
      startSpeechIntent()
    } else {
      permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  LaunchedEffect(messages.size, streamingState?.partialText?.length) {
    val total = messages.size + (if (streamingState != null) 1 else 0)
    if (total > 0) {
      listState.animateScrollToItem(total - 1)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .imePadding(),
  ) {
    // Minimal Hairline Top Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        if (showMenuButton) {
          IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.testTag("open_history_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Menu,
              contentDescription = stringResource(R.string.open_drawer),
              modifier = Modifier.size(22.dp),
            )
          }
        } else {
          Spacer(modifier = Modifier.width(8.dp))
        }

        Surface(
          onClick = onOpenModels,
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.background,
          modifier = Modifier.testTag("active_provider_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "VYROX",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
              ),
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "·",
              style = MaterialTheme.typography.titleMedium,
              color = ext.mutedText,
            )
            Text(
              text = activeProvider.shortName,
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Icon(
              imageVector = Icons.Outlined.KeyboardArrowDown,
              contentDescription = "Switch model provider",
              modifier = Modifier.size(16.dp),
              tint = ext.mutedText,
            )
          }
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        if (!isOnline) {
          StatusPill(
            text = stringResource(R.string.status_offline),
            dotColor = ext.offline,
            backgroundColor = ext.offlineBg,
            modifier = Modifier.padding(end = 4.dp),
          )
        }
        IconButton(
          onClick = onNewChat,
          modifier = Modifier.testTag("new_chat_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.EditNote,
            contentDescription = stringResource(R.string.new_chat),
            modifier = Modifier.size(23.dp),
          )
        }
      }
    }

    HorizontalDivider(color = ext.borderLight, thickness = 1.dp)

    // Honest Offline / Provider Configuration Banner
    AnimatedVisibility(visible = !isOnline) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = ext.offlineBg,
        border = BorderStroke(1.dp, ext.offline.copy(alpha = 0.2f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = ext.offline,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.offline_banner_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    AnimatedVisibility(
      visible = isOnline && activeProvider.status != ProviderStatus.CONNECTED
    ) {
      Surface(
        onClick = onOpenModels,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 8.dp)
          .testTag("setup_notice_banner"),
        shape = RoundedCornerShape(12.dp),
        color = if (activeProvider.status == ProviderStatus.NOT_TRAINED) ext.futureBg else ext.pendingBg,
        border = BorderStroke(
          1.dp,
          (if (activeProvider.status == ProviderStatus.NOT_TRAINED) ext.future else ext.pending).copy(alpha = 0.22f),
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = if (activeProvider.status == ProviderStatus.NOT_TRAINED) ext.future else ext.pending,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = when (activeProvider.status) {
                ProviderStatus.PREVIEW_ONLY -> "Preview mode · Live AI requires Firebase or Backend URL"
                ProviderStatus.NOT_TRAINED -> "VYROX Foundation Model is not trained yet"
                else -> "${activeProvider.shortName} needs configuration"
              },
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Tap to inspect adapters or configure a secure backend.",
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          ProviderStatusPill(status = activeProvider.status)
        }
      }
    }

    // Main Content Area (Centered max width for tablets/foldables)
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (!hasContent) {
        EmptyChatHero(
          languageMode = languageMode,
          onSelectLanguage = onSelectLanguage,
          onPickPrompt = { starter -> onSendPrompt(starter.prompt, starter.language) },
          modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        )
      } else {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        ) {
          itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
            val isLastAssistant = msg.role == "assistant" && index == messages.lastIndex && streamingState == null
            if (msg.role == "user") {
              UserMessageBubble(text = msg.content)
            } else {
              AssistantMessageBlock(
                message = msg,
                isLastAssistant = isLastAssistant,
                isSpeaking = speakingMessageId == msg.id,
                onCopy = {
                  onNotify("Response copied")
                },
                onRegenerate = onRegenerate,
                onSpeak = { onSpeakMessage(msg.id, msg.content) },
                onSaveToNote = { onSaveMessageToNote(msg) },
              )
            }
          }

          streamingState?.let { stream ->
            item(key = "streaming_${stream.messageId}") {
              StreamingAssistantBlock(stream = stream)
            }
          }
        }
      }
    }

    // Subtle Hairline Composer Area
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Compact language selector row when chatting
      if (hasContent) {
        Row(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(bottom = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AiLanguageMode.entries.forEach { mode ->
            val selected = mode == languageMode
            Surface(
              onClick = { onSelectLanguage(mode) },
              shape = RoundedCornerShape(999.dp),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.border),
            ) {
              Text(
                text = mode.label,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
              )
            }
          }
        }
      }

      Surface(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, ext.border),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .padding(vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            if (composerText.isEmpty()) {
              Text(
                text = stringResource(R.string.composer_placeholder),
                style = MaterialTheme.typography.bodyMedium,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = composerText,
              onValueChange = onComposerChange,
              textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
              ),
              maxLines = 5,
              cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_composer_input"),
            )
          }

          IconButton(
            onClick = onMicClick,
            modifier = Modifier.testTag("voice_input_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Mic,
              contentDescription = stringResource(R.string.voice_input),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(21.dp),
            )
          }

          if (isGenerating) {
            Surface(
              onClick = onStopGeneration,
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .padding(bottom = 2.dp)
                .size(48.dp)
                .testTag("stop_generation_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Outlined.Stop,
                  contentDescription = stringResource(R.string.stop_generation),
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          } else {
            val canSend = composerText.isNotBlank()
            Surface(
              onClick = onSend,
              enabled = canSend,
              shape = CircleShape,
              color = if (canSend) MaterialTheme.colorScheme.primary else ext.border,
              modifier = Modifier
                .padding(bottom = 2.dp)
                .size(48.dp)
                .testTag("send_message_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Outlined.Send,
                  contentDescription = stringResource(R.string.send_message),
                  tint = if (canSend) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "VYROX AI · ${activeProvider.shortName} · Saved offline on device",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = ext.mutedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun EmptyChatHero(
  languageMode: AiLanguageMode,
  onSelectLanguage: (AiLanguageMode) -> Unit,
  onPickPrompt: (StarterPrompt) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = VyroxThemeTokens.colors
  Column(
    modifier = modifier
      .padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    VyroxLogoMark(size = 56.dp, invert = true)
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.brand_tagline),
      style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.2.sp),
      color = ext.mutedText,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = stringResource(R.string.empty_chat_headline),
      style = MaterialTheme.typography.displayMedium,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.empty_chat_subhead),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 420.dp),
    )

    Spacer(modifier = Modifier.height(18.dp))

    // Language Mode Selector Pills
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AiLanguageMode.entries.forEach { mode ->
        val selected = mode == languageMode
        Surface(
          onClick = { onSelectLanguage(mode) },
          shape = RoundedCornerShape(999.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.border),
          modifier = Modifier.testTag("lang_chip_${mode.code.lowercase()}"),
        ) {
          Text(
            text = mode.label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(22.dp))

    // Clean 2x2 Starter Prompt Grid
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      StarterPrompts.chunked(2).forEach { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          pair.forEach { starter ->
            Surface(
              onClick = { onPickPrompt(starter) },
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, ext.border),
              modifier = Modifier
                .weight(1f)
                .testTag("starter_${starter.language.code.lowercase()}_${starter.title.hashCode()}"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Text(
                  text = starter.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = starter.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = ext.mutedText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UserMessageBubble(text: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.End,
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(0.5.dp, VyroxThemeTokens.colors.border),
      modifier = Modifier.widthIn(max = 320.dp),
    ) {
      Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
      )
    }
  }
}

@Suppress("DEPRECATION")
@Composable
private fun AssistantMessageBlock(
  message: MessageEntity,
  isLastAssistant: Boolean,
  isSpeaking: Boolean,
  onCopy: () -> Unit,
  onRegenerate: () -> Unit,
  onSpeak: () -> Unit,
  onSaveToNote: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val ext = VyroxThemeTokens.colors
  var copied by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      VyroxLogoMark(size = 24.dp, invert = !message.isError)
      Text(
        text = if (message.isError) "VYROX · Error" else "VYROX",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = if (message.isError) ext.offline else MaterialTheme.colorScheme.onSurface,
      )
      if (message.providerLabel.isNotBlank()) {
        StatusPill(
          text = message.providerLabel,
          dotColor = when {
            message.isError -> ext.offline
            message.isSamplePreview -> ext.pending
            else -> ext.online
          },
          backgroundColor = when {
            message.isError -> ext.offlineBg
            message.isSamplePreview -> ext.pendingBg
            else -> ext.onlineBg
          },
        )
      }
    }

    if (message.isError) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.offlineBg,
        border = BorderStroke(1.dp, ext.offline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = ext.offline,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = message.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    } else {
      MarkdownText(
        content = message.content,
        modifier = Modifier.padding(start = 2.dp),
      )
    }

    // Crisp action bar with 48.dp touch targets
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
      IconButton(
        onClick = {
          clipboard.setText(AnnotatedString(message.content))
          copied = true
          onCopy()
          scope.launch {
            delay(1800)
            copied = false
          }
        },
        modifier = Modifier.testTag("copy_response_button"),
      ) {
        Icon(
          imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
          contentDescription = stringResource(R.string.copy_response),
          tint = if (copied) ext.online else ext.mutedText,
          modifier = Modifier.size(18.dp),
        )
      }

      if (isLastAssistant) {
        IconButton(
          onClick = onRegenerate,
          modifier = Modifier.testTag("regenerate_response_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = stringResource(R.string.regenerate_response),
            tint = ext.mutedText,
            modifier = Modifier.size(19.dp),
          )
        }
      }

      if (!message.isError) {
        IconButton(
          onClick = onSpeak,
          modifier = Modifier.testTag("read_aloud_button"),
        ) {
          Icon(
            imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
            contentDescription = if (isSpeaking) stringResource(R.string.stop_speaking) else stringResource(R.string.read_aloud),
            tint = if (isSpeaking) MaterialTheme.colorScheme.primary else ext.mutedText,
            modifier = Modifier.size(19.dp),
          )
        }

        IconButton(
          onClick = onSaveToNote,
          modifier = Modifier.testTag("save_to_note_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.BookmarkAdd,
            contentDescription = stringResource(R.string.save_to_notes),
            tint = ext.mutedText,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun StreamingAssistantBlock(stream: StreamingMessageState) {
  val ext = VyroxThemeTokens.colors
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      VyroxLogoMark(size = 24.dp, invert = true)
      Text(
        text = "VYROX",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      StatusPill(
        text = if (stream.isSamplePreview) "Streaming sample" else "Streaming",
        dotColor = if (stream.isSamplePreview) ext.pending else ext.online,
        backgroundColor = if (stream.isSamplePreview) ext.pendingBg else ext.onlineBg,
      )
    }
    if (stream.partialText.isBlank()) {
      LinearProgressIndicator(
        modifier = Modifier
          .width(120.dp)
          .height(2.dp),
        color = MaterialTheme.colorScheme.primary,
        trackColor = ext.border,
      )
    } else {
      MarkdownText(content = stream.partialText + " ▍")
    }
  }
}

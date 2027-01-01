package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.FileAnalysisReport
import com.example.ui.components.CodeBlockCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VyroxThemeTokens

private data class CodeTemplate(
  val id: String,
  val label: String,
  val language: String,
  val code: String,
)

private val CodingTemplates = listOf(
  CodeTemplate(
    id = "kotlin_adapter",
    label = "Kotlin Provider",
    language = "kotlin",
    code = """interface AiProvider {
    val descriptor: AiProviderDescriptor
    fun streamChat(
        messages: List<ChatMessageInput>,
        languageMode: AiLanguageMode,
    ): Flow<AiStreamEvent>
    suspend fun checkHealth(): HealthCheckResult
}""",
  ),
  CodeTemplate(
    id = "express_health",
    label = "Backend Health",
    language = "javascript",
    code = """app.get("/api/v1/health", (req, res) => {
  res.json({
    status: "ok",
    service: "vyrox-ai-backend",
    version: "1.0.0",
    providerConfigured: Boolean(process.env.PROVIDER_API_KEY)
  });
});""",
  ),
  CodeTemplate(
    id = "transformer_spec",
    label = "VYROX Transformer",
    language = "python",
    code = """class VyroxTransformerConfig:
    # Architecture skeleton only — weights NOT trained yet
    vocab_size: int = 64000
    hidden_size: int = 4096
    num_layers: int = 32
    num_heads: int = 32
    max_seq_len: int = 32768""",
  ),
)

@Composable
fun ToolsScreen(
  fileReport: FileAnalysisReport?,
  isAnalyzingFile: Boolean,
  fileAnalysisError: String?,
  isSpeechAvailable: Boolean,
  isOnline: Boolean,
  onPickFile: (Uri) -> Unit,
  onClearFile: () -> Unit,
  onSendPromptToChat: (String) -> Unit,
  onSaveTextToNotes: (String, String, String) -> Unit,
  onTestTts: () -> Unit,
  onOpenModels: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val ext = VyroxThemeTokens.colors
  var selectedTemplate by remember { mutableStateOf(CodingTemplates.first()) }
  var selectedImageSummary by remember { mutableStateOf<String?>(null) }

  val filePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onPickFile(uri)
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      var name = "Selected image"
      var sizeBytes = 0L
      context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nIdx >= 0) name = cursor.getString(nIdx) ?: name
          if (sIdx >= 0 && !cursor.isNull(sIdx)) sizeBytes = cursor.getLong(sIdx)
        }
      }
      val mime = context.contentResolver.getType(uri) ?: "image/*"
      val kb = (sizeBytes / 1024L).coerceAtLeast(1L)
      selectedImageSummary = "$name · $mime · ${kb} KB\nURI loaded locally via Android Photo Picker (zero storage permission). Cloud vision/generation requires a configured backend provider."
    }
  }

  Column(
    modifier = modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
      Text(
        text = stringResource(R.string.tools_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = stringResource(R.string.tools_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
      )
    }

    HorizontalDivider(color = ext.borderLight)

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxSize(),
    ) {
      // 1. FILE ANALYSIS MODULE (REAL LOCAL PARSER)
      item(key = "tool_file") {
        ToolModuleCard(
          icon = Icons.Outlined.Description,
          title = "File Analysis",
          subtitle = "On-device text, code, JSON, CSV & Markdown inspector. Semantic AI summary requires a live provider.",
          badgeText = "Local Ready",
          badgeDot = ext.online,
          badgeBg = ext.onlineBg,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = {
                filePicker.launch(arrayOf("text/*", "application/json", "application/xml", "*/*"))
              },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              modifier = Modifier.testTag("pick_file_button"),
            ) {
              Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Pick File")
            }
            if (fileReport != null) {
              OutlinedButton(
                onClick = onClearFile,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.border),
              ) {
                Text("Clear")
              }
            }
          }

          if (isAnalyzingFile) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }

          fileAnalysisError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = ext.offline)
          }

          AnimatedVisibility(visible = fileReport != null) {
            fileReport?.let { report ->
              Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  border = BorderStroke(1.dp, ext.border),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = report.fileName,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                      text = "${report.detectedFormat} · ${report.sizeBytes} B · ${report.lineCount} lines · ${report.wordCount} words",
                      style = MaterialTheme.typography.labelSmall,
                      color = ext.mutedText,
                    )
                    if (report.previewExcerpt.isNotBlank()) {
                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = report.previewExcerpt.take(420),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                      )
                    }
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = {
                      onSendPromptToChat(
                        "Analyze this file (${report.fileName}, ${report.detectedFormat}):\n```\n${report.previewExcerpt.take(900)}\n```"
                      )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.border),
                  ) {
                    Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send to Chat")
                  }
                  OutlinedButton(
                    onClick = {
                      onSaveTextToNotes(
                        "File: ${report.fileName}",
                        "${report.detectedFormat}\nLines: ${report.lineCount}, Words: ${report.wordCount}\n\n${report.previewExcerpt}",
                        "Files",
                      )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.border),
                  ) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Note")
                  }
                }
              }
            }
          }
        }
      }

      // 2. CODING ASSISTANCE MODULE
      item(key = "tool_coding") {
        ToolModuleCard(
          icon = Icons.Outlined.Code,
          title = "Coding Assistance",
          subtitle = "Local architecture templates work offline. Live AI code generation routes through your active provider.",
          badgeText = "Local Templates",
          badgeDot = ext.online,
          badgeBg = ext.onlineBg,
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CodingTemplates.forEach { tpl ->
              val selected = tpl.id == selectedTemplate.id
              Surface(
                onClick = { selectedTemplate = tpl },
                shape = RoundedCornerShape(999.dp),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.border),
              ) {
                Text(
                  text = tpl.label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          CodeBlockCard(language = selectedTemplate.language, code = selectedTemplate.code)
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = {
              onSendPromptToChat(
                "Review and improve this ${selectedTemplate.language} snippet:\n```${selectedTemplate.language}\n${selectedTemplate.code}\n```"
              )
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, ext.border),
          ) {
            Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Explain in Chat")
          }
        }
      }

      // 3. VOICE & AUDIO MODULE (REAL ON-DEVICE TTS + STT CHECK)
      item(key = "tool_voice") {
        ToolModuleCard(
          icon = Icons.Outlined.Mic,
          title = "Voice & Audio",
          subtitle = "On-device Text-to-Speech and Android voice dictation work locally. Cloud neural voice synthesis needs configuration.",
          badgeText = if (isSpeechAvailable) "On-Device Ready" else "TTS Only",
          badgeDot = ext.online,
          badgeBg = ext.onlineBg,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedButton(
              onClick = onTestTts,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, ext.border),
              modifier = Modifier.testTag("test_tts_button"),
            ) {
              Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Test Speech")
            }
            Text(
              text = if (isSpeechAvailable) "SpeechRecognizer detected" else "No speech engine found",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
        }
      }

      // 4. IMAGE MODULE (ZERO-PERMISSION PHOTO PICKER + HONEST CLOUD NOTICE)
      item(key = "tool_image") {
        ToolModuleCard(
          icon = Icons.Outlined.Image,
          title = "Image & Vision",
          subtitle = "Local image selection uses Android Photo Picker (no storage permission). Cloud vision & image generation require configuration.",
          badgeText = "Needs Configuration",
          badgeDot = ext.pending,
          badgeBg = ext.pendingBg,
        ) {
          OutlinedButton(
            onClick = {
              photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, ext.border),
            modifier = Modifier.testTag("pick_image_button"),
          ) {
            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Inspect Local Image")
          }
          selectedImageSummary?.let { info ->
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              border = BorderStroke(1.dp, ext.border),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = info,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
      }

      // 5. WEB SEARCH MODULE (HONEST UNCONFIGURED MODULE)
      item(key = "tool_search") {
        ToolModuleCard(
          icon = Icons.Outlined.Language,
          title = "Web Search Grounding",
          subtitle = if (isOnline) {
            "Prepared server route: POST /api/v1/tools/search. Requires backend deployment and WEB_SEARCH_API_KEY env variable."
          } else {
            "Offline right now. Web search always requires internet access and a configured server-side search API."
          },
          badgeText = "Needs Configuration",
          badgeDot = ext.pending,
          badgeBg = ext.pendingBg,
        ) {
          Text(
            text = "Required server env vars: WEB_SEARCH_PROVIDER, WEB_SEARCH_API_KEY",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = ext.mutedText,
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = onOpenModels,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, ext.border),
          ) {
            Text("Configure Backend")
          }
        }
      }
    }
  }
}

@Composable
private fun ToolModuleCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  badgeText: String,
  badgeDot: androidx.compose.ui.graphics.Color,
  badgeBg: androidx.compose.ui.graphics.Color,
  content: @Composable () -> Unit,
) {
  val ext = VyroxThemeTokens.colors
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(38.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              modifier = Modifier.padding(9.dp),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(text = badgeText, dotColor = badgeDot, backgroundColor = badgeBg)
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
      )
      Spacer(modifier = Modifier.height(12.dp))
      content()
    }
  }
}

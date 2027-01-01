package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.AiProviderDescriptor
import com.example.data.ai.HealthCheckResult
import com.example.data.ai.ProviderStatus
import com.example.data.ai.VyroxTransformerConfig
import com.example.ui.components.ProviderStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VyroxThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(
  providers: List<AiProviderDescriptor>,
  selectedProviderId: String,
  backendUrlInput: String,
  selectedModelName: String,
  backendTokenInput: String,
  healthCheckResult: HealthCheckResult?,
  isCheckingHealth: Boolean,
  isOnline: Boolean,
  transformerConfig: VyroxTransformerConfig,
  onSelectProvider: (String) -> Unit,
  onSaveBackendConfig: (String, String, String) -> Unit,
  onSaveAndCheckHealth: (String, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = VyroxThemeTokens.colors
  var urlDraft by remember(backendUrlInput) { mutableStateOf(backendUrlInput) }
  var modelDraft by remember(selectedModelName) { mutableStateOf(selectedModelName) }
  var tokenDraft by remember(backendTokenInput) { mutableStateOf(backendTokenInput) }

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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.models_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(R.string.models_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
        StatusPill(
          text = if (isOnline) "Online" else "Offline",
          dotColor = if (isOnline) ext.online else ext.offline,
          backgroundColor = if (isOnline) ext.onlineBg else ext.offlineBg,
        )
      }
    }

    HorizontalDivider(color = ext.borderLight)

    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxSize(),
    ) {
      // Section: Modular Provider Adapters
      item(key = "section_providers") {
        Text(
          text = "AI PROVIDER ADAPTERS",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          modifier = Modifier.padding(horizontal = 4.dp),
        )
      }

      items(providers, key = { it.id }) { provider ->
        val isSelected = provider.id == selectedProviderId
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.border,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectProvider(provider.id) }
            .testTag("provider_card_${provider.id}"),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = isSelected,
                onClick = { onSelectProvider(provider.id) },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = provider.name,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = provider.modelId,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = ext.mutedText,
                )
              }
              ProviderStatusPill(status = provider.status)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = provider.description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
              modifier = Modifier.padding(horizontal = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              provider.capabilities.forEach { cap ->
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                  Text(
                    text = cap.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                  )
                }
              }
            }
            if (provider.requiredEnvVars.isNotEmpty()) {
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Server env: ${provider.requiredEnvVars.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = ext.mutedText,
                modifier = Modifier.padding(horizontal = 8.dp),
              )
            }
          }
        }
      }

      // Section: Backend URL & Live Health Check
      item(key = "section_backend") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Outlined.MonitorHeart, contentDescription = null, modifier = Modifier.size(20.dp))
              Text(
                text = "Backend Endpoint & Health Check",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
            Text(
              text = "No backend URL is pre-filled or invented. Deploy the included /backend server and paste your HTTPS origin here. All API keys stay strictly on the server.",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
            OutlinedTextField(
              value = urlDraft,
              onValueChange = { urlDraft = it },
              label = { Text("Server Base URL (HTTPS)") },
              placeholder = { Text("https://your-vyrox-backend.example") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.border,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backend_url_input"),
            )
            OutlinedTextField(
              value = modelDraft,
              onValueChange = { modelDraft = it },
              label = { Text("Model Override (optional)") },
              placeholder = { Text("auto") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.border,
              ),
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = tokenDraft,
              onValueChange = { tokenDraft = it },
              label = { Text("App Token (optional)") },
              placeholder = { Text("Matches server VYROX_APP_TOKEN") },
              supportingText = {
                Text(
                  text = "Optional gateway access token only — never paste an AI provider API key here.",
                  style = MaterialTheme.typography.labelSmall,
                  color = ext.mutedText,
                )
              },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.border,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backend_token_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { onSaveBackendConfig(urlDraft, modelDraft, tokenDraft) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("save_backend_button"),
              ) {
                Text("Save Config")
              }
              OutlinedButton(
                onClick = { onSaveAndCheckHealth(urlDraft, modelDraft, tokenDraft) },
                enabled = !isCheckingHealth,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.border),
                modifier = Modifier.testTag("health_check_button"),
              ) {
                if (isCheckingHealth) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Check /health")
              }
            }

            healthCheckResult?.let { res ->
              val tint = when {
                !res.isReachable -> ext.offline
                res.providerConfigured == false -> ext.pending
                else -> ext.online
              }
              val bg = when {
                !res.isReachable -> ext.offlineBg
                res.providerConfigured == false -> ext.pendingBg
                else -> ext.onlineBg
              }
              val titleText = when {
                !res.isReachable -> "Not Reachable"
                res.providerConfigured == false -> "Reachable · Server Key Missing"
                else -> "Ready · HTTP ${res.statusCode ?: 200}"
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg,
                border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint,
                  )
                  Text(
                    text = res.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  if (!res.activeBackendProvider.isNullOrBlank()) {
                    Text(
                      text = "Server provider: ${res.activeBackendProvider}" +
                        (if (!res.activeBackendModel.isNullOrBlank()) " · ${res.activeBackendModel}" else ""),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (res.authRequired == true && tokenDraft.isBlank()) {
                    Text(
                      text = "Auth required: enter the server VYROX_APP_TOKEN above.",
                      style = MaterialTheme.typography.bodySmall,
                      color = ext.pending,
                    )
                  }
                  Text(
                    text = "Endpoint: ${res.endpoint}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = ext.mutedText,
                  )
                }
              }
            }
            Text(
              text = "Free deploy options: Render Free (backend/render.yaml), Koyeb Free, or Hugging Face Spaces (backend/Dockerfile). No credit card or paid plan required to test.",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
        }
      }

      // Section: Future VYROX Foundation Model Architecture
      item(key = "section_vyrox_fm") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = ext.futureBg,
          border = BorderStroke(1.dp, ext.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(20.dp), tint = ext.future)
                Text(
                  text = "VYROX Foundation Model",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              ProviderStatusPill(status = ProviderStatus.NOT_TRAINED)
            }
            Text(
              text = "Clean interface prepared for our future custom Transformer language model. Training has NOT started — no custom weights are bundled or claimed as active.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = ext.border)
            SpecRow("Architecture", transformerConfig.architectureName)
            SpecRow("Context Target", "${transformerConfig.targetContextWindow} tokens")
            SpecRow("Tokenizer", transformerConfig.tokenizerFamily)
            SpecRow("Planned Scale", "${transformerConfig.plannedLayers}L · d=${transformerConfig.plannedHiddenDim} · ${transformerConfig.plannedAttentionHeads}H")
            SpecRow("Quantization", transformerConfig.quantizationTargets.joinToString(" / "))
            SpecRow("Interfaces", "VyroxTokenizer · VyroxCheckpointLoader · VyroxInferenceEngine")
          }
        }
      }

      // Section: Security Contract
      item(key = "section_security") {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(20.dp), tint = ext.online)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "Zero Frontend Secrets",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              )
              Text(
                text = "No API keys, provider tokens, or invented backend URLs exist inside this Android APK. All external providers connect strictly via environment variables on your deployed backend.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SpecRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = VyroxThemeTokens.colors.mutedText,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

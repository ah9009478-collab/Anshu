package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConversationSummary
import com.example.ui.theme.VyroxThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryDrawerContent(
  conversations: List<ConversationSummary>,
  activeConversationId: String?,
  searchQuery: String,
  isOnline: Boolean,
  onSearchChange: (String) -> Unit,
  onNewChat: () -> Unit,
  onSelectConversation: (String) -> Unit,
  onRenameConversation: (String, String) -> Unit,
  onDeleteConversation: (String) -> Unit,
  onCloseDrawer: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var renameTarget by remember { mutableStateOf<ConversationSummary?>(null) }
  var renameText by remember { mutableStateOf("") }
  val ext = VyroxThemeTokens.colors

  Surface(
    modifier = modifier
      .fillMaxHeight()
      .width(304.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.borderLight),
  ) {
    Column(
      modifier = Modifier
        .fillMaxHeight()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      // Brand Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          VyroxLogoMark(size = 32.dp, invert = true)
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.brand_tagline),
              style = MaterialTheme.typography.labelSmall,
              color = ext.mutedText,
            )
          }
        }
        if (onCloseDrawer != null) {
          IconButton(
            onClick = onCloseDrawer,
            modifier = Modifier.testTag("close_drawer_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.close_drawer),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // New Chat Primary Action
      Surface(
        onClick = {
          onNewChat()
          onCloseDrawer?.invoke()
        },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("drawer_new_chat_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.new_chat),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Search Input
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = {
          Text(
            text = stringResource(R.string.search_chats_placeholder),
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = ext.mutedText,
          )
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = MaterialTheme.colorScheme.primary,
          unfocusedBorderColor = ext.border,
          focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        ),
        textStyle = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("history_search_input"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = stringResource(R.string.chat_history).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = ext.mutedText,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
      )

      // Saved Conversations List
      if (conversations.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 20.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ChatBubbleOutline,
              contentDescription = null,
              tint = ext.mutedText,
              modifier = Modifier.size(28.dp),
            )
            Text(
              text = if (searchQuery.isBlank()) "No saved conversations yet" else "No matches found",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Every chat is saved locally for offline reading.",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
        }
      } else {
        val grouped = remember(conversations) { groupConversationsByDate(conversations) }
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          grouped.forEach { (section, itemsInSection) ->
            item(key = "section_$section") {
              Text(
                text = section,
                style = MaterialTheme.typography.labelSmall,
                color = ext.mutedText,
                modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp),
              )
            }
            items(itemsInSection, key = { it.id }) { summary ->
              val isSelected = summary.id == activeConversationId
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
                border = if (isSelected) BorderStroke(1.dp, ext.border) else null,
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onSelectConversation(summary.id)
                    onCloseDrawer?.invoke()
                  }
                  .testTag("history_item_${summary.id}"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = summary.title,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                      ),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${summary.messageCount} msgs · ${formatShortDate(summary.updatedAt)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = ext.mutedText,
                      maxLines = 1,
                    )
                  }
                  IconButton(
                    onClick = {
                      renameTarget = summary
                      renameText = summary.title
                    },
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = stringResource(R.string.rename_conversation),
                      modifier = Modifier.size(16.dp),
                      tint = ext.mutedText,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteConversation(summary.id) },
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = stringResource(R.string.delete_conversation),
                      modifier = Modifier.size(16.dp),
                      tint = ext.mutedText,
                    )
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      HorizontalDivider(color = ext.borderLight)
      Spacer(modifier = Modifier.height(10.dp))

      // Honest Offline Storage Footer
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Local Room Vault",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
        )
        StatusPill(
          text = if (isOnline) stringResource(R.string.status_online) else stringResource(R.string.status_offline),
          dotColor = if (isOnline) ext.online else ext.offline,
          backgroundColor = if (isOnline) ext.onlineBg else ext.offlineBg,
        )
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename conversation", style = MaterialTheme.typography.titleLarge) },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("Title") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onRenameConversation(target.id, renameText)
            renameTarget = null
          },
        ) {
          Text(stringResource(R.string.save))
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

private fun groupConversationsByDate(items: List<ConversationSummary>): Map<String, List<ConversationSummary>> {
  val startOfToday = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
  val sevenDaysAgo = startOfToday - 7L * 24 * 60 * 60 * 1000L

  val grouped = linkedMapOf<String, MutableList<ConversationSummary>>()
  items.forEach { item ->
    val bucket = when {
      item.updatedAt >= startOfToday -> "Today"
      item.updatedAt >= sevenDaysAgo -> "Previous 7 Days"
      else -> "Earlier"
    }
    grouped.getOrPut(bucket) { mutableListOf() }.add(item)
  }
  return grouped
}

private fun formatShortDate(millis: Long): String {
  return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
}

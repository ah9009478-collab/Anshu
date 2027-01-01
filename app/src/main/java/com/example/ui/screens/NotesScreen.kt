package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.ui.components.StatusPill
import com.example.ui.theme.VyroxThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("DEPRECATION")
@Composable
fun NotesScreen(
  notes: List<NoteEntity>,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onSaveNote: (id: String?, title: String, content: String, category: String) -> Unit,
  onTogglePin: (NoteEntity) -> Unit,
  onDeleteNote: (String) -> Unit,
  onSendNoteToChat: (String) -> Unit,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = VyroxThemeTokens.colors
  val clipboard = LocalClipboardManager.current
  var editorOpen by remember { mutableStateOf(false) }
  var editingNote by remember { mutableStateOf<NoteEntity?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingNote = null
          editorOpen = true
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("new_note_fab"),
      ) {
        Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.new_note))
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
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
              text = stringResource(R.string.notes_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.notes_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
          StatusPill(
            text = "Offline Safe",
            dotColor = ext.online,
            backgroundColor = ext.onlineBg,
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchChange,
          placeholder = {
            Text(
              text = "Search offline notes...",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          },
          leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = ext.mutedText)
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = ext.border,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("notes_search_input"),
        )
      }

      HorizontalDivider(color = ext.borderLight)

      if (notes.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 32.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Description,
              contentDescription = null,
              modifier = Modifier.size(34.dp),
              tint = ext.mutedText,
            )
            Text(
              text = if (searchQuery.isBlank()) "No offline notes yet" else "No matching notes",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Save ideas directly from chat or tap + to create a local note accessible without internet.",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier
            .widthIn(max = 760.dp)
            .fillMaxSize(),
        ) {
          items(notes, key = { it.id }) { note ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, if (note.isPinned) MaterialTheme.colorScheme.primary else ext.border),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  editingNote = note
                  editorOpen = true
                }
                .testTag("note_card_${note.id}"),
            ) {
              Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                  ) {
                    Text(
                      text = note.category,
                      style = MaterialTheme.typography.labelSmall,
                      color = ext.mutedText,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = note.content,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 4,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(end = 10.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(note.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.mutedText,
                  )
                  Row {
                    IconButton(onClick = { onTogglePin(note) }) {
                      Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                        tint = if (note.isPinned) MaterialTheme.colorScheme.primary else ext.mutedText,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = {
                        clipboard.setText(AnnotatedString("${note.title}\n\n${note.content}"))
                        onNotify("Note copied")
                      }
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy note",
                        tint = ext.mutedText,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = { onSendNoteToChat("Based on my note \"${note.title}\":\n${note.content}") }
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Send,
                        contentDescription = "Ask in chat",
                        tint = ext.mutedText,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(onClick = { onDeleteNote(note.id) }) {
                      Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete note",
                        tint = ext.mutedText,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (editorOpen) {
    NoteEditorDialog(
      existing = editingNote,
      onDismiss = { editorOpen = false },
      onSave = { title, content, category ->
        onSaveNote(editingNote?.id, title, content, category)
        editorOpen = false
      },
    )
  }
}

@Composable
private fun NoteEditorDialog(
  existing: NoteEntity?,
  onDismiss: () -> Unit,
  onSave: (title: String, content: String, category: String) -> Unit,
) {
  var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
  var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }
  var category by remember(existing) { mutableStateOf(existing?.category ?: "General") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (existing == null) "New offline note" else "Edit note",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          singleLine = true,
          label = { Text("Title") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("note_title_input"),
        )
        OutlinedTextField(
          value = category,
          onValueChange = { category = it },
          singleLine = true,
          label = { Text("Category") },
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          minLines = 4,
          maxLines = 8,
          label = { Text("Content") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("note_content_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(title, content, category) },
        enabled = title.isNotBlank() || content.isNotBlank(),
        modifier = Modifier.testTag("save_note_dialog_button"),
      ) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

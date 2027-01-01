package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VyroxThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface MdBlock {
  data class Heading(val level: Int, val text: String) : MdBlock
  data class CodeBlock(val language: String, val code: String) : MdBlock
  data class Bullet(val text: String) : MdBlock
  data class Numbered(val number: String, val text: String) : MdBlock
  data class Blockquote(val lines: List<String>) : MdBlock
  data class Paragraph(val text: String) : MdBlock
  data object Divider : MdBlock
}

@Composable
fun MarkdownText(
  content: String,
  modifier: Modifier = Modifier,
) {
  val blocks = remember(content) { parseMarkdownBlocks(content) }
  SelectionContainer(modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      blocks.forEach { block ->
        when (block) {
          is MdBlock.Heading -> {
            val style = when (block.level) {
              1 -> MaterialTheme.typography.titleLarge
              2 -> MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp)
              else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            }
            Text(
              text = parseInlineMarkdown(block.text, isCodeSurface = false),
              style = style,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(top = if (block.level <= 2) 4.dp else 2.dp),
            )
          }

          is MdBlock.CodeBlock -> CodeBlockCard(language = block.language, code = block.code)

          is MdBlock.Bullet -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "•",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = parseInlineMarkdown(block.text, isCodeSurface = false),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is MdBlock.Numbered -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "${block.number}.",
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = parseInlineMarkdown(block.text, isCodeSurface = false),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
          }

          is MdBlock.Blockquote -> {
            val barColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
              color = VyroxThemeTokens.colors.pendingBg.copy(alpha = 0.55f),
              border = BorderStroke(0.5.dp, VyroxThemeTokens.colors.border),
            ) {
              Column(
                modifier = Modifier
                  .drawBehind {
                    drawLine(
                      color = barColor,
                      start = Offset(0f, 0f),
                      end = Offset(0f, size.height),
                      strokeWidth = 6f,
                    )
                  }
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                block.lines.forEach { line ->
                  Text(
                    text = parseInlineMarkdown(line, isCodeSurface = false),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }

          is MdBlock.Divider -> {
            HorizontalDivider(
              modifier = Modifier.padding(vertical = 4.dp),
              thickness = 1.dp,
              color = VyroxThemeTokens.colors.borderLight,
            )
          }

          is MdBlock.Paragraph -> {
            Text(
              text = parseInlineMarkdown(block.text, isCodeSurface = false),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Suppress("DEPRECATION")
@Composable
fun CodeBlockCard(
  language: String,
  code: String,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  var copied by remember { mutableStateOf(false) }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = VyroxThemeTokens.colors.codeSurface,
    border = BorderStroke(1.dp, VyroxThemeTokens.colors.border),
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = language.ifBlank { "code" }.lowercase(),
          style = MaterialTheme.typography.labelMedium,
          color = VyroxThemeTokens.colors.mutedText,
        )
        IconButton(
          onClick = {
            clipboard.setText(AnnotatedString(code))
            copied = true
            scope.launch {
              delay(1800)
              copied = false
            }
          },
          modifier = Modifier.testTag("copy_code_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
              contentDescription = "Copy code",
              modifier = Modifier.size(16.dp),
              tint = if (copied) VyroxThemeTokens.colors.online else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      HorizontalDivider(thickness = 1.dp, color = VyroxThemeTokens.colors.border)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Text(
          text = code,
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
          ),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
  val lines = raw.replace("\r\n", "\n").lines()
  val result = mutableListOf<MdBlock>()
  var i = 0

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    if (trimmed.isEmpty()) {
      i++
      continue
    }

    if (trimmed.startsWith("```")) {
      val lang = trimmed.removePrefix("```").trim()
      val codeLines = mutableListOf<String>()
      i++
      while (i < lines.size && !lines[i].trim().startsWith("```")) {
        codeLines.add(lines[i])
        i++
      }
      if (i < lines.size) i++
      result.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
      continue
    }

    if (trimmed == "---" || trimmed == "***") {
      result.add(MdBlock.Divider)
      i++
      continue
    }

    if (trimmed.startsWith("#")) {
      val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 4)
      val text = trimmed.drop(level).trim()
      if (text.isNotEmpty()) {
        result.add(MdBlock.Heading(level, text))
        i++
        continue
      }
    }

    if (trimmed.startsWith(">")) {
      val quoteLines = mutableListOf<String>()
      while (i < lines.size && lines[i].trim().startsWith(">")) {
        quoteLines.add(lines[i].trim().removePrefix(">").trim())
        i++
      }
      result.add(MdBlock.Blockquote(quoteLines))
      continue
    }

    if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
      result.add(MdBlock.Bullet(trimmed.drop(2).trim()))
      i++
      continue
    }

    val numMatch = Regex("^(\\d+)\\.\\s+(.*)$").find(trimmed)
    if (numMatch != null) {
      result.add(MdBlock.Numbered(numMatch.groupValues[1], numMatch.groupValues[2]))
      i++
      continue
    }

    val paraLines = mutableListOf(trimmed)
    i++
    while (i < lines.size) {
      val next = lines[i].trim()
      if (
        next.isEmpty() ||
        next.startsWith("```") ||
        next.startsWith("#") ||
        next.startsWith(">") ||
        next.startsWith("- ") ||
        next.startsWith("* ") ||
        next == "---" ||
        Regex("^(\\d+)\\.\\s+").containsMatchIn(next)
      ) {
        break
      }
      paraLines.add(next)
      i++
    }
    result.add(MdBlock.Paragraph(paraLines.joinToString(" ")))
  }

  return result
}

@Composable
private fun parseInlineMarkdown(text: String, isCodeSurface: Boolean): AnnotatedString {
  val codeBg = if (isCodeSurface) {
    MaterialTheme.colorScheme.surface
  } else {
    VyroxThemeTokens.colors.codeSurface
  }
  return remember(text, codeBg) {
    buildAnnotatedString {
      var idx = 0
      while (idx < text.length) {
        when {
          text.startsWith("**", idx) -> {
            val end = text.indexOf("**", idx + 2)
            if (end > idx + 2) {
              withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(text.substring(idx + 2, end))
              }
              idx = end + 2
            } else {
              append("**")
              idx += 2
            }
          }
          text[idx] == '`' -> {
            val end = text.indexOf('`', idx + 1)
            if (end > idx + 1) {
              withStyle(
                SpanStyle(
                  fontFamily = JetBrainsMonoFontFamily,
                  background = codeBg,
                  fontSize = 13.sp,
                )
              ) {
                append(" ${text.substring(idx + 1, end)} ")
              }
              idx = end + 1
            } else {
              append('`')
              idx++
            }
          }
          text[idx] == '*' && (idx + 1 < text.length && text[idx + 1] != ' ') -> {
            val end = text.indexOf('*', idx + 1)
            if (end > idx + 1) {
              withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(text.substring(idx + 1, end))
              }
              idx = end + 1
            } else {
              append('*')
              idx++
            }
          }
          else -> {
            append(text[idx])
            idx++
          }
        }
      }
    }
  }
}

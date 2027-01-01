package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ai.ProviderStatus
import com.example.ui.theme.VyroxThemeTokens

/**
 * Razor-sharp geometric V-prism monogram matching the VYROX launcher icon.
 */
@Composable
fun VyroxLogoMark(
  modifier: Modifier = Modifier,
  size: Dp = 36.dp,
  invert: Boolean = false,
) {
  val bg = if (invert) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.background
  val fg = if (invert) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
  val border = VyroxThemeTokens.colors.border

  Surface(
    modifier = modifier.size(size),
    shape = RoundedCornerShape(size * 0.28f),
    color = bg,
    border = if (invert) null else BorderStroke(1.dp, border),
  ) {
    Canvas(modifier = Modifier.padding(size * 0.20f)) {
      val w = this.size.width
      val h = this.size.height
      val strokeW = (w * 0.14f).coerceAtLeast(1.8f)

      // Outer prism diamond facets
      val leftWing = Path().apply {
        moveTo(w * 0.04f, h * 0.56f)
        lineTo(w * 0.24f, h * 0.28f)
        lineTo(w * 0.34f, h * 0.44f)
        lineTo(w * 0.22f, h * 0.56f)
        close()
      }
      val rightWing = Path().apply {
        moveTo(w * 0.96f, h * 0.56f)
        lineTo(w * 0.76f, h * 0.28f)
        lineTo(w * 0.66f, h * 0.44f)
        lineTo(w * 0.78f, h * 0.56f)
        close()
      }
      drawPath(leftWing, color = fg.copy(alpha = 0.85f))
      drawPath(rightWing, color = fg.copy(alpha = 0.85f))

      // Primary sharp V chevron
      val vPath = Path().apply {
        moveTo(w * 0.10f, h * 0.10f)
        lineTo(w * 0.50f, h * 0.76f)
        lineTo(w * 0.90f, h * 0.10f)
      }
      drawPath(
        path = vPath,
        color = fg,
        style = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter),
      )

      // Lower interlocking chevron apex
      val bottomLeft = Path().apply {
        moveTo(w * 0.12f, h * 0.64f)
        lineTo(w * 0.46f, h * 0.94f)
      }
      val bottomRight = Path().apply {
        moveTo(w * 0.88f, h * 0.64f)
        lineTo(w * 0.54f, h * 0.94f)
      }
      drawPath(bottomLeft, fg, style = Stroke(width = strokeW * 0.72f, cap = StrokeCap.Square))
      drawPath(bottomRight, fg, style = Stroke(width = strokeW * 0.72f, cap = StrokeCap.Square))

      // Neural vertex crown
      drawLine(
        color = fg,
        start = Offset(w * 0.50f, h * 0.10f),
        end = Offset(w * 0.36f, h * 0.30f),
        strokeWidth = strokeW * 0.55f,
        cap = StrokeCap.Square,
      )
      drawLine(
        color = fg,
        start = Offset(w * 0.50f, h * 0.10f),
        end = Offset(w * 0.64f, h * 0.30f),
        strokeWidth = strokeW * 0.55f,
        cap = StrokeCap.Square,
      )
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  dotColor: Color,
  backgroundColor: Color,
  textColor: Color = dotColor,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = backgroundColor,
    border = BorderStroke(0.5.dp, dotColor.copy(alpha = 0.22f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape),
      ) {
        Canvas(modifier = Modifier.size(6.dp)) {
          drawCircle(color = dotColor)
        }
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = textColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ProviderStatusPill(status: ProviderStatus, modifier: Modifier = Modifier) {
  val ext = VyroxThemeTokens.colors
  val (dot, bg) = when (status) {
    ProviderStatus.CONNECTED -> ext.online to ext.onlineBg
    ProviderStatus.PREVIEW_ONLY, ProviderStatus.NEEDS_CONFIGURATION -> ext.pending to ext.pendingBg
    ProviderStatus.NOT_TRAINED -> ext.future to ext.futureBg
    ProviderStatus.OFFLINE -> ext.offline to ext.offlineBg
  }
  StatusPill(text = status.label, dotColor = dot, backgroundColor = bg, modifier = modifier)
}

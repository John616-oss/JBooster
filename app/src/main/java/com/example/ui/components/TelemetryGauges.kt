package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusElectricActive
import com.example.ui.theme.StatusNeonOptimal
import com.example.ui.theme.StatusThermalCritical
import com.example.ui.theme.StatusThermalWarm
import java.text.DecimalFormat
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 B"
  val kb = 1024.0
  val mb = kb * 1024.0
  val gb = mb * 1024.0
  val df = DecimalFormat("#.##")
  return when {
    bytes >= gb -> "${df.format(bytes / gb)} GB"
    bytes >= mb -> "${df.format(bytes / mb)} MB"
    bytes >= kb -> "${(bytes / kb).roundToInt()} KB"
    else -> "$bytes B"
  }
}

fun formatDurationSeconds(totalSeconds: Long): String {
  val hrs = totalSeconds / 3600
  val mins = (totalSeconds % 3600) / 60
  val secs = totalSeconds % 60
  return if (hrs > 0) {
    "%02d:%02d:%02d".format(hrs, mins, secs)
  } else {
    "%02d:%02d".format(mins, secs)
  }
}

fun formatRelativeTime(timestampMillis: Long): String {
  if (timestampMillis <= 0L) return "Never"
  val diff = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
  val mins = TimeUnit.MILLISECONDS.toMinutes(diff)
  val hours = TimeUnit.MILLISECONDS.toHours(diff)
  val days = TimeUnit.MILLISECONDS.toDays(diff)
  return when {
    mins < 1 -> "Just now"
    mins < 60 -> "${mins}m ago"
    hours < 24 -> "${hours}h ago"
    else -> "${days}d ago"
  }
}

@Composable
fun NeonPerformanceGauge(
  score: Int,
  centerTitle: String,
  statusLabel: String,
  isBusy: Boolean,
  modifier: Modifier = Modifier,
) {
  val animatedFraction by animateFloatAsState(
    targetValue = (score / 100f).coerceIn(0f, 1f),
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioNoBouncy,
      stiffness = Spring.StiffnessLow,
    ),
    label = "neon_gauge_arc",
  )

  val statusColor = when {
    score >= 75 -> StatusNeonOptimal
    score >= 50 -> StatusElectricActive
    score >= 30 -> StatusThermalWarm
    else -> StatusThermalCritical
  }
  val secondaryColor = MaterialTheme.colorScheme.secondary
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

  Box(
    modifier = modifier.size(164.dp),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(164.dp)) {
      val strokeWidth = 13.dp.toPx()
      val inset = strokeWidth / 2f
      val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
      val topLeft = Offset(inset, inset)

      drawArc(
        color = trackColor,
        startAngle = 138f,
        sweepAngle = 264f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      drawArc(
        brush = Brush.sweepGradient(
          colors = listOf(secondaryColor, statusColor, secondaryColor),
        ),
        startAngle = 138f,
        sweepAngle = 264f * animatedFraction,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = centerTitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = if (isBusy) "…" else "$score",
        style = MaterialTheme.typography.displayMedium.copy(
          fontFamily = JetBrainsMono,
          fontWeight = FontWeight.Bold,
        ),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = statusLabel,
        style = MaterialTheme.typography.labelSmall,
        color = statusColor,
      )
    }
  }
}

@Composable
fun TelemetryTileCard(
  title: String,
  primaryValue: String,
  subtitle: String,
  progress: Float?,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  OutlinedCard(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.outlinedCardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          shape = RoundedCornerShape(9.dp),
          color = accentColor.copy(alpha = 0.14f),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier
              .padding(6.dp)
              .size(16.dp),
          )
        }
      }

      Text(
        text = primaryValue,
        style = MaterialTheme.typography.titleLarge.copy(
          fontFamily = JetBrainsMono,
          fontWeight = FontWeight.Bold,
        ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (progress != null) {
        val animatedProgress by animateFloatAsState(
          targetValue = progress.coerceIn(0f, 1f),
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "tile_progress",
        )
        LinearProgressIndicator(
          progress = { animatedProgress },
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp),
          color = accentColor,
          trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
          strokeCap = StrokeCap.Round,
        )
      }

      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

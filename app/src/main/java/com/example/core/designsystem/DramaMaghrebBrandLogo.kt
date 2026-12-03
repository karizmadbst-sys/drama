package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RoyalGold

@Composable
fun DramaMaghrebLogo(
  modifier: Modifier = Modifier,
  emblemSize: Dp = 32.dp,
  showTagline: Boolean = false,
  tagline: String = "",
) {
  // Brand wordmark always renders LTR so "DRAMA MAGHREB" preserves exact reading order.
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      modifier = modifier,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      DramaMaghrebEmblem(modifier = Modifier.size(emblemSize))
      Column {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = "DRAMA",
            fontFamily = PlayfairDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            letterSpacing = 1.4.sp,
            color = ChampagneGold,
          )
          Text(
            text = "MAGHREB",
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 2.2.sp,
            color = IvoryText,
          )
        }
        if (showTagline && tagline.isNotBlank()) {
          Text(
            text = tagline,
            style = MaterialTheme.typography.labelSmall,
            color = RoyalGold.copy(alpha = 0.85f),
          )
        }
      }
    }
  }
}

@Composable
fun DramaMaghrebEmblem(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    // Outer Moroccan Moorish keyhole arch frame
    val archPath = Path().apply {
      moveTo(w * 0.18f, h * 0.90f)
      lineTo(w * 0.18f, h * 0.48f)
      cubicTo(
        w * 0.14f, h * 0.28f,
        w * 0.30f, h * 0.10f,
        w * 0.50f, h * 0.08f,
      )
      cubicTo(
        w * 0.70f, h * 0.10f,
        w * 0.86f, h * 0.28f,
        w * 0.82f, h * 0.48f,
      )
      lineTo(w * 0.82f, h * 0.90f)
      close()
    }

    drawPath(
      path = archPath,
      brush = Brush.linearGradient(
        colors = listOf(BurgundyPrimary, BurgundyDeep),
        start = Offset(0f, 0f),
        end = Offset(w, h),
      ),
    )

    drawPath(
      path = archPath,
      brush = Brush.linearGradient(
        colors = listOf(ChampagneGold, RoyalGold),
        start = Offset(0f, 0f),
        end = Offset(w, h),
      ),
      style = Stroke(width = w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Cinema play prism inside the arch
    val playPath = Path().apply {
      moveTo(w * 0.41f, h * 0.37f)
      lineTo(w * 0.67f, h * 0.53f)
      lineTo(w * 0.41f, h * 0.69f)
      close()
    }
    drawPath(
      path = playPath,
      brush = Brush.linearGradient(
        colors = listOf(ChampagneGold, RoyalGold),
      ),
    )
  }
}

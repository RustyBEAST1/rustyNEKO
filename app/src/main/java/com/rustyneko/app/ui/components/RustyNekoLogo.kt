package com.rustyneko.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Minimal, geometric cat-inspired emblem for rustyNEKO.
 */
@Composable
fun RustyNekoEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Outer sleek cat head & ears silhouette
        val silhouette = Path().apply {
            moveTo(w * 0.18f, h * 0.80f)
            lineTo(w * 0.14f, h * 0.44f)
            lineTo(w * 0.20f, h * 0.14f)
            lineTo(w * 0.39f, h * 0.30f)
            lineTo(w * 0.61f, h * 0.30f)
            lineTo(w * 0.80f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.44f)
            lineTo(w * 0.82f, h * 0.80f)
            quadraticTo(w * 0.50f, h * 0.94f, w * 0.18f, h * 0.80f)
            close()
        }

        drawPath(
            path = silhouette,
            brush = Brush.linearGradient(
                colors = listOf(primaryColor.copy(alpha = 0.22f), primaryColor.copy(alpha = 0.06f)),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
        )
        drawPath(
            path = silhouette,
            color = secondaryColor,
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Minimalist slanted eyes
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.32f, h * 0.54f),
            end = Offset(w * 0.43f, h * 0.59f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.68f, h * 0.54f),
            end = Offset(w * 0.57f, h * 0.59f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun RustyNekoWordmark(
    modifier: Modifier = Modifier,
    iconSize: Dp = 26.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RustyNekoEmblem(size = iconSize)
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Medium,
                    ),
                ) {
                    append("rusty")
                }
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                ) {
                    append("NEKO")
                }
            },
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

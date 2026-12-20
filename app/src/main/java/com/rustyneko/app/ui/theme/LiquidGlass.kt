package com.rustyneko.app.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class LiquidGlassTokens(
    val isDark: Boolean,
    val surfaceFill: Color,
    val elevatedFill: Color,
    val subtleFill: Color,
    val specularStart: Color,
    val specularEnd: Color,
    val borderColor: Color,
    val shadowColor: Color,
    val ambientTint: Color,
)

val LocalLiquidGlass = staticCompositionLocalOf {
    LiquidGlassTokens(
        isDark = true,
        surfaceFill = Color(0x99161A24),
        elevatedFill = Color(0xBA1E2432),
        subtleFill = Color(0x6612151C),
        specularStart = Color(0x42FFFFFF),
        specularEnd = Color(0x0AFFFFFF),
        borderColor = Color(0x2BFFFFFF),
        shadowColor = Color(0x66000000),
        ambientTint = Color(0x26FF5A79),
    )
}

@Composable
fun rememberLiquidGlassTokens(
    isDark: Boolean = isSystemInDarkTheme(),
    ambientAccent: Color = MaterialTheme.colorScheme.primary,
): LiquidGlassTokens {
    return if (isDark) {
        LiquidGlassTokens(
            isDark = true,
            surfaceFill = Color(0xA6141822),
            elevatedFill = Color(0xCC1D2332),
            subtleFill = Color(0x7010131B),
            specularStart = Color(0x48FFFFFF),
            specularEnd = Color(0x08FFFFFF),
            borderColor = Color(0x2EFFFFFF),
            shadowColor = Color(0x88000000),
            ambientTint = ambientAccent.copy(alpha = 0.16f),
        )
    } else {
        LiquidGlassTokens(
            isDark = false,
            surfaceFill = Color(0xCCFFFFFF),
            elevatedFill = Color(0xE8FFFFFF),
            subtleFill = Color(0x99F7F5F2),
            specularStart = Color(0xB3FFFFFF),
            specularEnd = Color(0x22FFFFFF),
            borderColor = Color(0x2414161B),
            shadowColor = Color(0x1E14161B),
            ambientTint = ambientAccent.copy(alpha = 0.11f),
        )
    }
}

/**
 * Applies a Compose-native Liquid Glass surface:
 * - Layered translucent fill + subtle ambient tint
 * - Top-left specular reflection edge highlight
 * - Soft depth shadow without expensive per-frame RenderEffect blur
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    tint: Color? = null,
    elevation: Dp = if (elevated) 10.dp else 4.dp,
): Modifier = composed {
    val tokens = LocalLiquidGlass.current
    val baseFill = if (elevated) tokens.elevatedFill else tokens.surfaceFill
    val effectiveTint = tint?.copy(alpha = if (tokens.isDark) 0.18f else 0.12f) ?: tokens.ambientTint
    val borderBrush = Brush.linearGradient(
        colors = listOf(tokens.specularStart, tokens.borderColor, tokens.specularEnd),
        start = Offset.Zero,
        end = Offset(600f, 600f),
    )

    this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = tokens.shadowColor,
            spotColor = tokens.shadowColor,
        )
        .clip(shape)
        .background(baseFill, shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    effectiveTint,
                    Color.Transparent,
                ),
            ),
            shape = shape,
        )
        .drawWithContent {
            drawContent()
            // Subtle top-edge inner reflection
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        tokens.specularStart,
                        Color.Transparent,
                    ),
                ),
                start = Offset(size.width * 0.08f, 1.dp.toPx()),
                end = Offset(size.width * 0.92f, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )
        }
        .border(BorderStroke(1.dp, borderBrush), shape)
}

fun supportsNativeBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
@ReadOnlyComposable
fun contrastTextOn(background: Color): Color =
    if (background.luminance() > 0.45f) Color(0xFF12151C) else Color(0xFFF6F7FB)

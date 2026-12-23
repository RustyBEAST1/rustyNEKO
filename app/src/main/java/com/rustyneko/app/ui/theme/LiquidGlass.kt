package com.rustyneko.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.GlassIntensity

@Immutable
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
    val showBorderHighlight: Boolean = true,
    val showDepthShadow: Boolean = true,
    val simplified: Boolean = false,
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
    isAmoled: Boolean = false,
    ambientAccent: Color = MaterialTheme.colorScheme.primary,
    appearance: AppearanceSettings = LocalAppearanceSettings.current,
): LiquidGlassTokens {
    val opacityScale = appearance.glassOpacity.coerceIn(0.25f, 1.0f)
    val intensityMultiplier = when (appearance.glassIntensity) {
        GlassIntensity.SIMPLIFIED -> 0.0f
        GlassIntensity.SUBTLE -> 0.65f
        GlassIntensity.BALANCED -> 1.0f
        GlassIntensity.RICH -> 1.35f
    }
    val simplified = appearance.glassIntensity == GlassIntensity.SIMPLIFIED

    return if (isDark) {
        val baseSurface = if (isAmoled) Color(0xFF0A0B0F) else Color(0xFF141822)
        val elevatedBase = if (isAmoled) Color(0xFF12151E) else Color(0xFF1D2332)
        LiquidGlassTokens(
            isDark = true,
            surfaceFill = baseSurface.copy(alpha = (0.68f * opacityScale + 0.14f).coerceIn(0.35f, 0.96f)),
            elevatedFill = elevatedBase.copy(alpha = (0.78f * opacityScale + 0.14f).coerceIn(0.45f, 0.98f)),
            subtleFill = baseSurface.copy(alpha = (0.48f * opacityScale).coerceIn(0.20f, 0.85f)),
            specularStart = Color.White.copy(alpha = (0.28f * intensityMultiplier).coerceIn(0f, 0.50f)),
            specularEnd = Color.White.copy(alpha = (0.04f * intensityMultiplier).coerceIn(0f, 0.12f)),
            borderColor = Color.White.copy(alpha = if (simplified) 0.10f else (0.18f * intensityMultiplier).coerceIn(0.06f, 0.32f)),
            shadowColor = Color(0x88000000),
            ambientTint = ambientAccent.copy(alpha = (appearance.backgroundTintStrength * 0.55f * intensityMultiplier).coerceIn(0f, 0.30f)),
            showBorderHighlight = appearance.glassBorderHighlight && !simplified,
            showDepthShadow = appearance.glassDepthShadow && !simplified,
            simplified = simplified,
        )
    } else {
        LiquidGlassTokens(
            isDark = false,
            surfaceFill = Color.White.copy(alpha = (0.72f * opacityScale + 0.18f).coerceIn(0.45f, 0.97f)),
            elevatedFill = Color.White.copy(alpha = (0.82f * opacityScale + 0.15f).coerceIn(0.55f, 0.99f)),
            subtleFill = Color(0xFFF7F5F2).copy(alpha = (0.60f * opacityScale).coerceIn(0.30f, 0.90f)),
            specularStart = Color.White.copy(alpha = (0.65f * intensityMultiplier).coerceIn(0f, 0.85f)),
            specularEnd = Color.White.copy(alpha = (0.14f * intensityMultiplier).coerceIn(0f, 0.25f)),
            borderColor = Color(0xFF14161B).copy(alpha = if (simplified) 0.10f else (0.14f * intensityMultiplier).coerceIn(0.06f, 0.24f)),
            shadowColor = Color(0x1E14161B),
            ambientTint = ambientAccent.copy(alpha = (appearance.backgroundTintStrength * 0.40f * intensityMultiplier).coerceIn(0f, 0.20f)),
            showBorderHighlight = appearance.glassBorderHighlight && !simplified,
            showDepthShadow = appearance.glassDepthShadow && !simplified,
            simplified = simplified,
        )
    }
}

/**
 * Compose-native Liquid Glass surface modifier driven by [AppearanceSettings].
 * Implemented via [ModifierNodeElement] + [DrawModifierNode] to eliminate `composed`
 * subcomposition overhead and cache gradient brushes across frames.
 */
fun Modifier.liquidGlass(
    shape: Shape? = null,
    elevated: Boolean = false,
    tint: Color? = null,
    elevation: Dp = if (elevated) 10.dp else 4.dp,
): Modifier {
    val base = if (shape != null) this.clip(shape) else this
    return base.then(LiquidGlassElement(shape = shape, elevated = elevated, tint = tint, elevation = elevation))
}

private data class LiquidGlassElement(
    val shape: Shape?,
    val elevated: Boolean,
    val tint: Color?,
    val elevation: Dp,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create(): LiquidGlassNode = LiquidGlassNode(shape, elevated, tint, elevation)

    override fun update(node: LiquidGlassNode) {
        node.shape = shape
        node.elevated = elevated
        node.tint = tint
        node.elevation = elevation
        node.invalidateCache()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
        properties["elevated"] = elevated
        properties["tint"] = tint
        properties["elevation"] = elevation
    }
}

private class LiquidGlassNode(
    var shape: Shape?,
    var elevated: Boolean,
    var tint: Color?,
    var elevation: Dp,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private var cachedTokens: LiquidGlassTokens? = null
    private var cachedTintColor: Color? = null
    private var cachedBorderBrush: Brush? = null
    private var cachedTintBrush: Brush? = null
    private var cachedSpecularBrush: Brush? = null
    private var cachedSize: Size = Size.Unspecified
    private var cachedShape: Shape? = null
    private var cachedOutline: Outline? = null
    private var cachedClipPath: Path? = null

    fun invalidateCache() {
        cachedTokens = null
        cachedTintBrush = null
        cachedOutline = null
        cachedClipPath = null
    }

    override fun ContentDrawScope.draw() {
        val tokens = currentValueOf(LocalLiquidGlass)
        val dims = currentValueOf(LocalAppDimensions)
        val resolvedShape = shape ?: RoundedCornerShape(dims.cardCornerRadius)
        val baseFill = if (elevated) tokens.elevatedFill else tokens.surfaceFill
        val effectiveTint = if (tokens.simplified) {
            Color.Transparent
        } else {
            tint?.copy(alpha = if (tokens.isDark) 0.18f else 0.12f) ?: tokens.ambientTint
        }

        if (cachedTokens != tokens) {
            cachedTokens = tokens
            cachedBorderBrush = Brush.linearGradient(
                colors = listOf(tokens.specularStart, tokens.borderColor, tokens.specularEnd),
                start = Offset.Zero,
                end = Offset(600f, 600f),
            )
            cachedSpecularBrush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, tokens.specularStart, Color.Transparent),
            )
        }
        if (cachedTintColor != effectiveTint) {
            cachedTintColor = effectiveTint
            cachedTintBrush = if (effectiveTint != Color.Transparent) {
                Brush.verticalGradient(colors = listOf(effectiveTint, Color.Transparent))
            } else {
                null
            }
        }
        if (cachedSize != size || cachedShape != resolvedShape || cachedOutline == null) {
            cachedSize = size
            cachedShape = resolvedShape
            val outline = resolvedShape.createOutline(size, layoutDirection, this)
            cachedOutline = outline
            cachedClipPath = if (shape == null) {
                when (outline) {
                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                    is Outline.Generic -> outline.path
                    is Outline.Rectangle -> null
                }
            } else {
                null
            }
        }

        val outline = cachedOutline!!
        val clipPath = cachedClipPath
        if (clipPath != null) {
            clipPath(clipPath) { this@draw.drawGlass(outline, baseFill, tokens) }
        } else if (shape == null) {
            clipRect { this@draw.drawGlass(outline, baseFill, tokens) }
        } else {
            drawGlass(outline, baseFill, tokens)
        }
    }

    private fun ContentDrawScope.drawGlass(
        outline: Outline,
        baseFill: Color,
        tokens: LiquidGlassTokens,
    ) {
        drawOutline(outline = outline, color = baseFill)
        cachedTintBrush?.let { brush ->
            drawOutline(outline = outline, brush = brush)
        }
        drawContent()
        if (tokens.showBorderHighlight) {
            val y = 1.dp.toPx()
            cachedSpecularBrush?.let { specBrush ->
                drawLine(
                    brush = specBrush,
                    start = Offset(size.width * 0.08f, y),
                    end = Offset(size.width * 0.92f, y),
                    strokeWidth = y,
                )
            }
            cachedBorderBrush?.let { borderBrush ->
                drawOutline(
                    outline = outline,
                    brush = borderBrush,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        } else {
            drawOutline(
                outline = outline,
                color = tokens.borderColor,
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }
    }
}

fun supportsNativeBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
@ReadOnlyComposable
fun contrastTextOn(background: Color): Color =
    if (background.luminance() > 0.45f) Color(0xFF12151C) else Color(0xFFF6F7FB)

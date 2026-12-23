package com.rustyneko.app.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rustyneko.app.data.artwork.BetterPosterRepository
import com.rustyneko.app.domain.model.AnimationIntensity
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.FontWeightPreset
import com.rustyneko.app.domain.model.LayoutDensity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

val LocalAppearanceSettings = staticCompositionLocalOf { AppearanceSettings() }
val LocalAppSpacing = staticCompositionLocalOf { AppSpacing() }
val LocalAppDimensions = staticCompositionLocalOf { AppDimensions() }
val LocalPosterRepository = staticCompositionLocalOf<BetterPosterRepository?> { null }

@Immutable
data class AppSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 14.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 28.dp,
    val screenHorizontal: Dp = 20.dp,
    val sectionGap: Dp = 20.dp,
    val cardGap: Dp = 14.dp,
) {
    companion object {
        fun forDensity(density: LayoutDensity): AppSpacing = when (density) {
            LayoutDensity.COMPACT -> AppSpacing(
                xs = 3.dp,
                sm = 6.dp,
                md = 10.dp,
                lg = 16.dp,
                xl = 22.dp,
                screenHorizontal = 16.dp,
                sectionGap = 14.dp,
                cardGap = 10.dp,
            )

            LayoutDensity.COMFORTABLE -> AppSpacing()

            LayoutDensity.SPACIOUS -> AppSpacing(
                xs = 6.dp,
                sm = 10.dp,
                md = 18.dp,
                lg = 24.dp,
                xl = 34.dp,
                screenHorizontal = 22.dp,
                sectionGap = 26.dp,
                cardGap = 18.dp,
            )
        }
    }
}

@Immutable
data class AppDimensions(
    val cardCornerRadius: Dp = 20.dp,
    val posterWidth: Dp = 140.dp,
    val posterAspectRatio: Float = 0.67f,
    val heroHeight: Dp = 268.dp,
    val bottomBarClearance: Dp = 110.dp,
) {
    companion object {
        fun from(settings: AppearanceSettings): AppDimensions = AppDimensions(
            cardCornerRadius = settings.cardCornerRadiusDp.dp,
            posterWidth = settings.posterSize.widthDp.dp,
            posterAspectRatio = settings.posterAspectRatio.ratio,
            heroHeight = when (settings.layoutDensity) {
                LayoutDensity.COMPACT -> 232.dp
                LayoutDensity.COMFORTABLE -> 268.dp
                LayoutDensity.SPACIOUS -> 300.dp
            },
        )
    }
}

object AppMotion {
    fun isReducedMotion(): Boolean = !ValueAnimator.areAnimatorsEnabled()

    fun duration(baseMillis: Int, settings: AppearanceSettings): Int {
        if (isReducedMotion() || settings.reducedMotionOverride) return 0
        return when (settings.animationIntensity) {
            AnimationIntensity.REDUCED -> (baseMillis * 0.45f).toInt()
            AnimationIntensity.BALANCED -> (baseMillis * 0.8f).toInt()
            AnimationIntensity.FLUID -> baseMillis
        }
    }

    fun <T> standardTween(durationMillis: Int = 320): TweenSpec<T> =
        tween(
            durationMillis = if (isReducedMotion()) 0 else durationMillis,
            easing = FastOutSlowInEasing,
        )
}

@Composable
fun rememberReducedMotion(): Boolean {
    val settings = LocalAppearanceSettings.current
    return remember(settings.reducedMotionOverride, settings.animationIntensity) {
        AppMotion.isReducedMotion() || settings.reducedMotionOverride || settings.animationIntensity == AnimationIntensity.REDUCED
    }
}

fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.97f,
): Modifier = this.then(PressScaleElement(interactionSource, targetScale))

private data class PressScaleElement(
    val interactionSource: MutableInteractionSource,
    val targetScale: Float,
) : ModifierNodeElement<PressScaleNode>() {
    override fun create(): PressScaleNode = PressScaleNode(interactionSource, targetScale)

    override fun update(node: PressScaleNode) {
        node.updateParams(interactionSource, targetScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressScale"
        properties["targetScale"] = targetScale
    }
}

private class PressScaleNode(
    private var interactionSource: MutableInteractionSource,
    private var targetScale: Float,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val scaleAnim = Animatable(1f)
    private var collectJob: Job? = null

    override fun onAttach() {
        restartCollection()
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    fun updateParams(newSource: MutableInteractionSource, newTargetScale: Float) {
        targetScale = newTargetScale
        if (interactionSource !== newSource) {
            interactionSource = newSource
            if (isAttached) restartCollection()
        }
    }

    private fun restartCollection() {
        collectJob?.cancel()
        collectJob = coroutineScope.launch {
            var animJob: Job? = null
            interactionSource.interactions.collect { interaction ->
                val settings = currentValueOf(LocalAppearanceSettings)
                val reduced = AppMotion.isReducedMotion() ||
                    settings.reducedMotionOverride ||
                    settings.animationIntensity == AnimationIntensity.REDUCED
                when (interaction) {
                    is PressInteraction.Press -> {
                        animJob?.cancel()
                        if (reduced) {
                            scaleAnim.snapTo(1f)
                            invalidateDraw()
                        } else {
                            animJob = launch {
                                scaleAnim.animateTo(
                                    targetValue = targetScale,
                                    animationSpec = tween(140, easing = FastOutSlowInEasing),
                                ) { invalidateDraw() }
                            }
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        animJob?.cancel()
                        if (scaleAnim.value != 1f) {
                            animJob = launch {
                                scaleAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(140, easing = FastOutSlowInEasing),
                                ) { invalidateDraw() }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val currentScale = scaleAnim.value
        if (currentScale == 1f) {
            drawContent()
        } else {
            scale(scaleX = currentScale, scaleY = currentScale) {
                this@draw.drawContent()
            }
        }
    }
}

object AppShapes {
    fun from(radiusDp: Int): Shapes {
        val r = radiusDp.coerceIn(8, 28)
        return Shapes(
            extraSmall = RoundedCornerShape((r * 0.45f).dp),
            small = RoundedCornerShape((r * 0.65f).dp),
            medium = RoundedCornerShape(r.dp),
            large = RoundedCornerShape((r + 6).dp),
            extraLarge = RoundedCornerShape((r + 12).dp),
        )
    }
}

object AppTypography {
    fun from(settings: AppearanceSettings): Typography {
        val scale = settings.fontScale.coerceIn(0.85f, 1.25f)
        val baseWeight = when (settings.fontWeightPreset) {
            FontWeightPreset.LIGHT -> FontWeight.Light
            FontWeightPreset.REGULAR -> FontWeight.Normal
            FontWeightPreset.MEDIUM -> FontWeight.Medium
            FontWeightPreset.BOLD -> FontWeight.SemiBold
        }
        val titleWeight = when (settings.fontWeightPreset) {
            FontWeightPreset.LIGHT -> FontWeight.Medium
            FontWeightPreset.REGULAR -> FontWeight.SemiBold
            FontWeightPreset.MEDIUM -> FontWeight.Bold
            FontWeightPreset.BOLD -> FontWeight.ExtraBold
        }
        val lineScale = when (settings.layoutDensity) {
            LayoutDensity.COMPACT -> 0.94f
            LayoutDensity.COMFORTABLE -> 1.0f
            LayoutDensity.SPACIOUS -> 1.08f
        }

        fun spScaled(base: Float) = (base * scale).sp
        fun lineScaled(base: Float) = (base * scale * lineScale).sp

        return Typography(
            displayLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(34f),
                lineHeight = lineScaled(40f),
                letterSpacing = (-0.7).sp,
            ),
            headlineLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(26f),
                lineHeight = lineScaled(32f),
                letterSpacing = (-0.3).sp,
            ),
            headlineMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(22f),
                lineHeight = lineScaled(28f),
                letterSpacing = (-0.2).sp,
            ),
            headlineSmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(18f),
                lineHeight = lineScaled(24f),
            ),
            titleLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(18f),
                lineHeight = lineScaled(24f),
            ),
            titleMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = titleWeight,
                fontSize = spScaled(15f),
                lineHeight = lineScaled(20f),
            ),
            titleSmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = spScaled(13f),
                lineHeight = lineScaled(18f),
            ),
            bodyLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = baseWeight,
                fontSize = spScaled(15f),
                lineHeight = lineScaled(22f),
            ),
            bodyMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = baseWeight,
                fontSize = spScaled(14f),
                lineHeight = lineScaled(20f),
            ),
            bodySmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = baseWeight,
                fontSize = spScaled(12f),
                lineHeight = lineScaled(16f),
            ),
            labelLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = spScaled(13f),
                lineHeight = lineScaled(18f),
            ),
            labelMedium = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = spScaled(11f),
                lineHeight = lineScaled(15f),
            ),
            labelSmall = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = spScaled(10f),
                lineHeight = lineScaled(14f),
            ),
        )
    }
}

object AppColors {
    val AmoledBackground = Color(0xFF000000)
    val AmoledSurface = Color(0xFF08090C)
    val AmoledSurfaceVariant = Color(0xFF111319)
    val AmoledSurfaceElevated = Color(0xFF161922)
}

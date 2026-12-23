package com.rustyneko.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rustyneko.app.R
import com.rustyneko.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimal, geometric cat-inspired emblem for rustyNEKO.
 * Supports optional blink and smirk progress lambdas so the exact same signature cat
 * can be rendered statically or animated without extra recompositions.
 */
@Composable
fun RustyNekoEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.onBackground,
    contentDescription: String? = null,
    alpha: Float = 1f,
    blinkProgress: () -> Float = { 0f },
    smirkProgress: () -> Float = { 1f },
) {
    Image(
        painter = painterResource(id = R.drawable.rustyneko_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.dp, primaryColor.copy(alpha = 0.45f * alpha), CircleShape)
            .graphicsLayer { this.alpha = alpha },
    )
}

@Composable
private fun RustyNekoAnimatedCatCanvas(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.onBackground,
    contentDescription: String? = null,
    alpha: Float = 1f,
    blinkProgress: () -> Float = { 0f },
    smirkProgress: () -> Float = { 1f },
) {
    Canvas(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        val w = this.size.width
        val h = this.size.height
        val blink = blinkProgress().coerceIn(0f, 1f)
        val smirk = smirkProgress().coerceIn(0f, 1f)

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
                colors = listOf(
                    primaryColor.copy(alpha = 0.24f * alpha),
                    primaryColor.copy(alpha = 0.06f * alpha),
                ),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
        )

        // Inner ear geometric accent triangles (matching rustyNEKO 2.0 crest)
        val leftInnerEar = Path().apply {
            moveTo(w * 0.24f, h * 0.41f)
            lineTo(w * 0.23f, h * 0.23f)
            lineTo(w * 0.35f, h * 0.33f)
            close()
        }
        val rightInnerEar = Path().apply {
            moveTo(w * 0.76f, h * 0.41f)
            lineTo(w * 0.77f, h * 0.23f)
            lineTo(w * 0.65f, h * 0.33f)
            close()
        }
        drawPath(path = leftInnerEar, color = primaryColor.copy(alpha = 0.75f * alpha))
        drawPath(path = rightInnerEar, color = primaryColor.copy(alpha = 0.75f * alpha))

        drawPath(
            path = silhouette,
            color = secondaryColor.copy(alpha = secondaryColor.alpha * alpha),
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Minimalist slanted eyes with natural blink interpolation
        val eyeColor = primaryColor.copy(alpha = primaryColor.alpha * alpha)
        val eyeStroke = w * (0.08f - 0.025f * blink)
        val leftStartY = h * (0.51f + 0.075f * blink)
        val leftEndY = h * (0.56f + 0.025f * blink)
        val rightStartY = h * (0.51f + 0.075f * blink)
        val rightEndY = h * (0.56f + 0.025f * blink)

        drawLine(
            color = eyeColor,
            start = Offset(w * 0.31f, leftStartY),
            end = Offset(w * 0.43f, leftEndY),
            strokeWidth = eyeStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = eyeColor,
            start = Offset(w * 0.69f, rightStartY),
            end = Offset(w * 0.57f, rightEndY),
            strokeWidth = eyeStroke,
            cap = StrokeCap.Round,
        )

        // Subtle, clearly visible smirking expression
        if (smirk > 0.01f) {
            val smirkLift = 0.045f * smirk
            val smirkPath = Path().apply {
                moveTo(w * 0.43f, h * 0.70f)
                quadraticTo(
                    w * 0.52f,
                    h * (0.725f + 0.01f * smirk),
                    w * 0.59f,
                    h * (0.70f - smirkLift),
                )
            }
            drawPath(
                path = smirkPath,
                color = secondaryColor.copy(alpha = 0.85f * alpha * smirk),
                style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * Reusable animated rustyNEKO cat. When [useSharedClock] is true (default for loading states),
 * it drives its blink from [SharedShimmerClock] so multiple loading posters share one clock.
 */
@Composable
fun AnimatedRustyNekoCat(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.onBackground,
    alpha: Float = 1f,
    useSharedClock: Boolean = true,
    contentDescription: String? = null,
) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion || !useSharedClock) {
        RustyNekoEmblem(
            modifier = modifier,
            size = size,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            contentDescription = contentDescription,
            alpha = alpha,
            blinkProgress = { 0f },
            smirkProgress = { 1f },
        )
        return
    }

    DisposableEffect(Unit) {
        SharedShimmerClock.register()
        onDispose { SharedShimmerClock.unregister() }
    }

    RustyNekoAnimatedCatCanvas(
        modifier = modifier,
        size = size,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        contentDescription = contentDescription,
        alpha = alpha,
        blinkProgress = {
            val cycleMs = SharedShimmerClock.elapsedMs.longValue % 2600L
            when {
                cycleMs < 2380L -> 0f
                cycleMs < 2490L -> (cycleMs - 2380L) / 110f
                else -> (2600L - cycleMs) / 110f
            }
        },
        smirkProgress = { 1f },
    )
}

/**
 * Non-blocking opening animation featuring the signature rustyNEKO cat (~1.25s total).
 */
@Composable
fun RustyNekoOpeningOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) {
        LaunchedEffect(Unit) { onFinished() }
        return
    }

    val overlayAlpha = remember { Animatable(1f) }
    val catScale = remember { Animatable(0.88f) }
    val blinkAnim = remember { Animatable(0f) }
    val smirkAnim = remember { Animatable(0.25f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            catScale.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140L)
            textAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
        delay(320L)
        blinkAnim.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
        blinkAnim.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
        smirkAnim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        delay(220L)
        overlayAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            RustyNekoEmblem(
                size = 86.dp,
                primaryColor = primary,
                secondaryColor = MaterialTheme.colorScheme.onBackground,
                contentDescription = "rustyNEKO opening emblem",
                blinkProgress = { blinkAnim.value },
                smirkProgress = { smirkAnim.value },
                modifier = Modifier.graphicsLayer {
                    scaleX = catScale.value
                    scaleY = catScale.value
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = textAlpha.value },
            ) {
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
                                color = primary,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                        ) {
                            append("NEKO")
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your anime. Your journey.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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

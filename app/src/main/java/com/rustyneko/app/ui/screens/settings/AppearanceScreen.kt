package com.rustyneko.app.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.AnimationIntensity
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.AppearanceStyle
import com.rustyneko.app.domain.model.BackgroundStyle
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.FontWeightPreset
import com.rustyneko.app.domain.model.GlassIntensity
import com.rustyneko.app.domain.model.GridColumns
import com.rustyneko.app.domain.model.LayoutDensity
import com.rustyneko.app.domain.model.NavBarStyle
import com.rustyneko.app.domain.model.PosterAspectRatio
import com.rustyneko.app.domain.model.PosterSize
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.liquidGlass
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    viewModel: AppearanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = state.settings
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Appearance", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Applied immediately across rustyNEKO",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Live Preview
        item(key = "preview") {
            LiveAppearancePreview(settings = s)
        }

        // 1. THEME
        item(key = "cat_theme") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExtendedThemeMode.entries.forEach { mode ->
                            GlassPillChip(
                                label = mode.label,
                                selected = s.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                            )
                        }
                    }
                }
            }
        }

        // 2. COLOUR
        item(key = "cat_colour") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Colour", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            val swatch = if (palette == AccentPalette.CUSTOM) {
                                Color(s.customAccentArgb.toInt())
                            } else {
                                Color(palette.darkHex.toInt())
                            }
                            GlassPillChip(
                                label = palette.label,
                                selected = s.accentPalette == palette,
                                onClick = { viewModel.setAccentPalette(palette) },
                                accentColor = swatch,
                            )
                        }
                    }
                    if (s.accentPalette == AccentPalette.CUSTOM) {
                        CustomAccentPicker(
                            currentArgb = s.customAccentArgb,
                            onSelectArgb = viewModel::setCustomAccentArgb,
                        )
                    }
                }
            }
        }

        // 3. STYLE
        item(key = "cat_style") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearanceStyle.entries.forEach { preset ->
                            GlassPillChip(
                                label = preset.label,
                                selected = s.style == preset,
                                onClick = { viewModel.setStylePreset(preset) },
                            )
                        }
                    }
                    Text(
                        text = s.style.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 4. LAYOUT
        item(key = "cat_layout") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LayoutDensity.entries.forEach { density ->
                            GlassPillChip(
                                label = density.label,
                                selected = s.layoutDensity == density,
                                onClick = { viewModel.setLayoutDensity(density) },
                            )
                        }
                    }
                    Text("Poster Size", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PosterSize.entries.forEach { size ->
                            GlassPillChip(
                                label = size.label,
                                selected = s.posterSize == size,
                                onClick = { viewModel.setPosterSize(size) },
                            )
                        }
                    }
                }
            }
        }

        // Restore Defaults / Previous
        item(key = "actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.canRestorePrevious) {
                    OutlinedButton(
                        onClick = viewModel::restorePrevious,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore Previous")
                    }
                }
                OutlinedButton(
                    onClick = viewModel::resetAll,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore Defaults")
                }
            }
        }

        // Expandable ADVANCED Section (Collapsed by Default)
        item(key = "advanced") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { advancedExpanded = !advancedExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Advanced", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Glass, typography, motion, navigation & home sections",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (advancedExpanded) "Collapse" else "Expand",
                        )
                    }

                    AnimatedVisibility(
                        visible = advancedExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SectionHeaderWithReset("Glass & Surfaces", onReset = viewModel::resetGlass)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassIntensity.entries.forEach { intensity ->
                                    GlassPillChip(
                                        label = intensity.label,
                                        selected = s.glassIntensity == intensity,
                                        onClick = { viewModel.setGlassIntensity(intensity) },
                                    )
                                }
                            }
                            LabeledSlider(
                                label = "Glass Opacity",
                                value = s.glassOpacity,
                                valueRange = 0.35f..1.0f,
                                valueText = "${(s.glassOpacity * 100).roundToInt()}%",
                                onValueChange = viewModel::setGlassOpacity,
                            )
                            LabeledSlider(
                                label = "Corner Radius",
                                value = s.cardCornerRadiusDp.toFloat(),
                                valueRange = 8f..28f,
                                valueText = "${s.cardCornerRadiusDp} dp",
                                onValueChange = { viewModel.setCardCornerRadius(it.roundToInt()) },
                            )
                            LabeledSwitch(
                                title = "Border Highlights",
                                subtitle = "Subtle specular top reflection",
                                checked = s.glassBorderHighlight,
                                onCheckedChange = viewModel::setGlassBorderHighlight,
                            )
                            LabeledSwitch(
                                title = "Surface Depth Shadows",
                                subtitle = "Soft elevation beneath cards",
                                checked = s.glassDepthShadow,
                                onCheckedChange = viewModel::setGlassDepthShadow,
                            )

                            SectionHeaderWithReset("Background & Motion", onReset = viewModel::resetThemeAndColors)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                BackgroundStyle.entries.forEach { style ->
                                    GlassPillChip(
                                        label = style.label,
                                        selected = s.backgroundStyle == style,
                                        onClick = { viewModel.setBackgroundStyle(style) },
                                    )
                                }
                            }
                            LabeledSlider(
                                label = "Background Tint",
                                value = s.backgroundTintStrength,
                                valueRange = 0f..0.6f,
                                valueText = "${(s.backgroundTintStrength * 100).roundToInt()}%",
                                onValueChange = viewModel::setBackgroundTintStrength,
                            )
                            LabeledSwitch(
                                title = "Detail Artwork Ambience",
                                subtitle = "Adapt detail screen lighting to anime artwork",
                                checked = s.dynamicDetailAtmosphere,
                                onCheckedChange = viewModel::setDynamicDetailAtmosphere,
                            )
                            Text("Animation Intensity", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimationIntensity.entries.forEach { anim ->
                                    GlassPillChip(
                                        label = anim.label,
                                        selected = s.animationIntensity == anim,
                                        onClick = { viewModel.setAnimationIntensity(anim) },
                                    )
                                }
                            }
                            LabeledSwitch(
                                title = "Reduced Motion",
                                subtitle = "Use static skeletons and minimal transitions",
                                checked = s.reducedMotionOverride,
                                onCheckedChange = viewModel::setReducedMotionOverride,
                            )

                            SectionHeaderWithReset("Typography & Grid", onReset = viewModel::resetLayoutAndTypography)
                            LabeledSlider(
                                label = "Font Scale",
                                value = s.fontScale,
                                valueRange = 0.85f..1.25f,
                                valueText = "${(s.fontScale * 100).roundToInt()}%",
                                onValueChange = viewModel::setFontScale,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FontWeightPreset.entries.forEach { preset ->
                                    GlassPillChip(
                                        label = preset.label,
                                        selected = s.fontWeightPreset == preset,
                                        onClick = { viewModel.setFontWeightPreset(preset) },
                                    )
                                }
                            }
                            Text("Grid Columns", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GridColumns.entries.forEach { cols ->
                                    GlassPillChip(
                                        label = cols.label,
                                        selected = s.gridColumns == cols,
                                        onClick = { viewModel.setGridColumns(cols) },
                                    )
                                }
                            }
                            Text("Poster Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PosterAspectRatio.entries.forEach { ratio ->
                                    GlassPillChip(
                                        label = ratio.label,
                                        selected = s.posterAspectRatio == ratio,
                                        onClick = { viewModel.setPosterAspectRatio(ratio) },
                                    )
                                }
                            }

                            Text("Navigation Bar", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                NavBarStyle.entries.forEach { style ->
                                    GlassPillChip(
                                        label = style.label,
                                        selected = s.navBarStyle == style,
                                        onClick = { viewModel.setNavBarStyle(style) },
                                    )
                                }
                            }
                            LabeledSwitch(
                                title = "Navigation Labels",
                                subtitle = "Show tab labels under icons",
                                checked = s.showNavLabels,
                                onCheckedChange = viewModel::setShowNavLabels,
                            )

                            Text("Home Sections", style = MaterialTheme.typography.titleSmall)
                            s.homeSections.forEachIndexed { index, section ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = section.type.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (index > 0) {
                                        IconButton(onClick = { viewModel.moveHomeSectionUp(section.type) }) {
                                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Switch(
                                        checked = section.visible,
                                        onCheckedChange = { viewModel.toggleHomeSection(section.type) },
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

@Composable
private fun LiveAppearancePreview(settings: AppearanceSettings) {
    val dims = LocalAppDimensions.current
    GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Preview", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${settings.themeMode.label} • ${settings.style.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .aspectRatio(dims.posterAspectRatio)
                        .liquidGlass(shape = RoundedCornerShape(dims.cardCornerRadius), elevated = true)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                    MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(
                        text = "9.1",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Frieren: Beyond Journey's End",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Ep 18 / 28 • ${settings.layoutDensity.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExpressiveProgressBar(current = 18, total = 28)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {},
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        ) {
                            Text("Track", style = MaterialTheme.typography.labelMedium)
                        }
                        GlassPillChip(label = settings.accentPalette.label, selected = true, onClick = {})
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = if (settings.navBarStyle == NavBarStyle.DOCKED_BAR) RoundedCornerShape(14.dp) else CircleShape,
                        elevated = true,
                    )
                    .padding(vertical = 6.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    "Home" to Icons.Rounded.Home,
                    "Discover" to Icons.Rounded.Explore,
                    "Library" to Icons.Rounded.Bookmark,
                ).forEachIndexed { idx, (label, icon) ->
                    val color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                        if (settings.showNavLabels && settings.navBarStyle != NavBarStyle.COMPACT_ICONS) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomAccentPicker(
    currentArgb: Long,
    onSelectArgb: (Long) -> Unit,
) {
    val currentColor = Color(currentArgb.toInt())
    val swatches = listOf(
        0xFFFF4D6D, 0xFFE11D48, 0xFFFB7185, 0xFFF97316,
        0xFFFACC15, 0xFF10B981, 0xFF06B6D4, 0xFF3B82F6,
        0xFF6366F1, 0xFFA855F7, 0xFFEC4899, 0xFFF8FAFC,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            swatches.take(6).forEach { hex ->
                ColorSwatchCircle(hex = hex, selected = currentArgb == hex, onClick = { onSelectArgb(hex) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            swatches.drop(6).forEach { hex ->
                ColorSwatchCircle(hex = hex, selected = currentArgb == hex, onClick = { onSelectArgb(hex) })
            }
        }
        LabeledSlider(
            label = "Red",
            value = currentColor.red,
            valueRange = 0f..1f,
            valueText = "${(currentColor.red * 255).roundToInt()}",
            onValueChange = { r -> onSelectArgb(currentColor.copy(red = r).toArgb().toLong() and 0xFFFFFFFFL) },
        )
        LabeledSlider(
            label = "Green",
            value = currentColor.green,
            valueRange = 0f..1f,
            valueText = "${(currentColor.green * 255).roundToInt()}",
            onValueChange = { g -> onSelectArgb(currentColor.copy(green = g).toArgb().toLong() and 0xFFFFFFFFL) },
        )
        LabeledSlider(
            label = "Blue",
            value = currentColor.blue,
            valueRange = 0f..1f,
            valueText = "${(currentColor.blue * 255).roundToInt()}",
            onValueChange = { b -> onSelectArgb(currentColor.copy(blue = b).toArgb().toLong() and 0xFFFFFFFFL) },
        )
    }
}

@Composable
private fun ColorSwatchCircle(hex: Long, selected: Boolean, onClick: () -> Unit) {
    val label = "#${hex.toString(16).uppercase().takeLast(6)}"
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                this.selected = selected
                contentDescription = "Color swatch $label"
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(hex.toInt()))
                .then(if (selected) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier),
        )
    }
}

@Composable
private fun SectionHeaderWithReset(title: String, onReset: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onReset) { Text("Reset") }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}

@Composable
private fun LabeledSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

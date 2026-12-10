package com.example.ui

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.*

@Composable
fun SettingsThemeStudioPage(
    viewModel: TrackWiseViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val themeMode by viewModel.themeMode.collectAsState()
    val themeAccent by viewModel.appThemeSelection.collectAsState()
    val amoledDark by viewModel.amoledDarkEnabled.collectAsState()
    val dynamicColor by viewModel.dynamicColorEnabled.collectAsState()
    val fontSize by viewModel.appFontSize.collectAsState()
    val fontStyle by viewModel.appFontStyle.collectAsState()
    val bgType by viewModel.appBgType.collectAsState()
    val bgColorName by viewModel.appBgColor.collectAsState()
    val bgGradientName by viewModel.appBgGradient.collectAsState()
    val bgImageUrl by viewModel.appBgImage.collectAsState()
    val bgCustomUri by viewModel.appBgCustomUri.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isLargeFont = LocalIsLargeFont.current
    val effectiveFontScale = LocalEffectiveFontScale.current
    val activePreset = remember(themeAccent) { resolveThemePreset(themeAccent) }

    // Play-Policy compliant zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            viewModel.setAppBgCustomUri(uri.toString())
            viewModel.setAppBgImage("custom")
            viewModel.setAppBgType("image")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Live Interactive Mini-App Preview Card
        LiveThemePreviewCard(
            preset = activePreset,
            themeMode = themeMode,
            isDark = effectiveDark,
            amoledDark = amoledDark,
            dynamicColor = dynamicColor && supportsDynamicColor,
            fontStyle = fontStyle,
            bgType = bgType,
            bgColorName = bgColorName,
            bgGradientName = bgGradientName,
            bgImageUrl = bgImageUrl,
            bgCustomUri = bgCustomUri
        )

        // 2. Display Mode + AMOLED + Material You
        SettingsStudioSectionCard(
            overline = "DISPLAY POSTURE",
            title = "Mode & Surface",
            icon = Icons.Rounded.Contrast,
            tint = MaterialTheme.colorScheme.primary
        ) {
            // Segmented Light / Dark / System
            val modeOptions = listOf(
                Triple("light", "Light", Icons.Rounded.WbSunny),
                Triple("dark", "Dark", Icons.Rounded.DarkMode),
                Triple("system", "System", Icons.Rounded.BrightnessAuto)
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    modeOptions.forEach { (key, label, icon) ->
                        val selected = themeMode == key
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "mode_pill"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            label = "mode_text"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(bg)
                                .clickable { viewModel.setThemeMode(key) }
                                .testTag("theme_mode_$key"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
                                AutoFitText(
                                    text = label,
                                    maxFontSize = 12.sp,
                                    minFontSize = 9.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }

            // True Black AMOLED Switch
            SettingsToggleRow(
                icon = Icons.Rounded.NightlightRound,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "True Black AMOLED",
                subtitle = if (effectiveDark) "Pure #000000 OLED canvas with crisp hairline cards"
                else "Saves battery on OLED screens when Dark Mode is active",
                checked = amoledDark,
                onCheckedChange = { enabled ->
                    viewModel.setAmoledDarkEnabled(enabled)
                    if (enabled && themeMode == "light") {
                        viewModel.setThemeMode("dark")
                    }
                },
                testTagName = "theme_amoled_toggle"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))

            // Material You Dynamic Color Switch
            SettingsToggleRow(
                icon = Icons.Rounded.ColorLens,
                iconTint = MaterialTheme.colorScheme.secondary,
                title = "Material You Dynamic Colors",
                subtitle = if (supportsDynamicColor) {
                    "Adapt TrackWise palette from your Android wallpaper"
                } else {
                    "Requires Android 12 or newer (curated themes active)"
                },
                checked = dynamicColor && supportsDynamicColor,
                enabled = supportsDynamicColor,
                onCheckedChange = { viewModel.setDynamicColorEnabled(it) },
                testTagName = "theme_dynamic_color_toggle"
            )
        }

        // 3. Curated 8-Theme Color Gallery
        SettingsStudioSectionCard(
            overline = "COLOR PALETTES",
            title = "Curated Themes",
            icon = Icons.Rounded.Palette,
            tint = MaterialTheme.colorScheme.primary,
            trailingBadge = if (dynamicColor && supportsDynamicColor) "Wallpaper Active" else activePreset.displayName
        ) {
            if (dynamicColor && supportsDynamicColor) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Material You is currently active. Tap any curated theme below to switch back to a hand-crafted palette.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CuratedAppThemes.chunked(if (isLargeFont) 1 else 2).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = !dynamicColor && activePreset.id == preset.id
                            CuratedThemeSwatchCard(
                                preset = preset,
                                isDark = effectiveDark,
                                amoledDark = amoledDark,
                                isSelected = isSelected,
                                onClick = {
                                    if (dynamicColor) viewModel.setDynamicColorEnabled(false)
                                    viewModel.setAppThemeSelection(preset.id)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (!isLargeFont && rowPresets.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 4. Typography & Text Size Studio
        SettingsStudioSectionCard(
            overline = "TYPOGRAPHY & READABILITY",
            title = "Font Style & Text Size",
            icon = Icons.Rounded.FormatSize,
            tint = BrandCyan,
            trailingBadge = "${(effectiveFontScale * 100).toInt()}%"
        ) {
            Text(
                text = "FONT FAMILY",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.7.sp
            )
            val fontStyles = listOf(
                "Default" to FontFamily.Default,
                "Sans Serif" to FontFamily.SansSerif,
                "Serif" to FontFamily.Serif,
                "Monospace" to FontFamily.Monospace,
                "Cursive" to FontFamily.Cursive
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                fontStyles.forEach { (styleName, family) ->
                    val selected = fontStyle == styleName
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setAppFontStyle(styleName) }
                            .testTag("theme_font_style_$styleName")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = styleName,
                                fontFamily = family,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "IN-APP TEXT SIZE",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.7.sp
            )
            val sizePresets = listOf("Small", "Medium", "Large", "Extra Large")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sizePresets.forEach { presetLabel ->
                    val selected = fontSize == presetLabel
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setAppFontSize(presetLabel) }
                            .testTag("theme_font_size_$presetLabel")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = presetLabel,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live readability specimen
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Live Readability Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Cards, buttons, and metrics adapt cleanly as text grows.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. Canvas Backgrounds & Gradients
        SettingsStudioSectionCard(
            overline = "CANVAS BACKDROP",
            title = "Backgrounds & Gradients",
            icon = Icons.Rounded.Wallpaper,
            tint = BrandOrange
        ) {
            val bgOptions = listOf(
                "none" to "Clean",
                "color" to "Tint",
                "gradient" to "Gradient",
                "image" to "Gallery",
                "custom" to "Photo"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bgOptions.forEach { (type, label) ->
                    val isActive = (type == "custom" && bgImageUrl == "custom" && bgType == "image") ||
                        (type == "image" && bgImageUrl != "custom" && bgType == "image") ||
                        (type == bgType && type != "image")
                    FilterChip(
                        selected = isActive,
                        onClick = {
                            when (type) {
                                "custom" -> {
                                    if (bgCustomUri.isEmpty()) {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    } else {
                                        viewModel.setAppBgImage("custom")
                                        viewModel.setAppBgType("image")
                                    }
                                }
                                "image" -> {
                                    viewModel.setAppBgImage(BackgroundPresets.textures.first())
                                    viewModel.setAppBgType("image")
                                }
                                else -> viewModel.setAppBgType(type)
                            }
                        },
                        label = { Text(label, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier.testTag("theme_bg_mode_$type")
                    )
                }
            }

            when {
                bgType == "color" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundPresets.colors.chunked(4).forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                chunk.forEach { colorOpt ->
                                    val isSelected = bgColorName == colorOpt.name
                                    val swatch = if (effectiveDark) colorOpt.darkColor else colorOpt.lightColor
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(swatch)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                viewModel.setAppBgColor(colorOpt.name)
                                                viewModel.setAppBgType("color")
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Selected tint",
                                                tint = if (effectiveDark) Color.White else Color.Black,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(4 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                bgType == "gradient" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundPresets.gradients.chunked(4).forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                chunk.forEach { gradOpt ->
                                    val isSelected = bgGradientName == gradOpt.name
                                    val colors = if (effectiveDark) gradOpt.darkColors else gradOpt.lightColors
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.horizontalGradient(colors))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                viewModel.setAppBgGradient(gradOpt.name)
                                                viewModel.setAppBgType("gradient")
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = "Selected gradient",
                                                tint = if (effectiveDark) Color.White else Color.Black,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(4 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                bgType == "image" && bgImageUrl != "custom" -> {
                    var selectedCategory by remember { mutableStateOf("Textures") }
                    val categories = listOf("Textures", "Abstract", "Cityscapes", "Nature")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val active = selectedCategory == cat
                            AssistChip(
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                )
                            )
                        }
                    }
                    val activeList = when (selectedCategory) {
                        "Textures" -> BackgroundPresets.textures
                        "Abstract" -> BackgroundPresets.abstractImages
                        "Cityscapes" -> BackgroundPresets.cityscapes
                        else -> BackgroundPresets.landscapes
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeList.chunked(3).forEach { chunk ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                chunk.forEach { imgUrl ->
                                    val isSelected = bgImageUrl == imgUrl
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(76.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                viewModel.setAppBgImage(imgUrl)
                                                viewModel.setAppBgType("image")
                                            }
                                    ) {
                                        AsyncImage(
                                            model = imgUrl,
                                            contentDescription = "Wallpaper preset",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.32f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Selected wallpaper",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(3 - chunk.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                bgType == "image" && bgImageUrl == "custom" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bgCustomUri.isNotEmpty()) {
                            AsyncImage(
                                model = bgCustomUri,
                                contentDescription = "Custom background photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                                Text("No photo chosen yet", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("theme_pick_custom_photo")
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (bgCustomUri.isEmpty()) "Choose Photo from Device" else "Change Background Photo")
                    }
                }
                else -> {
                    Text(
                        text = "Clean solid theme canvas active — crisp contrast and fastest rendering.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    preset: AppThemePreset,
    themeMode: String,
    isDark: Boolean,
    amoledDark: Boolean,
    dynamicColor: Boolean,
    fontStyle: String,
    bgType: String,
    bgColorName: String,
    bgGradientName: String,
    bgImageUrl: String,
    bgCustomUri: String
) {
    val previewScheme = if (dynamicColor) {
        MaterialTheme.colorScheme
    } else {
        buildPreviewColorScheme(preset.id, isDark, amoledDark)
    }

    val family = when (fontStyle) {
        "Sans Serif" -> FontFamily.SansSerif
        "Serif" -> FontFamily.Serif
        "Monospace" -> FontFamily.Monospace
        "Cursive" -> FontFamily.Cursive
        else -> FontFamily.Default
    }

    val modeBadge = buildString {
        append(
            when (themeMode) {
                "dark" -> "Dark"
                "light" -> "Light"
                else -> "System"
            }
        )
        if (isDark && amoledDark) append(" • AMOLED")
        if (dynamicColor) append(" • Material You")
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = previewScheme.background),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, previewScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
            .testTag("theme_live_preview_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Optional canvas background preview inside the live phone preview
            when {
                bgType == "color" -> {
                    val opt = BackgroundPresets.colors.firstOrNull { it.name == bgColorName }
                    val c = if (opt != null) (if (isDark) opt.darkColor else opt.lightColor) else previewScheme.background
                    Box(modifier = Modifier.matchParentSize().background(c.copy(alpha = 0.55f)))
                }
                bgType == "gradient" -> {
                    val opt = BackgroundPresets.gradients.firstOrNull { it.name == bgGradientName }
                    val colors = if (opt != null) (if (isDark) opt.darkColors else opt.lightColors) else listOf(previewScheme.primary.copy(alpha = 0.16f), previewScheme.background)
                    Box(modifier = Modifier.matchParentSize().background(Brush.linearGradient(colors)).background(previewScheme.background.copy(alpha = 0.35f)))
                }
                bgType == "image" -> {
                    val model = if (bgImageUrl == "custom") bgCustomUri else bgImageUrl
                    if (model.isNotBlank()) {
                        AsyncImage(
                            model = model,
                            contentDescription = "Preview backdrop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(modifier = Modifier.matchParentSize().background(previewScheme.background.copy(alpha = 0.62f)))
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        previewScheme.primary.copy(alpha = if (amoledDark && isDark) 0.08f else 0.14f),
                                        previewScheme.background
                                    )
                                )
                            )
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Preview Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LIVE PREVIEW",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = previewScheme.primary,
                            letterSpacing = 0.9.sp
                        )
                        Text(
                            text = if (dynamicColor) "Material You" else preset.displayName,
                            fontFamily = family,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = previewScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = previewScheme.primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = modeBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = previewScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }

                // Mini Dashboard Cards Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = previewScheme.surface,
                        border = BorderStroke(1.dp, previewScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1.15f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = previewScheme.onPrimary, modifier = Modifier.size(13.dp))
                                }
                                Text(
                                    text = "Readiness",
                                    fontFamily = family,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = previewScheme.onSurface
                                )
                            }
                            Text(
                                text = "86%",
                                fontFamily = family,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = previewScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { 0.86f },
                                color = previewScheme.primary,
                                trackColor = previewScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = previewScheme.surface,
                        border = BorderStroke(1.dp, previewScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "Today",
                                fontFamily = family,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = previewScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(previewScheme.primary))
                                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(previewScheme.secondary))
                                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(previewScheme.tertiary))
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = previewScheme.primary
                            ) {
                                Text(
                                    text = "+ Quick Add",
                                    fontFamily = family,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = previewScheme.onPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CuratedThemeSwatchCard(
    preset: AppThemePreset,
    isDark: Boolean,
    amoledDark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDark) {
        if (amoledDark) Color(0xFF0A0A0D) else preset.darkSurface
    } else {
        preset.lightSurface
    }
    val cardText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val cardSub = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) preset.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("theme_preset_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Gradient Banner Preview + Selection Check
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(preset.primary, preset.secondary, preset.tertiary)
                        )
                    )
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected theme",
                            tint = preset.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.subtitle,
                    fontSize = 10.sp,
                    color = cardSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun SettingsStudioSectionCard(
    overline: String,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    trailingBadge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(tint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = overline,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = tint,
                            letterSpacing = 0.8.sp,
                            maxLines = 1
                        )
                        Text(
                            text = title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!trailingBadge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tint.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = trailingBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
internal fun SettingsToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTagName: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = if (enabled) 0.13f else 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) iconTint else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 14.sp
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier
        )
    }
}

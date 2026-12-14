package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherPreferencesRepository
import com.example.model.AppEntry
import com.example.model.DailyLimit
import com.example.model.LauncherAlignment
import com.example.model.LauncherConfig
import com.example.model.LauncherPreferences
import com.example.model.MindfulPause
import com.example.model.ScreenTimeCalculator
import com.example.model.SurfaceMode
import com.example.service.LockScreenAccessibilityService
import com.example.ui.theme.DeepCharcoal
import com.example.ui.theme.PureAmoledBlack
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Settings, grouped by what people come to change, most important first:
 * Focus → Home screen → Look & feel → Sounds → Lock screen → System.
 * The home-screen app picker opens as its own page inside the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherSettingsSheet(
    allApps: List<AppEntry>,
    preferences: LauncherPreferences,
    config: LauncherConfig,
    isDefaultLauncher: Boolean,
    onTogglePinnedApp: (String) -> Unit,
    onSurfaceModeChange: (SurfaceMode) -> Unit,
    onClockSensitivityChange: (Float) -> Unit,
    onMenuSensitivityChange: (Float) -> Unit,
    onClockAlignmentChange: (LauncherAlignment) -> Unit,
    onMenuAlignmentChange: (LauncherAlignment) -> Unit,
    onResetToDefaults: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onShowTiltDebugOverlayChange: (Boolean) -> Unit,
    onMindfulPauseChange: (Boolean) -> Unit,
    onOpenAnimations: () -> Unit,
    onOpenLockScreenMode: () -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
    onDismiss: () -> Unit,
    onClockShadowEnabledChange: (Boolean) -> Unit = {},
    onHomeSoundEnabledChange: (Boolean) -> Unit = {},
    onLockScreenSoundEnabledChange: (Boolean) -> Unit = {},
    onEyeFollowSoundEnabledChange: (Boolean) -> Unit = {},
    onMindfulPauseSecondsChange: (Int) -> Unit = {},
    onDailySocialLimitChange: (Int) -> Unit = {},
    hasUsageAccess: Boolean = true,
    onOpenUsageAccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showAppPicker by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val isLockServiceEnabled = remember(preferences, config) {
        LockScreenAccessibilityService.isEnabled(context)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepCharcoal,
        contentColor = MaterialTheme.colorScheme.onBackground,
        scrimColor = PureAmoledBlack.copy(alpha = 0.6f),
        // The sheet's own Back handling always closes the whole sheet, so it is off and
        // the BackHandler below decides.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        modifier = Modifier.testTag("launcher_settings_sheet")
    ) {
        // Must sit inside the sheet: it is a separate window with its own Back dispatcher.
        BackHandler {
            if (showAppPicker) {
                showAppPicker = false
            } else {
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            }
        }

        if (showAppPicker) {
            HomeAppsPicker(
                allApps = allApps,
                pinnedPackageNames = preferences.pinnedPackageNames,
                onTogglePinnedApp = onTogglePinnedApp,
                onBack = { showAppPicker = false }
            )
            return@ModalBottomSheet
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .testTag("settings_sheet_list"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.settings_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_done_button")
                    ) {
                        Text(
                            text = stringResource(R.string.done),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // ── Focus: what Unhook is for ──────────────────────────────────
            sectionHeader(R.string.section_focus, "settings_section_focus")

            if (!hasUsageAccess) {
                item {
                    NavigationRow(
                        icon = Icons.Rounded.Visibility,
                        title = stringResource(R.string.usage_access_title),
                        subtitle = stringResource(R.string.usage_access_sub),
                        onClick = onOpenUsageAccess,
                        highlight = true,
                        tag = "settings_usage_access_button"
                    )
                }
            }

            item {
                SwitchRow(
                    title = stringResource(R.string.mindful_pause_title),
                    subtitle = stringResource(R.string.mindful_pause_subtitle),
                    checked = preferences.mindfulPauseEnabled,
                    onCheckedChange = onMindfulPauseChange,
                    switchTag = "mindful_pause_switch"
                )
            }

            if (preferences.mindfulPauseEnabled) {
                item {
                    OptionGroup(label = stringResource(R.string.mindful_pause_length_title)) {
                        MindfulPause.SECOND_OPTIONS.forEach { seconds ->
                            SelectablePillOption(
                                label = stringResource(R.string.mindful_pause_seconds_option, seconds),
                                selected = preferences.mindfulPauseSeconds == seconds,
                                onClick = { onMindfulPauseSecondsChange(seconds) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mindful_pause_seconds_$seconds")
                            )
                        }
                    }
                }
            }

            item {
                OptionGroup(
                    label = stringResource(R.string.daily_limit_title),
                    description = stringResource(R.string.daily_limit_subtitle)
                ) {
                    DailyLimit.MINUTE_OPTIONS.forEach { minutes ->
                        SelectablePillOption(
                            label = if (minutes == DailyLimit.OFF) {
                                stringResource(R.string.daily_limit_off)
                            } else {
                                ScreenTimeCalculator.formatDuration(minutes * 60_000L)
                            },
                            selected = preferences.dailySocialLimitMinutes == minutes,
                            onClick = { onDailySocialLimitChange(minutes) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("daily_limit_$minutes")
                        )
                    }
                }
            }

            // ── Home screen ────────────────────────────────────────────────
            sectionHeader(R.string.section_home, "settings_section_home")

            item {
                NavigationRow(
                    icon = Icons.Rounded.Home,
                    title = stringResource(R.string.pinned_apps_section, preferences.pinnedPackageNames.size),
                    subtitle = stringResource(R.string.pinned_apps_hint),
                    onClick = { showAppPicker = true },
                    tag = "settings_home_apps_button"
                )
            }

            item {
                OptionGroup(label = stringResource(R.string.clock_alignment_section)) {
                    AlignmentOptions(
                        selected = config.clockAlignment,
                        onSelect = onClockAlignmentChange,
                        tagPrefix = "clock_align"
                    )
                }
            }

            item {
                OptionGroup(label = stringResource(R.string.menu_alignment_section)) {
                    AlignmentOptions(
                        selected = config.menuAlignment,
                        onSelect = onMenuAlignmentChange,
                        tagPrefix = "menu_align"
                    )
                }
            }

            // ── Look & feel ────────────────────────────────────────────────
            sectionHeader(R.string.section_look, "settings_section_look")

            item {
                OptionGroup(label = stringResource(R.string.background_surface_section)) {
                    SelectablePillOption(
                        label = stringResource(R.string.surface_charcoal),
                        selected = preferences.surfaceMode == SurfaceMode.MATTE_CHARCOAL,
                        onClick = { onSurfaceModeChange(SurfaceMode.MATTE_CHARCOAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("surface_charcoal_option")
                    )
                    SelectablePillOption(
                        label = stringResource(R.string.surface_amoled),
                        selected = preferences.surfaceMode == SurfaceMode.AMOLED_BLACK,
                        onClick = { onSurfaceModeChange(SurfaceMode.AMOLED_BLACK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("surface_amoled_option")
                    )
                }
            }

            item {
                OptionGroup(
                    label = stringResource(R.string.settings_clock_tilt),
                    description = stringResource(R.string.settings_tilt_hint)
                ) {
                    TiltOptions(
                        value = config.clockSensitivity,
                        onSelect = onClockSensitivityChange,
                        tagPrefix = "clock_tilt"
                    )
                }
            }

            item {
                OptionGroup(label = stringResource(R.string.settings_menu_tilt)) {
                    TiltOptions(
                        value = config.menuSensitivity,
                        onSelect = onMenuSensitivityChange,
                        tagPrefix = "menu_tilt"
                    )
                }
            }

            item {
                SwitchRow(
                    title = stringResource(R.string.clock_3d_shadow_title),
                    subtitle = stringResource(R.string.clock_3d_shadow_subtitle),
                    checked = config.isClockShadowEnabled,
                    onCheckedChange = onClockShadowEnabledChange,
                    rowTag = "settings_clock_shadow_row",
                    switchTag = "settings_clock_shadow_switch"
                )
            }

            // ── Sounds ─────────────────────────────────────────────────────
            sectionHeader(R.string.section_sounds, "settings_sound_effects_section")

            item {
                SwitchRow(
                    title = stringResource(R.string.home_sound_title),
                    subtitle = stringResource(R.string.home_sound_subtitle),
                    checked = config.isHomeSoundEnabled,
                    onCheckedChange = onHomeSoundEnabledChange,
                    rowTag = "settings_home_sound_row",
                    switchTag = "settings_home_sound_switch"
                )
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.lock_screen_sound_title),
                    subtitle = stringResource(R.string.lock_screen_sound_subtitle),
                    checked = config.isLockScreenSoundEnabled,
                    onCheckedChange = onLockScreenSoundEnabledChange,
                    rowTag = "settings_lock_screen_sound_row",
                    switchTag = "settings_lock_screen_sound_switch"
                )
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.eye_follow_sound_title),
                    subtitle = stringResource(R.string.eye_follow_sound_subtitle),
                    checked = config.isEyeFollowSoundEnabled,
                    onCheckedChange = onEyeFollowSoundEnabledChange,
                    rowTag = "settings_eye_follow_sound_row",
                    switchTag = "settings_eye_follow_sound_switch"
                )
            }

            // ── Lock screen ────────────────────────────────────────────────
            sectionHeader(R.string.section_lock, "settings_section_lock")

            item {
                NavigationRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = stringResource(R.string.settings_emu_style_title),
                    subtitle = config.emuAnimationStyle.displayName,
                    onClick = onOpenAnimations,
                    tag = "lock_screen_animations_setting_button"
                )
            }
            item {
                NavigationRow(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.emu_lock_screen_title),
                    subtitle = stringResource(R.string.emu_lock_screen_sub),
                    onClick = onOpenLockScreenMode,
                    tag = "emu_lock_screen_setting_button"
                )
            }
            item {
                NavigationRow(
                    icon = Icons.Rounded.TouchApp,
                    title = stringResource(R.string.double_tap_lock_setting_title),
                    subtitle = if (isLockServiceEnabled) {
                        stringResource(R.string.double_tap_lock_enabled_sub)
                    } else {
                        stringResource(R.string.double_tap_lock_disabled_sub)
                    },
                    onClick = { LockScreenAccessibilityService.openAccessibilitySettings(context) },
                    done = isLockServiceEnabled,
                    tag = "double_tap_lock_setting_button"
                )
            }

            // ── System ─────────────────────────────────────────────────────
            sectionHeader(R.string.section_system, "settings_section_system")

            item {
                NavigationRow(
                    icon = Icons.Rounded.Home,
                    title = stringResource(R.string.set_default_launcher),
                    subtitle = if (isDefaultLauncher) {
                        stringResource(R.string.default_launcher_active)
                    } else {
                        stringResource(R.string.set_default_launcher_sub)
                    },
                    onClick = onOpenDefaultLauncherSettings,
                    done = isDefaultLauncher,
                    highlight = !isDefaultLauncher,
                    tag = "default_launcher_button"
                )
            }
            item {
                NavigationRow(
                    icon = Icons.Rounded.RestartAlt,
                    title = stringResource(R.string.reset_to_default),
                    subtitle = stringResource(R.string.reset_sub),
                    onClick = { showResetConfirm = true },
                    showChevron = false,
                    tag = "reset_defaults_button"
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(stringResource(R.string.reset_confirm_title)) },
            text = { Text(stringResource(R.string.reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showResetConfirm = false
                        onResetToDefaults()
                    },
                    modifier = Modifier.testTag("reset_confirm_button")
                ) {
                    Text(stringResource(R.string.reset_confirm_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** The home-screen app picker, shown as its own page inside the settings sheet. */
@Composable
private fun HomeAppsPicker(
    allApps: List<AppEntry>,
    pinnedPackageNames: List<String>,
    onTogglePinnedApp: (String) -> Unit,
    onBack: () -> Unit
) {
    var appFilter by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, appFilter) {
        if (appFilter.isBlank()) {
            allApps
        } else {
            allApps.filter { it.label.contains(appFilter.trim(), ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .testTag("settings_home_apps_page"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_home_apps_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pinned_apps_section, pinnedPackageNames.size),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.pinned_apps_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item {
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_apps_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("settings_pin_filter_input")
            )
        }

        items(items = filteredApps, key = { it.id }) { app ->
            val isPinned = app.packageName in pinnedPackageNames
            val canAddMore = pinnedPackageNames.size < LauncherPreferencesRepository.MAX_PINNED_APPS
            val enabled = isPinned || canAddMore

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled) { onTogglePinnedApp(app.packageName) }
                    .padding(vertical = 4.dp)
                    .testTag("settings_pin_row_${app.packageName}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Checkbox(
                    checked = isPinned,
                    enabled = enabled,
                    onCheckedChange = { onTogglePinnedApp(app.packageName) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                        uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

private fun LazyListScope.sectionHeader(titleRes: Int, tag: String) {
    item {
        Text(
            text = stringResource(titleRes).uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
            modifier = Modifier
                .padding(top = 14.dp)
                .testTag(tag)
        )
    }
}

/** A labelled row of equal-width choices. */
@Composable
private fun OptionGroup(
    label: String,
    description: String? = null,
    content: @Composable RowScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String,
    rowTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .then(if (rowTag != null) Modifier.testTag(rowTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.background
            ),
            modifier = Modifier.testTag(switchTag)
        )
    }
}

@Composable
private fun NavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String,
    done: Boolean = false,
    highlight: Boolean = false,
    showChevron: Boolean = true
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when {
                done -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                showChevron -> Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RowScope.AlignmentOptions(
    selected: LauncherAlignment,
    onSelect: (LauncherAlignment) -> Unit,
    tagPrefix: String
) {
    LauncherAlignment.entries.forEach { option ->
        val label = when (option) {
            LauncherAlignment.LEFT -> stringResource(R.string.align_left)
            LauncherAlignment.CENTER -> stringResource(R.string.align_center)
            LauncherAlignment.RIGHT -> stringResource(R.string.align_right)
        }
        SelectablePillOption(
            label = label,
            selected = selected == option,
            onClick = { onSelect(option) },
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_${option.name.lowercase()}")
        )
    }
}

/** Tilt-effect strengths offered as plain choices instead of a raw multiplier slider. */
private val TILT_LEVELS = listOf(
    R.string.tilt_off to 0f,
    R.string.tilt_subtle to 0.6f,
    R.string.tilt_normal to 1.0f,
    R.string.tilt_strong to 1.8f
)

@Composable
private fun RowScope.TiltOptions(
    value: Float,
    onSelect: (Float) -> Unit,
    tagPrefix: String
) {
    // Older saved values may sit between levels: highlight the closest one.
    val closest = TILT_LEVELS.minBy { (_, level) -> abs(level - value) }.second
    TILT_LEVELS.forEach { (labelRes, level) ->
        SelectablePillOption(
            label = stringResource(labelRes),
            selected = level == closest,
            onClick = { onSelect(level) },
            modifier = Modifier
                .weight(1f)
                .testTag("${tagPrefix}_${level}")
        )
    }
}

/** One choice in an [OptionGroup]: filled white when selected, outlined otherwise. */
@Composable
private fun SelectablePillOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.defaultMinSize(minHeight = 46.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

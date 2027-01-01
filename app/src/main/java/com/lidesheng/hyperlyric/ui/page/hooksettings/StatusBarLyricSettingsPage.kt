// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.SearchHighlightController
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.component.dialog.NumberInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveTextField
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookConfigSaver
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.rememberHookPrefs
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.XposedLyricSettingPage
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.dialogButtonSpacing
import kotlin.math.roundToInt

private val STATUS_BAR_LYRIC_PADDING_INPUT_PATTERN = Regex("-?\\d*(\\.\\d*)?")

private object StatusBarLyricPaddingInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!STATUS_BAR_LYRIC_PADDING_INPUT_PATTERN.matches(asCharSequence())) {
            revertAllChanges()
        }
    }
}

private data class StatusBarLyricGestureDropdown(
    val title: String,
    val items: List<String>,
    val values: List<Int>,
    val selectedValue: Int,
    val onSelectedValueChange: (Int) -> Unit,
)

@Composable
fun StatusBarLyricSettingsPage() {
    val prefs = rememberHookPrefs(statusBarLyrics = true)
    val context = LocalContext.current
    val geekMode = remember(context) {
        context.getSharedPreferences(UIConstants.PREF_NAME, android.content.Context.MODE_PRIVATE)
            .getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }
    val saveConfig = rememberHookConfigSaver(prefs)
    val portraitWidthLimit = RootConstants.STATUS_BAR_LYRIC_PORTRAIT_MAX_WIDTH_DP
    val landscapeWidthLimit = RootConstants.STATUS_BAR_LYRIC_LANDSCAPE_MAX_WIDTH_DP

    var insertionOrder by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_INSERTION_BEFORE_CLOCK,
                RootConstants.STATUS_BAR_LYRIC_INSERTION_AFTER_CLOCK,
            )
        )
    }
    var iconStyle by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_STYLE,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER,
                RootConstants.STATUS_BAR_LYRIC_ICON_MONOCHROME,
            )
        )
    }
    var iconEnabled by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED,
            )
        )
    }
    var iconOrder by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_ORDER,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_ICON_BEFORE_LYRIC,
                RootConstants.STATUS_BAR_LYRIC_ICON_AFTER_LYRIC,
            )
        )
    }
    var iconSizeDp by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SIZE_DP,
                RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SIZE_DP,
            )
        )
    }
    var iconSpacingDp by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SPACING_DP,
                RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SPACING_DP,
            )
        )
    }
    var portraitMaxWidth by remember(prefs, portraitWidthLimit) {
        mutableIntStateOf(
            readDynamicWidthMaxDp(
                prefs = prefs,
                maxKey = RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH,
                maxWidthDp = portraitWidthLimit,
                defaultMaxWidthDp =
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH,
            )
        )
    }
    var landscapeMaxWidth by remember(prefs, landscapeWidthLimit) {
        mutableIntStateOf(
            readDynamicWidthMaxDp(
                prefs = prefs,
                maxKey = RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH,
                maxWidthDp = landscapeWidthLimit,
                defaultMaxWidthDp =
                    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH,
            )
        )
    }
    var paddingLeftDp by remember(prefs) {
        mutableFloatStateOf(readStatusBarLyricPaddingDp(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP,
        ))
    }
    var paddingRightDp by remember(prefs) {
        mutableFloatStateOf(readStatusBarLyricPaddingDp(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP,
        ))
    }
    var showPaddingDialog by remember { mutableStateOf(false) }
    var showPortraitMaxWidthDialog by remember { mutableStateOf(false) }
    var showLandscapeMaxWidthDialog by remember { mutableStateOf(false) }
    var showIconSizeDialog by remember { mutableStateOf(false) }
    var showIconSpacingDialog by remember { mutableStateOf(false) }
    var clockHideBehavior by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_NONE,
                RootConstants.STATUS_BAR_LYRIC_CLOCK_HIDE_WHEN_ISLAND_PRESENT,
            )
        )
    }
    var islandHideBehavior by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_NONE,
                RootConstants.STATUS_BAR_LYRIC_ISLAND_HIDE_ALWAYS,
            )
        )
    }
    var notificationIconHideBehavior by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR,
            ).coerceIn(
                RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_NONE,
                RootConstants.STATUS_BAR_LYRIC_NOTIFICATION_ICON_MOVE_RIGHT_WHILE_PLAYING,
            )
        )
    }
    var contentMode by remember(prefs) {
        mutableIntStateOf(
            prefs.getInt(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
            )
        )
    }
    val contentModeValues = listOf(
        RootConstants.ISLAND_CONTENT_MODE_NONE,
        RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO,
        RootConstants.ISLAND_CONTENT_MODE_LYRIC,
    )
    val contentModeIndex = contentModeValues.indexOf(contentMode)
        .takeIf { it >= 0 }
        ?: contentModeValues.indexOf(RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE)
    var adjustWidthForSuperIsland by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND,
            )
        )
    }
    var musicInfoTopLine by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
            )
        )
    }
    var swapMusicInfoLyricStyle by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
            )
        )
    }
    var hideOnLockScreen by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN,
            )
        )
    }
    val pressActionValues = listOf(
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_NONE,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_PLAYBACK,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_CLOCK,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TOGGLE_CONTENT_MODE,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_OPEN_MEDIA_APP_FREEFORM,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_TEMPORARY_HIDE_LYRIC,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_HIDE_LYRIC,
    )
    val pressActionItems = listOf(
        stringResource(R.string.option_status_bar_lyric_gesture_none),
        stringResource(R.string.option_status_bar_lyric_gesture_toggle_playback),
        stringResource(R.string.option_status_bar_lyric_gesture_temporary_clock),
        stringResource(R.string.option_click_open_media),
        stringResource(R.string.option_status_bar_lyric_gesture_toggle_content_mode),
        stringResource(R.string.option_status_bar_lyric_gesture_open_media_app_freeform),
        stringResource(R.string.option_status_bar_lyric_gesture_temporary_hide_lyric),
        stringResource(R.string.option_status_bar_lyric_gesture_hide_lyric),
    )
    val swipeActionValues = listOf(
        RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_NONE,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_PREVIOUS,
        RootConstants.STATUS_BAR_LYRIC_GESTURE_SWIPE_NEXT,
    )
    val swipeActionItems = listOf(
        stringResource(R.string.option_status_bar_lyric_gesture_none),
        stringResource(R.string.option_status_bar_lyric_gesture_previous_track),
        stringResource(R.string.option_status_bar_lyric_gesture_next_track),
    )
    var doubleTapAction by remember(prefs) {
        mutableIntStateOf(readStatusBarLyricGestureValue(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION,
            pressActionValues,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION,
        ))
    }
    var longPressAction by remember(prefs) {
        mutableIntStateOf(readStatusBarLyricGestureValue(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION,
            pressActionValues,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION,
        ))
    }
    var swipeLeftAction by remember(prefs) {
        mutableIntStateOf(readStatusBarLyricGestureValue(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION,
            swipeActionValues,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION,
        ))
    }
    var swipeRightAction by remember(prefs) {
        mutableIntStateOf(readStatusBarLyricGestureValue(
            prefs,
            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION,
            swipeActionValues,
            RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION,
        ))
    }
    var gestureEnabled by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED,
            )
        )
    }
    var gestureHapticFeedbackEnabled by remember(prefs) {
        mutableStateOf(
            prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK,
            )
        )
    }
    val interactionDropdowns = listOf(
        StatusBarLyricGestureDropdown(
            title = stringResource(R.string.title_status_bar_lyric_double_tap),
            items = pressActionItems,
            values = pressActionValues,
            selectedValue = doubleTapAction,
            onSelectedValueChange = { action ->
                doubleTapAction = action
                saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_DOUBLE_TAP_ACTION, action)
            },
        ),
        StatusBarLyricGestureDropdown(
            title = stringResource(R.string.title_status_bar_lyric_long_press),
            items = pressActionItems,
            values = pressActionValues,
            selectedValue = longPressAction,
            onSelectedValueChange = { action ->
                longPressAction = action
                saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LONG_PRESS_ACTION, action)
            },
        ),
        StatusBarLyricGestureDropdown(
            title = stringResource(R.string.title_status_bar_lyric_swipe_left),
            items = swipeActionItems,
            values = swipeActionValues,
            selectedValue = swipeLeftAction,
            onSelectedValueChange = { action ->
                swipeLeftAction = action
                saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_LEFT_ACTION, action)
            },
        ),
        StatusBarLyricGestureDropdown(
            title = stringResource(R.string.title_status_bar_lyric_swipe_right),
            items = swipeActionItems,
            values = swipeActionValues,
            selectedValue = swipeRightAction,
            onSelectedValueChange = { action ->
                swipeRightAction = action
                saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWIPE_RIGHT_ACTION, action)
            },
        ),
    )

    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.StatusBarLyricSettings,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "sb_avoid_island", "sb_layout_insert_order", "sb_portrait_width",
                "sb_landscape_width", "sb_padding" -> 0
                "sb_content", "sb_music_info_top_line", "sb_swap_music_info_lyric_style",
                "sb_clock_hide", "sb_notif_hide", "sb_island_hide",
                "sb_hide_lock" -> 1
                "sb_icon", "sb_icon_style", "sb_icon_insert_order", "sb_icon_size",
                "sb_icon_spacing" -> 2
                "sb_interaction", "sb_gesture_custom" -> 3
                else -> null
            }
        }
    )

    XposedLyricSettingPage(
        title = stringResource(R.string.title_status_bar),
        lazyListState = lazyListState,
        highlightController = highlight,
        content = {
            item(key = "status_bar_lyric_layout") {
                statusBarLyricLayoutSections(
                    geekMode = geekMode,
                    insertionOrder = insertionOrder,
                    onInsertionOrderChange = { order ->
                        insertionOrder = order
                        saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_INSERTION_ORDER, order)
                    },
                    portraitWidthLimit = portraitWidthLimit,
                    portraitMaxWidth = portraitMaxWidth,
                    onPortraitMaxWidthChange = { portraitMaxWidth = it },
                    onPortraitMaxWidthClick = { showPortraitMaxWidthDialog = true },
                    onPortraitMaxWidthCommit = {
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH,
                            portraitMaxWidth,
                        )
                    },
                    landscapeWidthLimit = landscapeWidthLimit,
                    landscapeMaxWidth = landscapeMaxWidth,
                    onLandscapeMaxWidthChange = { landscapeMaxWidth = it },
                    onLandscapeMaxWidthClick = { showLandscapeMaxWidthDialog = true },
                    onLandscapeMaxWidthCommit = {
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH,
                            landscapeMaxWidth,
                        )
                    },
                    paddingLeftDp = paddingLeftDp,
                    paddingRightDp = paddingRightDp,
                    onPaddingClick = { showPaddingDialog = true },
                    adjustWidthForSuperIsland = adjustWidthForSuperIsland,
                    onAdjustWidthForSuperIslandChange = { enabled ->
                        adjustWidthForSuperIsland = enabled
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ADJUST_WIDTH_FOR_SUPER_ISLAND,
                            enabled,
                        )
                    },
                )
            }
            item(key = "status_bar_lyric_display_behavior") {
                statusBarLyricVisibilitySections(
                    geekMode = geekMode,
                    clockHideBehavior = clockHideBehavior,
                    onClockHideBehaviorChange = { behavior ->
                        clockHideBehavior = behavior
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CLOCK_HIDE_BEHAVIOR,
                            behavior,
                        )
                    },
                    notificationIconHideBehavior = notificationIconHideBehavior,
                    onNotificationIconHideBehaviorChange = { behavior ->
                        notificationIconHideBehavior = behavior
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_NOTIFICATION_ICON_HIDE_BEHAVIOR,
                            behavior,
                        )
                    },
                    islandHideBehavior = islandHideBehavior,
                    onIslandHideBehaviorChange = { behavior ->
                        islandHideBehavior = behavior
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ISLAND_HIDE_BEHAVIOR,
                            behavior,
                        )
                    },
                    contentMode = contentMode,
                    contentModeValues = contentModeValues,
                    contentModeIndex = contentModeIndex,
                    onContentModeChange = { mode ->
                        contentMode = mode
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_CONTENT_MODE,
                            mode,
                        )
                    },
                    musicInfoTopLine = musicInfoTopLine,
                    onMusicInfoTopLineChange = { enabled ->
                        musicInfoTopLine = enabled
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                            enabled,
                        )
                    },
                    swapMusicInfoLyricStyle = swapMusicInfoLyricStyle,
                    onSwapMusicInfoLyricStyleChange = { enabled ->
                        swapMusicInfoLyricStyle = enabled
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
                            enabled,
                        )
                    },
                    hideOnLockScreen = hideOnLockScreen,
                    onHideOnLockScreenChange = { hidden ->
                        hideOnLockScreen = hidden
                        saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_HIDE_ON_LOCK_SCREEN, hidden)
                    },
                )
            }
            item(key = "status_bar_lyric_icon") {
                statusBarLyricIconSections(
                    geekMode = geekMode,
                    iconEnabled = iconEnabled,
                    onIconEnabledChange = { enabled ->
                        iconEnabled = enabled
                        saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ENABLED, enabled)
                    },
                    iconStyle = iconStyle,
                    onIconStyleChange = { style ->
                        iconStyle = style
                        saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_STYLE, style)
                    },
                    iconOrder = iconOrder,
                    onIconOrderChange = { order ->
                        iconOrder = order
                        saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_ORDER, order)
                    },
                    iconSizeDp = iconSizeDp,
                    onIconSizeClick = { showIconSizeDialog = true },
                    iconSpacingDp = iconSpacingDp,
                    onIconSpacingClick = { showIconSpacingDialog = true },
                )
            }
            item(key = "status_bar_lyric_interaction") {
                statusBarLyricInteractionSection(
                    gestureEnabled = gestureEnabled,
                    onGestureEnabledChange = { enabled ->
                        gestureEnabled = enabled
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_ENABLED,
                            enabled,
                        )
                    },
                    dropdowns = interactionDropdowns,
                    hapticFeedbackEnabled = gestureHapticFeedbackEnabled,
                    onHapticFeedbackEnabledChange = { enabled ->
                        gestureHapticFeedbackEnabled = enabled
                        saveConfig(
                            RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_GESTURE_HAPTIC_FEEDBACK,
                            enabled,
                        )
                    },
                )
            }
        },
    )

    NumberInputDialog(
        show = showPortraitMaxWidthDialog,
        title = stringResource(R.string.title_status_bar_lyric_portrait_width),
        label = stringResource(
            R.string.label_status_bar_lyric_width_range,
            0,
            portraitWidthLimit,
        ),
        initialValue = portraitMaxWidth,
        min = 0,
        max = portraitWidthLimit,
        onDismiss = { showPortraitMaxWidthDialog = false },
        onConfirm = { value ->
            portraitMaxWidth = value
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PORTRAIT_DYNAMIC_MAX_WIDTH, value)
        },
    )
    NumberInputDialog(
        show = showLandscapeMaxWidthDialog,
        title = stringResource(R.string.title_status_bar_lyric_landscape_width),
        label = stringResource(
            R.string.label_status_bar_lyric_width_range,
            0,
            landscapeWidthLimit,
        ),
        initialValue = landscapeMaxWidth,
        min = 0,
        max = landscapeWidthLimit,
        onDismiss = { showLandscapeMaxWidthDialog = false },
        onConfirm = { value ->
            landscapeMaxWidth = value
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_LANDSCAPE_DYNAMIC_MAX_WIDTH, value)
        },
    )
    NumberInputDialog(
        show = showIconSizeDialog,
        title = stringResource(R.string.title_status_bar_lyric_icon_size),
        label = stringResource(
            R.string.label_status_bar_lyric_icon_size_range,
            RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SIZE_DP,
            RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SIZE_DP,
        ),
        initialValue = iconSizeDp,
        min = RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SIZE_DP,
        max = RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SIZE_DP,
        onDismiss = { showIconSizeDialog = false },
        onConfirm = { value ->
            iconSizeDp = value
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SIZE_DP, value)
        },
    )
    NumberInputDialog(
        show = showIconSpacingDialog,
        title = stringResource(R.string.title_status_bar_lyric_icon_spacing),
        label = stringResource(
            R.string.label_status_bar_lyric_icon_spacing_range,
            RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SPACING_DP,
            RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SPACING_DP,
        ),
        initialValue = iconSpacingDp,
        min = RootConstants.STATUS_BAR_LYRIC_ICON_MIN_SPACING_DP,
        max = RootConstants.STATUS_BAR_LYRIC_ICON_MAX_SPACING_DP,
        onDismiss = { showIconSpacingDialog = false },
        onConfirm = { value ->
            iconSpacingDp = value
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_ICON_SPACING_DP, value)
        },
    )
    StatusBarLyricPaddingDialog(
        show = showPaddingDialog,
        leftDp = paddingLeftDp,
        rightDp = paddingRightDp,
        onDismiss = { showPaddingDialog = false },
        onConfirm = { left, right ->
            paddingLeftDp = left
            paddingRightDp = right
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_LEFT_DP, left)
            saveConfig(RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_PADDING_RIGHT_DP, right)
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun statusBarLyricIconSections(
    geekMode: Boolean,
    iconEnabled: Boolean,
    onIconEnabledChange: (Boolean) -> Unit,
    iconStyle: Int,
    onIconStyleChange: (Int) -> Unit,
    iconOrder: Int,
    onIconOrderChange: (Int) -> Unit,
    iconSizeDp: Int,
    onIconSizeClick: () -> Unit,
    iconSpacingDp: Int,
    onIconSpacingClick: () -> Unit,
) {
    val styles = listOf(
        RootConstants.STATUS_BAR_LYRIC_ICON_MUSIC_COVER,
        RootConstants.STATUS_BAR_LYRIC_ICON_CIRCLE_COVER,
        RootConstants.STATUS_BAR_LYRIC_ICON_ROTATING_COVER,
        RootConstants.STATUS_BAR_LYRIC_ICON_APP,
        RootConstants.STATUS_BAR_LYRIC_ICON_MONOCHROME,
    )
    val styleItems = listOf(
        stringResource(R.string.option_status_bar_lyric_icon_music_cover),
        stringResource(R.string.option_status_bar_lyric_icon_circle_cover),
        stringResource(R.string.option_status_bar_lyric_icon_rotating_cover),
        stringResource(R.string.option_status_bar_lyric_icon_app),
        stringResource(R.string.option_status_bar_lyric_icon_monochrome),
    )
    val orderItems = listOf(
        stringResource(R.string.option_status_bar_lyric_icon_before_lyric),
        stringResource(R.string.option_status_bar_lyric_icon_after_lyric),
    )
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("sb_icon"),
                title = stringResource(R.string.title_status_bar_lyric_icon),
                checked = iconEnabled,
                onCheckedChange = onIconEnabledChange,
            )
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_icon_style"),
                title = stringResource(R.string.title_status_bar_lyric_icon_style),
                items = styleItems,
                selectedIndex = styles.indexOf(iconStyle).coerceAtLeast(0),
                onSelectedIndexChange = { index ->
                    styles.getOrNull(index)?.let(onIconStyleChange)
                },
            )
            if (geekMode) AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_icon_insert_order"),
                title = stringResource(R.string.title_status_bar_lyric_insertion_order),
                items = orderItems,
                selectedIndex = iconOrder.coerceIn(0, 1),
                onSelectedIndexChange = { index ->
                    if (index == RootConstants.STATUS_BAR_LYRIC_ICON_BEFORE_LYRIC ||
                        index == RootConstants.STATUS_BAR_LYRIC_ICON_AFTER_LYRIC
                    ) onIconOrderChange(index)
                },
            )
            StatusBarLyricIconSizeControl(
                modifier = Modifier.searchHighlightTarget("sb_icon_size"),
                sizeDp = iconSizeDp,
                onClick = onIconSizeClick,
            )
            if (geekMode) {
                StatusBarLyricIconSpacingControl(
                    modifier = Modifier.searchHighlightTarget("sb_icon_spacing"),
                    spacingDp = iconSpacingDp,
                    onClick = onIconSpacingClick,
                )
            }
        }
    }
}

@Composable
private fun StatusBarLyricIconSizeControl(
    sizeDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    holdDownState: Boolean = false,
) {
    ArrowPreference(
        modifier = modifier,
        holdDownState = holdDownState,
        title = stringResource(R.string.title_status_bar_lyric_icon_size),
        endActions = {
            Text(
                stringResource(R.string.format_status_bar_lyric_icon_size, sizeDp),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun StatusBarLyricIconSpacingControl(
    spacingDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    holdDownState: Boolean = false,
) {
    ArrowPreference(
        modifier = modifier,
        holdDownState = holdDownState,
        title = stringResource(R.string.title_status_bar_lyric_icon_spacing),
        endActions = {
            Text(
                stringResource(R.string.format_status_bar_lyric_icon_size, spacingDp),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun statusBarLyricInteractionSection(
    gestureEnabled: Boolean,
    onGestureEnabledChange: (Boolean) -> Unit,
    dropdowns: List<StatusBarLyricGestureDropdown>,
    hapticFeedbackEnabled: Boolean,
    onHapticFeedbackEnabledChange: (Boolean) -> Unit,
) {
    var showGestureSheet by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("sb_interaction"),
                title = stringResource(R.string.title_interaction),
                checked = gestureEnabled,
                onCheckedChange = onGestureEnabledChange,
            )
            ArrowPreference(
                modifier = Modifier.searchHighlightTarget("sb_gesture_custom"),
                title = stringResource(R.string.title_status_bar_lyric_gesture_custom),
                onClick = { showGestureSheet = true },
            )
        }
    }
    AdaptiveBottomSheet(
        show = showGestureSheet,
        title = stringResource(R.string.title_status_bar_lyric_gesture_custom),
        onDismissRequest = { showGestureSheet = false },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = adaptiveBottomSheetCardColors(),
            ) {
                Column {
                    SwitchPreference(
                        title = stringResource(R.string.title_status_bar_lyric_haptic_feedback),
                        checked = hapticFeedbackEnabled,
                        onCheckedChange = onHapticFeedbackEnabledChange,
                    )
                    dropdowns.forEach { dropdown ->
                        AdaptiveOverlayDropdownPreference(
                            title = dropdown.title,
                            items = dropdown.items,
                            selectedIndex = dropdown.values.indexOf(dropdown.selectedValue)
                                .coerceAtLeast(0),
                            onSelectedIndexChange = { index ->
                                dropdown.values.getOrNull(index)?.let(
                                    dropdown.onSelectedValueChange
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun statusBarLyricLayoutSections(
    geekMode: Boolean,
    insertionOrder: Int,
    onInsertionOrderChange: (Int) -> Unit,
    portraitWidthLimit: Int,
    portraitMaxWidth: Int,
    onPortraitMaxWidthChange: (Int) -> Unit,
    onPortraitMaxWidthClick: () -> Unit,
    onPortraitMaxWidthCommit: () -> Unit,
    landscapeWidthLimit: Int,
    landscapeMaxWidth: Int,
    onLandscapeMaxWidthChange: (Int) -> Unit,
    onLandscapeMaxWidthClick: () -> Unit,
    onLandscapeMaxWidthCommit: () -> Unit,
    paddingLeftDp: Float,
    paddingRightDp: Float,
    onPaddingClick: () -> Unit,
    adjustWidthForSuperIsland: Boolean,
    onAdjustWidthForSuperIslandChange: (Boolean) -> Unit,
) {
    SmallTitle(text = stringResource(R.string.title_status_bar_lyric_layout))
    val insertionOptions = listOf(
        stringResource(R.string.option_status_bar_lyric_before_clock),
        stringResource(R.string.option_status_bar_lyric_after_clock),
    )
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        SwitchPreference(
            modifier = Modifier.searchHighlightTarget("sb_avoid_island"),
            title = stringResource(R.string.title_status_bar_lyric_adjust_width_for_super_island),
            checked = adjustWidthForSuperIsland,
            onCheckedChange = onAdjustWidthForSuperIslandChange,
        )
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            if (geekMode) AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_layout_insert_order"),
                title = stringResource(R.string.title_status_bar_lyric_insertion_order),
                items = insertionOptions,
                selectedIndex = insertionOrder,
                onSelectedIndexChange = onInsertionOrderChange,
            )
            StatusBarLyricWidthControl(
                modifier = Modifier.searchHighlightTarget("sb_portrait_width"),
                title = stringResource(R.string.title_status_bar_lyric_portrait_width),
                maxWidth = portraitMaxWidth,
                widthLimit = portraitWidthLimit,
                onMaxWidthChange = onPortraitMaxWidthChange,
                onMaxWidthClick = onPortraitMaxWidthClick,
                onMaxWidthCommit = onPortraitMaxWidthCommit,
            )
            StatusBarLyricWidthControl(
                modifier = Modifier.searchHighlightTarget("sb_landscape_width"),
                title = stringResource(R.string.title_status_bar_lyric_landscape_width),
                maxWidth = landscapeMaxWidth,
                widthLimit = landscapeWidthLimit,
                onMaxWidthChange = onLandscapeMaxWidthChange,
                onMaxWidthClick = onLandscapeMaxWidthClick,
                onMaxWidthCommit = onLandscapeMaxWidthCommit,
            )
            if (geekMode) {
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("sb_padding"),
                    title = stringResource(R.string.title_status_bar_lyric_padding),
                    summary = stringResource(
                        R.string.summary_status_bar_lyric_padding_values,
                        formatStatusBarLyricPaddingDp(paddingLeftDp),
                        formatStatusBarLyricPaddingDp(paddingRightDp),
                    ),
                    onClick = onPaddingClick,
                )
            }
        }
    }
}

@Composable
private fun statusBarLyricVisibilitySections(
    geekMode: Boolean,
    clockHideBehavior: Int,
    onClockHideBehaviorChange: (Int) -> Unit,
    notificationIconHideBehavior: Int,
    onNotificationIconHideBehaviorChange: (Int) -> Unit,
    islandHideBehavior: Int,
    onIslandHideBehaviorChange: (Int) -> Unit,
    contentMode: Int,
    contentModeValues: List<Int>,
    contentModeIndex: Int,
    onContentModeChange: (Int) -> Unit,
    musicInfoTopLine: Boolean,
    onMusicInfoTopLineChange: (Boolean) -> Unit,
    swapMusicInfoLyricStyle: Boolean,
    onSwapMusicInfoLyricStyleChange: (Boolean) -> Unit,
    hideOnLockScreen: Boolean,
    onHideOnLockScreenChange: (Boolean) -> Unit,
) {
    SmallTitle(text = stringResource(R.string.title_status_bar_lyric_behavior))
    if (geekMode || contentMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC) {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                if (geekMode) AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("sb_content"),
                    title = stringResource(R.string.title_status_bar_lyric_content),
                    items = listOf(
                        stringResource(R.string.option_content_none),
                        stringResource(R.string.option_content_music_info),
                        stringResource(R.string.option_content_lyric),
                    ),
                    selectedIndex = contentModeIndex,
                    onSelectedIndexChange = { index ->
                        contentModeValues.getOrNull(index)?.let(onContentModeChange)
                    },
                )
                AnimatedVisibility(
                    visible = contentMode == RootConstants.ISLAND_CONTENT_MODE_LYRIC
                ) {
                    Column {
                        SwitchPreference(
                            modifier = Modifier.searchHighlightTarget("sb_music_info_top_line"),
                            title = stringResource(R.string.title_status_bar_lyric_music_info_top_line),
                            summary = stringResource(R.string.summary_status_bar_lyric_music_info_top_line),
                            checked = musicInfoTopLine,
                            onCheckedChange = onMusicInfoTopLineChange,
                        )
                        AnimatedVisibility(visible = musicInfoTopLine) {
                            SwitchPreference(
                                modifier = Modifier.searchHighlightTarget("sb_swap_music_info_lyric_style"),
                                title = stringResource(R.string.title_status_bar_lyric_swap_music_info_lyric_style),
                                checked = swapMusicInfoLyricStyle,
                                onCheckedChange = onSwapMusicInfoLyricStyleChange,
                            )
                        }
                    }
                }
            }
        }
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
    ) {
        Column {
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_clock_hide"),
                title = stringResource(R.string.title_status_bar_lyric_clock_hide_behavior),
                items = listOf(
                    stringResource(R.string.option_status_bar_lyric_clock_hide_never),
                    stringResource(R.string.option_status_bar_lyric_clock_hide_playing),
                    stringResource(R.string.option_status_bar_lyric_clock_hide_island),
                ),
                selectedIndex = clockHideBehavior,
                onSelectedIndexChange = onClockHideBehaviorChange,
            )
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_notif_hide"),
                title = stringResource(R.string.title_status_bar_lyric_notification_icon_hide_behavior),
                items = listOf(
                    stringResource(R.string.option_status_bar_lyric_notification_icon_hide_none),
                    stringResource(R.string.option_status_bar_lyric_notification_icon_hide_playing),
                    stringResource(R.string.option_status_bar_lyric_notification_icon_move_right_playing),
                ),
                selectedIndex = notificationIconHideBehavior,
                onSelectedIndexChange = onNotificationIconHideBehaviorChange,
            )
            AdaptiveOverlayDropdownPreference(
                modifier = Modifier.searchHighlightTarget("sb_island_hide"),
                title = stringResource(R.string.title_status_bar_lyric_island_hide_behavior),
                items = listOf(
                    stringResource(R.string.option_status_bar_lyric_island_hide_none),
                    stringResource(R.string.option_status_bar_lyric_island_hide_playing),
                    stringResource(R.string.option_status_bar_lyric_island_hide_always),
                ),
                selectedIndex = islandHideBehavior,
                onSelectedIndexChange = onIslandHideBehaviorChange,
            )
            SwitchPreference(
                modifier = Modifier.searchHighlightTarget("sb_hide_lock"),
                title = stringResource(R.string.title_status_bar_lyric_hide_lock_screen),
                checked = hideOnLockScreen,
                onCheckedChange = onHideOnLockScreenChange,
            )
        }
    }
}

@Composable
private fun StatusBarLyricWidthControl(
    title: String,
    maxWidth: Int,
    widthLimit: Int,
    onMaxWidthChange: (Int) -> Unit,
    onMaxWidthClick: () -> Unit,
    onMaxWidthCommit: () -> Unit,
    modifier: Modifier = Modifier,
    holdDownState: Boolean = false,
) {
    ArrowPreference(
        modifier = modifier,
        holdDownState = holdDownState,
        title = title,
        endActions = {
            Text(
                stringResource(R.string.format_status_bar_lyric_width_value, maxWidth),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        onClick = onMaxWidthClick,
        bottomAction = {
            Slider(
                value = maxWidth.coerceIn(0, widthLimit).toFloat(),
                onValueChange = { value ->
                    onMaxWidthChange(value.roundToInt().coerceIn(0, widthLimit))
                },
                valueRange = 0f..widthLimit.toFloat(),
                steps = 0,
                onValueChangeFinished = onMaxWidthCommit,
            )
        },
    )
}

private fun readDynamicWidthMaxDp(
    prefs: android.content.SharedPreferences,
    maxKey: String,
    maxWidthDp: Int,
    defaultMaxWidthDp: Int,
): Int {
    val storedMax = prefs.getInt(
        maxKey,
        defaultMaxWidthDp,
    )
    return if (storedMax < 0) defaultMaxWidthDp else storedMax.coerceIn(0, maxWidthDp)
}

@Composable
private fun StatusBarLyricPaddingDialog(
    show: Boolean,
    leftDp: Float,
    rightDp: Float,
    onDismiss: () -> Unit,
    onConfirm: (leftDp: Float, rightDp: Float) -> Unit,
) {

    val leftState = rememberTextFieldState(formatStatusBarLyricPaddingDp(leftDp))
    val rightState = rememberTextFieldState(formatStatusBarLyricPaddingDp(rightDp))
    LaunchedEffect(show) {
        if (show) {
            leftState.setTextAndPlaceCursorAtEnd(formatStatusBarLyricPaddingDp(leftDp))
            rightState.setTextAndPlaceCursorAtEnd(formatStatusBarLyricPaddingDp(rightDp))
        }
    }
    val inputValues = listOf(leftState.text.toString(), rightState.text.toString())
    val parsedValues = inputValues.map { it.toFloatOrNull() }
    val canConfirm = parsedValues.all { value ->
        value != null && value.isFinite() &&
                value in RootConstants.MIN_HOOK_STATUS_BAR_LYRIC_PADDING_DP..
                RootConstants.MAX_HOOK_STATUS_BAR_LYRIC_PADDING_DP
    }
    val labels = listOf(
        stringResource(R.string.label_status_bar_lyric_padding_left),
        stringResource(R.string.label_status_bar_lyric_padding_right),
    )

    AdaptiveDialog(
        title = stringResource(R.string.title_status_bar_lyric_padding),
        summary = stringResource(
            R.string.summary_status_bar_lyric_padding_dialog,
            formatStatusBarLyricPaddingDp(RootConstants.MIN_HOOK_STATUS_BAR_LYRIC_PADDING_DP),
            formatStatusBarLyricPaddingDp(RootConstants.MAX_HOOK_STATUS_BAR_LYRIC_PADDING_DP),
        ),
        show = show,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StatusBarLyricPaddingField(
                    state = leftState,
                    label = labels[0],
                    modifier = Modifier.weight(1f),
                )
                StatusBarLyricPaddingField(
                    state = rightState,
                    label = labels[1],
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(dialogButtonSpacing()),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                AdaptiveDialogButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                AdaptiveDialogButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        val values = inputValues.mapNotNull { it.toFloatOrNull() }
                        if (values.size == 2 && canConfirm) {
                            onConfirm(values[0], values[1])
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    role = AdaptiveDialogButtonRole.Primary,
                    enabled = canConfirm,
                )
            }
        }
    }
}

@Composable
private fun StatusBarLyricPaddingField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
) {
    AdaptiveTextField(
        state = state,
        label = label,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        inputTransformation = StatusBarLyricPaddingInputTransformation,
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = modifier,
    )
}

private fun readStatusBarLyricPaddingDp(
    prefs: SharedPreferences,
    key: String,
): Float = prefs.getFloat(
    key,
    RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP,
).takeIf { it.isFinite() }?.coerceIn(
    RootConstants.MIN_HOOK_STATUS_BAR_LYRIC_PADDING_DP,
    RootConstants.MAX_HOOK_STATUS_BAR_LYRIC_PADDING_DP,
) ?: RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_PADDING_DP

private fun readStatusBarLyricGestureValue(
    prefs: SharedPreferences,
    key: String,
    allowedValues: List<Int>,
    defaultValue: Int,
): Int {
    val fallback = defaultValue.takeIf(allowedValues::contains)
        ?: allowedValues.firstOrNull()
        ?: RootConstants.STATUS_BAR_LYRIC_GESTURE_ACTION_NONE
    return prefs.getInt(key, fallback).takeIf(allowedValues::contains) ?: fallback
}

private fun formatStatusBarLyricPaddingDp(value: Float): String =
    if (value % 1f == 0f) value.roundToInt().toString() else value.toString()

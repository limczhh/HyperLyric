// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.MusicInfoLayoutPolicy
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplayPolicy
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplaySettings
import com.lidesheng.hyperlyric.lyric.policy.LyricSecondaryContent
import com.lidesheng.hyperlyric.ui.component.ReorderableCheckboxItem
import com.lidesheng.hyperlyric.ui.component.ReorderableCheckboxList
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheetIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class ContentLayoutField(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    Title(
        key = MusicInfoLayoutPolicy.FIELD_TITLE,
        labelRes = R.string.content_layout_field_title
    ),
    Artist(
        key = MusicInfoLayoutPolicy.FIELD_ARTIST,
        labelRes = R.string.content_layout_field_artist
    ),
    Album(
        key = MusicInfoLayoutPolicy.FIELD_ALBUM,
        labelRes = R.string.content_layout_field_album
    ),
    Duration(
        key = MusicInfoLayoutPolicy.FIELD_DURATION,
        labelRes = R.string.content_layout_field_duration
    ),
    Elapsed(
        key = MusicInfoLayoutPolicy.FIELD_ELAPSED,
        labelRes = R.string.content_layout_field_elapsed
    ),
    Remaining(
        key = MusicInfoLayoutPolicy.FIELD_REMAINING,
        labelRes = R.string.content_layout_field_remaining
    ),
    ProgressPercent(
        key = MusicInfoLayoutPolicy.FIELD_PROGRESS_PERCENT,
        labelRes = R.string.content_layout_field_progress_percent
    )
}

internal enum class ContentLayoutAlignment(
    val value: Int,
    @param:StringRes val labelRes: Int
) {
    Left(
        value = RootConstants.CONTENT_ALIGNMENT_LEFT,
        labelRes = R.string.content_layout_alignment_left
    ),
    Center(
        value = RootConstants.CONTENT_ALIGNMENT_CENTER,
        labelRes = R.string.content_layout_alignment_center
    ),
    Right(
        value = RootConstants.CONTENT_ALIGNMENT_RIGHT,
        labelRes = R.string.content_layout_alignment_right
    );

    companion object {
        fun fromValue(value: Int): ContentLayoutAlignment {
            return values().firstOrNull { it.value == value } ?: Left
        }
    }
}

internal enum class ContentLayoutSeparator(
    val key: String,
    @param:StringRes val labelRes: Int
) {
    Plus(
        key = MusicInfoLayoutPolicy.SEPARATOR_PLUS,
        labelRes = R.string.content_layout_separator_plus
    ),
    Space(
        key = MusicInfoLayoutPolicy.SEPARATOR_SPACE,
        labelRes = R.string.content_layout_separator_space
    ),
    Comma(
        key = MusicInfoLayoutPolicy.SEPARATOR_COMMA,
        labelRes = R.string.content_layout_separator_comma
    ),
    IdeographicComma(
        key = MusicInfoLayoutPolicy.SEPARATOR_IDEOGRAPHIC_COMMA,
        labelRes = R.string.content_layout_separator_ideographic_comma
    ),
    Slash(
        key = MusicInfoLayoutPolicy.SEPARATOR_SLASH,
        labelRes = R.string.content_layout_separator_slash
    ),
    Hyphen(
        key = MusicInfoLayoutPolicy.SEPARATOR_HYPHEN,
        labelRes = R.string.content_layout_separator_hyphen
    ),
    None(
        key = MusicInfoLayoutPolicy.SEPARATOR_NONE,
        labelRes = R.string.content_layout_separator_none
    );

    val value: String
        get() = MusicInfoLayoutPolicy.separatorValue(key)
}

internal fun LazyListScope.musicInfoSettingsSections(
    geekMode: Boolean,
    firstLine: List<ContentLayoutField>,
    secondLine: List<ContentLayoutField>,
    separator: ContentLayoutSeparator,
    onEditField: (Int) -> Unit,
    onSeparatorChange: (ContentLayoutSeparator) -> Unit,
    musicInfoAlignment: ContentLayoutAlignment,
    onMusicInfoAlignmentChange: (ContentLayoutAlignment) -> Unit,
    hideTitleAlias: Boolean,
    onHideTitleAliasChange: (Boolean) -> Unit,
    marqueeMetadataMode: Boolean,
    onMarqueeMetadataModeChange: (Boolean) -> Unit,
    marqueeMetadataSpeed: Int,
    onMarqueeMetadataSpeedClick: () -> Unit,
    marqueeMetadataDelay: Int,
    onMarqueeMetadataDelayClick: () -> Unit,
    marqueeMetadataInfinite: Boolean,
    onMarqueeMetadataInfiniteChange: (Boolean) -> Unit,
    marqueeMetadataLoopDelay: Int,
    onMarqueeMetadataLoopClick: () -> Unit
) {
    item(key = "music_info_layout_title") {
        SmallTitle(text = stringResource(id = R.string.title_layout))
    }
    item(key = "music_info_layout_basic") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("mi_alignment"),
                    title = stringResource(id = R.string.title_content_layout_alignment),
                    items = ContentLayoutAlignment.values().map { alignment ->
                        stringResource(id = alignment.labelRes)
                    },
                    selectedIndex = musicInfoAlignment.ordinal,
                    onSelectedIndexChange = { index ->
                        ContentLayoutAlignment.values().getOrNull(index)?.let(
                            onMusicInfoAlignmentChange
                        )
                    }
                )
                if (geekMode) {
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("mi_hide_alias"),
                        title = stringResource(id = R.string.title_hide_title_alias),
                        summary = stringResource(id = R.string.summary_hide_title_alias),
                        checked = hideTitleAlias,
                        onCheckedChange = onHideTitleAliasChange
                    )
                }
            }
        }
    }
    item(key = "music_info_layout_lines") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ContentLayoutLine(
                    modifier = Modifier.searchHighlightTarget("mi_first_line"),
                    title = stringResource(id = R.string.title_content_layout_first_line),
                    fields = firstLine,
                    separator = separator,
                    onEditField = { onEditField(0) }
                )
                ContentLayoutLine(
                    modifier = Modifier.searchHighlightTarget("mi_second_line"),
                    title = stringResource(id = R.string.title_content_layout_second_line),
                    fields = secondLine,
                    separator = separator,
                    onEditField = { onEditField(1) }
                )
                if (geekMode) {
                    AdaptiveOverlayDropdownPreference(
                        modifier = Modifier.searchHighlightTarget("mi_separator"),
                        title = stringResource(id = R.string.title_content_layout_separator),
                        summary = stringResource(id = R.string.summary_content_layout_separator),
                        items = ContentLayoutSeparator.values().map { separatorOption ->
                            stringResource(id = separatorOption.labelRes)
                        },
                        selectedIndex = separator.ordinal,
                        onSelectedIndexChange = { index ->
                            ContentLayoutSeparator.values().getOrNull(index)?.let(onSeparatorChange)
                        }
                    )
                }
            }
        }
    }
    item(key = "music_info_scroll_title") {
        SmallTitle(text = stringResource(id = R.string.title_section_scroll))
    }
    item(key = "music_info_scroll") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("mi_marquee_mode"),
                    title = stringResource(id = R.string.title_marquee_metadata_mode),
                    checked = marqueeMetadataMode,
                    onCheckedChange = onMarqueeMetadataModeChange
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("mi_marquee_speed"),
                    title = stringResource(id = R.string.title_marquee_metadata_speed),
                    onClick = onMarqueeMetadataSpeedClick,
                    enabled = marqueeMetadataMode,
                    endActions = {
                        Text(
                            "$marqueeMetadataSpeed",
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = if (marqueeMetadataMode) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant
                        )
                    }
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("mi_marquee_delay"),
                    title = stringResource(id = R.string.title_marquee_metadata_delay),
                    onClick = onMarqueeMetadataDelayClick,
                    enabled = marqueeMetadataMode,
                    endActions = {
                        Text(
                            stringResource(id = R.string.format_ms, marqueeMetadataDelay),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = if (marqueeMetadataMode) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant
                        )
                    }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("mi_marquee_infinite"),
                    title = stringResource(id = R.string.title_marquee_metadata_infinite),
                    checked = marqueeMetadataInfinite,
                    onCheckedChange = onMarqueeMetadataInfiniteChange,
                    enabled = marqueeMetadataMode
                )
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("mi_marquee_loop"),
                    title = stringResource(id = R.string.title_marquee_metadata_loop),
                    onClick = onMarqueeMetadataLoopClick,
                    enabled = marqueeMetadataMode,
                    endActions = {
                        Text(
                            stringResource(
                                id = R.string.format_ms,
                                marqueeMetadataLoopDelay
                            ),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = if (marqueeMetadataMode) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant
                        )
                    }
                )
            }
        }
    }
}

internal fun LazyListScope.lyricContentSettingsSections(
    geekMode: Boolean,
    lyricAlignment: ContentLayoutAlignment,
    onLyricAlignmentChange: (ContentLayoutAlignment) -> Unit,
    afterPauseBehavior: Int,
    onAfterPauseBehaviorChange: (Int) -> Unit,
    placeholderFormat: Int,
    onPlaceholderFormatChange: (Int) -> Unit,
    placeholderMinDurationSeconds: Int,
    onPlaceholderMinDurationClick: () -> Unit,
    noLyricsBehavior: Int,
    onNoLyricsBehaviorChange: (Int) -> Unit,
    tailTimeoutBehavior: Int,
    onTailTimeoutBehaviorChange: (Int) -> Unit,
    tailTimeoutDelaySeconds: Int,
    onTailTimeoutDelayClick: () -> Unit,
    lyricPreviewEnabled: Boolean,
    onLyricPreviewEnabledChange: (Boolean) -> Unit,
    showLongInterludeCountdown: Boolean,
    onLongInterludeCountdownChange: (Boolean) -> Unit,
    longInterludeMinGapSeconds: Int,
    onLongInterludeMinGapClick: () -> Unit,
    lyricContentDisplay: LyricContentDisplaySettings,
    onEditLyricContent: () -> Unit,
    lyricContentSheetVisible: Boolean,
    onlySecondary: Boolean,
    onOnlySecondaryChange: (Boolean) -> Unit,
    swapSecondary: Boolean,
    onSwapSecondaryChange: (Boolean) -> Unit,
    autoDuet: Boolean,
    onAutoDuetChange: (Boolean) -> Unit,
    onVerbatimLyricClick: () -> Unit,
    onLyricAnimationClick: () -> Unit,
    marqueeMode: Boolean,
    onMarqueeModeChange: (Boolean) -> Unit,
    marqueeSpeed: Int,
    onMarqueeSpeedClick: () -> Unit,
    marqueeDelay: Int,
    onMarqueeDelayClick: () -> Unit,
    marqueeInfinite: Boolean,
    onMarqueeInfiniteChange: (Boolean) -> Unit,
    marqueeLoop: Int,
    onMarqueeLoopClick: () -> Unit,
    marqueeStopEnd: Boolean,
    onMarqueeStopEndChange: (Boolean) -> Unit
) {
    item(key = "lyrics_layout_title") {
        SmallTitle(text = stringResource(id = R.string.title_layout))
    }
    item(key = "lyrics_alignment") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("lc_alignment"),
                    title = stringResource(id = R.string.title_content_layout_alignment),
                    items = ContentLayoutAlignment.values().map { alignment ->
                        stringResource(id = alignment.labelRes)
                    },
                    selectedIndex = lyricAlignment.ordinal,
                    onSelectedIndexChange = { index ->
                        ContentLayoutAlignment.values().getOrNull(index)?.let(
                            onLyricAlignmentChange
                        )
                    }
                )
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("lc_auto_duet"),
                    title = stringResource(id = R.string.title_auto_duet),
                    summary = stringResource(id = R.string.summary_auto_duet),
                    checked = autoDuet,
                    onCheckedChange = onAutoDuetChange
                )
            }
        }
    }
    item(key = "lyrics_content_and_motion") {
        val displayLabels = lyricContentDisplay.order
            .filter(lyricContentDisplay::isEnabled)
            .map { content ->
                stringResource(id = content.labelRes())
            }
        val displaySummary = displayLabels
            .joinToString("→")
            .takeIf { it.isNotBlank() }
            ?: stringResource(id = R.string.summary_lyric_content_none)

        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                ArrowPreference(
                    title = stringResource(id = R.string.title_verbatim_lyric),
                    onClick = onVerbatimLyricClick
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    title = stringResource(id = R.string.title_lyric_anim),
                    onClick = onLyricAnimationClick
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ArrowPreference(
                    modifier = Modifier.searchHighlightTarget("lc_double_line_content"),
                    title = stringResource(id = R.string.title_double_line_content),
                    summary = displaySummary,
                    onClick = onEditLyricContent,
                    holdDownState = lyricContentSheetVisible
                )
                if (geekMode) {
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("lc_only_secondary"),
                        title = stringResource(id = R.string.title_only_secondary_lyric),
                        checked = onlySecondary,
                        onCheckedChange = onOnlySecondaryChange
                    )
                    SwitchPreference(
                        modifier = Modifier.searchHighlightTarget("lc_swap_secondary"),
                        title = stringResource(id = R.string.title_swap_secondary_lyric),
                        checked = swapSecondary,
                        onCheckedChange = onSwapSecondaryChange
                    )
                }
            }
        }
    }
    item(key = "lyrics_display_behavior_title") {
        SmallTitle(text = stringResource(id = R.string.title_section_display_behavior))
    }
    item(key = "lyrics_display_behavior") {
        val afterPauseOptions = listOf(
            stringResource(id = R.string.option_after_pause_default),
            stringResource(id = R.string.option_after_pause_keep)
        )
        val placeholderOptions = listOf(
            stringResource(id = R.string.option_placeholder_none),
            stringResource(id = R.string.option_placeholder_title_artist),
            stringResource(id = R.string.option_placeholder_title),
            stringResource(id = R.string.option_placeholder_countdown),
            stringResource(id = R.string.option_placeholder_countdown_amll)
        )
        val lyricBehaviorOptions = listOf(
            stringResource(id = R.string.option_lyric_behavior_keep),
            stringResource(id = R.string.option_lyric_behavior_music_info),
            stringResource(id = R.string.option_lyric_behavior_restore_default)
        )
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("lc_behavior_after_pause"),
                    title = stringResource(id = R.string.title_behavior_after_pause),
                    items = afterPauseOptions,
                    selectedIndex = afterPauseBehavior.coerceIn(0, 1),
                    onSelectedIndexChange = onAfterPauseBehaviorChange
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("lc_placeholder_format"),
                    title = stringResource(id = R.string.title_placeholder_format),
                    items = placeholderOptions,
                    selectedIndex = placeholderFormat.coerceIn(
                        RootConstants.PLACEHOLDER_FORMAT_NONE,
                        RootConstants.PLACEHOLDER_FORMAT_COUNTDOWN_AMLL
                    ),
                    onSelectedIndexChange = onPlaceholderFormatChange
                )
                if (geekMode) {
                    ArrowPreference(
                        modifier = Modifier.searchHighlightTarget("lc_placeholder_min_duration"),
                        title = stringResource(id = R.string.title_placeholder_min_duration),
                        summary = stringResource(id = R.string.summary_placeholder_min_duration),
                        endActions = {
                            Text(
                                "$placeholderMinDurationSeconds",
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        },
                        onClick = onPlaceholderMinDurationClick
                    )
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("lc_long_interlude_countdown"),
                    title = stringResource(id = R.string.title_lyric_long_interlude_countdown),
                    checked = showLongInterludeCountdown,
                    onCheckedChange = onLongInterludeCountdownChange
                )
                if (geekMode) {
                    ArrowPreference(
                        modifier = Modifier.searchHighlightTarget("lc_long_interlude_min_gap"),
                        title = stringResource(id = R.string.title_long_interlude_min_gap),
                        summary = stringResource(id = R.string.summary_long_interlude_min_gap),
                        endActions = {
                            Text(
                                "$longInterludeMinGapSeconds",
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        },
                        onClick = onLongInterludeMinGapClick
                    )
                }
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("lc_preview"),
                    title = stringResource(id = R.string.title_lyric_preview),
                    summary = stringResource(id = R.string.summary_lyric_preview),
                    checked = lyricPreviewEnabled,
                    onCheckedChange = onLyricPreviewEnabledChange
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("lc_no_lyrics_behavior"),
                    title = stringResource(id = R.string.title_no_lyrics_lyric_behavior),
                    items = lyricBehaviorOptions,
                    selectedIndex = noLyricsBehavior.coerceIn(
                        RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_KEEP,
                        RootConstants.NO_LYRICS_LYRIC_BEHAVIOR_RESTORE_DEFAULT
                    ),
                    onSelectedIndexChange = onNoLyricsBehaviorChange
                )
                AdaptiveOverlayDropdownPreference(
                    modifier = Modifier.searchHighlightTarget("lc_tail_timeout_behavior"),
                    title = stringResource(id = R.string.title_tail_timeout_behavior),
                    items = lyricBehaviorOptions,
                    selectedIndex = tailTimeoutBehavior.coerceIn(
                        RootConstants.TAIL_TIMEOUT_BEHAVIOR_KEEP,
                        RootConstants.TAIL_TIMEOUT_BEHAVIOR_RESTORE_DEFAULT
                    ),
                    onSelectedIndexChange = onTailTimeoutBehaviorChange
                )
                AnimatedVisibility(
                    visible = geekMode && tailTimeoutBehavior != RootConstants.TAIL_TIMEOUT_BEHAVIOR_KEEP
                ) {
                    ArrowPreference(
                        modifier = Modifier.searchHighlightTarget("lc_tail_timeout_delay"),
                        title = stringResource(id = R.string.title_tail_timeout_delay),
                        summary = stringResource(id = R.string.summary_tail_timeout_delay_brief),
                        endActions = {
                            Text(
                                "$tailTimeoutDelaySeconds",
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        },
                        onClick = onTailTimeoutDelayClick
                    )
                }
            }
        }
    }
    item(key = "lyrics_scroll_title") {
        SmallTitle(text = stringResource(id = R.string.title_section_scroll))
    }
    item(key = "lyrics_scroll") {
        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                SwitchPreference(
                    modifier = Modifier.searchHighlightTarget("lc_marquee"),
                    title = stringResource(id = R.string.title_lyric_marquee),
                    summary = stringResource(id = R.string.summary_lyric_marquee),
                    checked = marqueeMode,
                    onCheckedChange = onMarqueeModeChange
                )
                AnimatedVisibility(visible = marqueeMode) {
                    Column {
                        ArrowPreference(
                            modifier = Modifier.searchHighlightTarget("lc_marquee_speed"),
                            title = stringResource(id = R.string.title_marquee_speed),
                            endActions = {
                                Text(
                                    "$marqueeSpeed",
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            },
                            onClick = onMarqueeSpeedClick
                        )
                        ArrowPreference(
                            modifier = Modifier.searchHighlightTarget("lc_marquee_delay"),
                            title = stringResource(id = R.string.title_marquee_delay),
                            endActions = {
                                Text(
                                    stringResource(id = R.string.format_ms, marqueeDelay),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            },
                            onClick = onMarqueeDelayClick
                        )
                        SwitchPreference(
                            modifier = Modifier.searchHighlightTarget("lc_infinite_loop"),
                            title = stringResource(id = R.string.title_infinite_loop),
                            checked = marqueeInfinite,
                            onCheckedChange = onMarqueeInfiniteChange
                        )
                        ArrowPreference(
                            modifier = Modifier.searchHighlightTarget("lc_marquee_loop"),
                            title = stringResource(id = R.string.title_marquee_loop),
                            endActions = {
                                Text(
                                    stringResource(id = R.string.format_ms, marqueeLoop),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            },
                            onClick = onMarqueeLoopClick
                        )
                        SwitchPreference(
                            modifier = Modifier.searchHighlightTarget("lc_stop_at_end"),
                            title = stringResource(id = R.string.title_stop_at_end),
                            checked = marqueeStopEnd,
                            onCheckedChange = onMarqueeStopEndChange
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LyricContentDisplayBottomSheet(
    show: Boolean,
    currentSettings: LyricContentDisplaySettings,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    onConfirm: (LyricContentDisplaySettings) -> Unit
) {

    val initialOrder = remember {
        LyricContentDisplayPolicy.normalizeOrder(currentSettings.order)
    }
    var draftOrder by remember { mutableStateOf(initialOrder) }
    var draftSelection by remember(show, currentSettings) {
        mutableStateOf(
            LyricSecondaryContent.entries
                .filter(currentSettings::isEnabled)
                .toSet()
        )
    }
    LaunchedEffect(show) {
        if (show) {
            draftOrder = initialOrder
            draftSelection = LyricSecondaryContent.entries.filter(currentSettings::isEnabled).toSet()
        }
    }
    val checkboxItems = draftOrder.map { content ->
        ReorderableCheckboxItem(
            key = content.preferenceValue,
            title = stringResource(id = content.labelRes()),
            checked = content in draftSelection
        )
    }
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    val safeTopInset = maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        WindowInsets.captionBar.asPaddingValues().calculateTopPadding(),
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
    )
    val listState = rememberLazyListState()
    val maxSheetHeight = (windowHeight - safeTopInset).coerceAtLeast(0.dp)
    val maxListHeight = (maxSheetHeight - 110.dp).coerceAtLeast(0.dp)

    AdaptiveBottomSheet(
        show = show,
        modifier = Modifier.heightIn(max = maxSheetHeight),
        title = stringResource(id = R.string.title_double_line_content),
        enableNestedScroll = false,
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) 1000f
            else listState.firstVisibleItemScrollOffset.toFloat()
        },
        startAction = {
            AdaptiveBottomSheetIconButton(symbol = MiuixIcons.Symbol.Close, contentDescription = stringResource(id = R.string.cancel), onClick = { onDismiss() })
        },
        endAction = {
            AdaptiveIconButton(
                onClick = {
                    val settings = LyricContentDisplaySettings(
                        showTranslation = LyricSecondaryContent.TRANSLATION in draftSelection,
                        showRoma = LyricSecondaryContent.ROMA in draftSelection,
                        showNextLyric = LyricSecondaryContent.NEXT_LINE in draftSelection,
                        order = draftOrder,
                        showBackgroundVocal =
                            LyricSecondaryContent.BACKGROUND_VOCAL in draftSelection,
                        showOverlappingLine =
                            LyricSecondaryContent.OVERLAPPING_LINE in draftSelection,
                        showAutoWrap =
                            LyricSecondaryContent.AUTO_WRAP in draftSelection
                    )
                    onConfirm(settings)
                    onDismiss()
                }
            ) {
                AdaptiveTopBarIcon(
                    symbol = MiuixIcons.Symbol.Ok,
                    contentDescription = stringResource(id = R.string.confirm),
                    tint = MiuixTheme.colorScheme.onSurface
                )
            }
        },
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished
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
                ReorderableCheckboxList(
                    items = checkboxItems,
                    onCheckedChange = { key, checked ->
                        LyricSecondaryContent.fromPreferenceValue(key)?.let { content ->
                            draftSelection = if (checked) {
                                draftSelection + content
                            } else {
                                draftSelection - content
                            }
                        }
                    },
                    onMove = { fromIndex, toIndex ->
                        draftOrder = draftOrder.move(fromIndex, toIndex)
                    },
                    maxHeight = maxListHeight,
                    state = listState
                )
            }
        }
    }
}

private fun LyricSecondaryContent.labelRes(): Int = when (this) {
    LyricSecondaryContent.BACKGROUND_VOCAL -> R.string.title_background_vocal
    LyricSecondaryContent.OVERLAPPING_LINE -> R.string.title_overlapping_lyric
    LyricSecondaryContent.TRANSLATION -> R.string.title_translation
    LyricSecondaryContent.ROMA -> R.string.title_roma
    LyricSecondaryContent.NEXT_LINE -> R.string.title_next_lyric
    LyricSecondaryContent.AUTO_WRAP -> R.string.title_auto_wrap_lyric
}

private fun <T> List<T>.move(fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in indices || toIndex !in indices || fromIndex == toIndex) {
        return this
    }
    return toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
}

@Composable
private fun ContentLayoutLine(
    title: String,
    fields: List<ContentLayoutField>,
    separator: ContentLayoutSeparator,
    onEditField: () -> Unit,
    modifier: Modifier = Modifier,
    holdDownState: Boolean = false,
) {
    val fieldLabels = fields.map { field -> stringResource(id = field.labelRes) }
    val displaySummary = fieldLabels.takeIf { it.isNotEmpty() }?.joinToString(separator.value)
        ?: stringResource(id = R.string.summary_content_layout_empty_line)

    ArrowPreference(
        title = title,
        summary = displaySummary,
        onClick = onEditField,
        holdDownState = holdDownState,
        modifier = modifier.fillMaxWidth()
    )
}

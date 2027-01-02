// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.root.island.config

import android.content.SharedPreferences
import com.lidesheng.hyperlyric.common.GeekModePolicy
import com.lidesheng.hyperlyric.common.color.LyricColorSettings
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimationResolver
import com.lidesheng.hyperlyric.common.StatusBarLyricPreferences
import com.lidesheng.hyperlyric.common.SuperIslandContentStylePolicy
import com.lidesheng.hyperlyric.common.SuperIslandWidthPolicy
import com.lidesheng.hyperlyric.common.SyllablePreferencePolicy
import com.lidesheng.hyperlyric.common.getFloatCompat
import com.lidesheng.hyperlyric.lyric.policy.LyricContentDisplayPolicy
import com.lidesheng.hyperlyric.root.presentation.LyricPresentationScheduler
import com.lidesheng.hyperlyric.root.island.sizing.IslandSlotGeometryConfig
import com.lidesheng.hyperlyric.root.utils.HookLogger
import java.util.concurrent.atomic.AtomicLong

/**
 * Reads one immutable Super Island slot configuration snapshot from preferences.
 *
 * Callers should keep using [IslandSlotRuntimeConfig.from] so each lifecycle/update path obtains
 * one coherent snapshot instead of reading individual preferences at different times.
 */
internal object IslandSlotRuntimeConfigReader {
    private data class CachedSnapshot(
        val generation: Long,
        val config: IslandSlotRuntimeConfig
    )

    private val preferenceGeneration = AtomicLong(0L)
    @Volatile
    private var defaultCached: CachedSnapshot? = null
    @Volatile
    private var statusBarScopedCached: CachedSnapshot? = null

    fun invalidateCache() {
        preferenceGeneration.incrementAndGet()
        defaultCached = null
        statusBarScopedCached = null
    }

    fun read(prefs: SharedPreferences): IslandSlotRuntimeConfig {
        val generation = preferenceGeneration.get()
        val isScoped = StatusBarLyricPreferences.resolveStoredKey(
            prefs,
            RootConstants.KEY_HOOK_TEXT_SIZE
        ) != RootConstants.KEY_HOOK_TEXT_SIZE
        val cached = if (isScoped) statusBarScopedCached else defaultCached
        if (cached != null && cached.generation == generation) {
            val presentation = LyricPresentationScheduler.snapshot(prefs)
            return if (cached.config.presentation == presentation) {
                cached.config
            } else {
                cached.config.copy(presentation = presentation)
            }
        }
        val fresh = readUncached(prefs)
        val snapshot = CachedSnapshot(generation, fresh)
        if (isScoped) {
            statusBarScopedCached = snapshot
        } else {
            defaultCached = snapshot
        }
        return fresh
    }

    private fun readUncached(prefs: SharedPreferences): IslandSlotRuntimeConfig {
        val syllableSettings = SyllablePreferencePolicy.read(prefs)
        val lyricContentDisplay = LyricContentDisplayPolicy.read(prefs)
        val colorSettings = LyricColorSettings.readEffective(prefs)
        val geekActive = GeekModePolicy.isActive(prefs)
        val activeMode = prefs.getInt(
            RootConstants.KEY_HOOK_LYRIC_MODE,
            RootConstants.DEFAULT_HOOK_LYRIC_MODE
        )
        val showAlbum = SuperIslandContentStylePolicy.isAlbumCoverVisible(
            SuperIslandContentStylePolicy.readAlbumCoverStyle(prefs)
        )
        val showRhythm = SuperIslandContentStylePolicy.isMusicWaveVisible(
            SuperIslandContentStylePolicy.readMusicWaveStyle(prefs)
        )
        val disableWidthLimit = prefs.getBoolean(
            RootConstants.KEY_HOOK_ISLAND_DISABLE_WIDTH_LIMIT,
            RootConstants.DEFAULT_HOOK_ISLAND_DISABLE_WIDTH_LIMIT
        )
        val minIslandWidth = SuperIslandWidthPolicy.minIslandWidth(showAlbum, showRhythm)
        val maxIslandWidth = SuperIslandWidthPolicy.maxIslandWidth(
            showRhythm = showRhythm,
            disableWidthLimit = disableWidthLimit
        )
        val fixedIslandWidth = SuperIslandWidthPolicy.normalizeIslandWidth(
            islandWidth = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH,
                RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_CONTENT_MAX_WIDTH
            ),
            showAlbum = showAlbum,
            showRhythm = showRhythm,
            disableWidthLimit = disableWidthLimit
        )
        val widthMode = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_WIDTH_MODE,
            RootConstants.DEFAULT_HOOK_ISLAND_WIDTH_MODE
        ).coerceIn(
            RootConstants.ISLAND_WIDTH_MODE_FIXED,
            RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
        )
        val dynamicWidthEnabled =
            widthMode == RootConstants.ISLAND_WIDTH_MODE_DYNAMIC
        val dynamicMinWidth = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MIN_WIDTH,
            minIslandWidth.coerceAtLeast(RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_MIN_WIDTH)
        ).coerceIn(minIslandWidth, maxIslandWidth)
        val dynamicMaxWidth = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_MAX_WIDTH,
            fixedIslandWidth.coerceIn(
                RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_MIN_WIDTH,
                maxIslandWidth
            )
        ).coerceIn(dynamicMinWidth, maxIslandWidth)
        val effectiveMinWidth = if (dynamicWidthEnabled) {
            dynamicMinWidth
        } else {
            minIslandWidth
        }
        val effectiveMaxWidth = if (dynamicWidthEnabled) {
            dynamicMaxWidth
        } else {
            fixedIslandWidth
        }
        val dynamicWidthBasis = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS,
            RootConstants.DEFAULT_HOOK_ISLAND_DYNAMIC_WIDTH_BASIS
        ).coerceIn(
            RootConstants.ISLAND_DYNAMIC_WIDTH_BASIS_ALL,
            RootConstants.ISLAND_DYNAMIC_WIDTH_BASIS_LYRIC_ONLY
        )
        val config = IslandSlotRuntimeConfig(
            presentation = LyricPresentationScheduler.snapshot(prefs),
            activeMode = activeMode,
            leftMode = if (activeMode == 1) {
                RootConstants.ISLAND_CONTENT_MODE_LYRIC
            } else {
                readContentMode(
                    prefs,
                    RootConstants.KEY_HOOK_ISLAND_CONTENT_LEFT,
                    RootConstants.DEFAULT_HOOK_ISLAND_CONTENT_LEFT
                )
            },
            rightMode = if (activeMode == 1) {
                RootConstants.ISLAND_CONTENT_MODE_LYRIC
            } else {
                readContentMode(
                    prefs,
                    RootConstants.KEY_HOOK_ISLAND_CONTENT_RIGHT,
                    RootConstants.DEFAULT_HOOK_ISLAND_CONTENT_RIGHT
                )
            },
            geometry = IslandSlotGeometryConfig(
                isDynamicWidth = dynamicWidthEnabled,
                showAlbum = showAlbum,
                showRhythm = showRhythm,
                leftPaddingLeftDp = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_LEFT,
                    RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_LEFT
                ),
                leftPaddingRightDp = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_LEFT_PADDING_RIGHT,
                    RootConstants.DEFAULT_HOOK_ISLAND_LEFT_PADDING_RIGHT
                ),
                rightPaddingLeftDp = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_LEFT,
                    RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_LEFT
                ),
                rightPaddingRightDp = prefs.getInt(
                    RootConstants.KEY_HOOK_ISLAND_RIGHT_PADDING_RIGHT,
                    RootConstants.DEFAULT_HOOK_ISLAND_RIGHT_PADDING_RIGHT
                ),
                leftMinWidthDp = SuperIslandWidthPolicy.leftContentWidth(
                    islandWidth = effectiveMinWidth,
                    showAlbum = showAlbum,
                    showRhythm = showRhythm,
                    disableWidthLimit = disableWidthLimit
                ),
                rightMinWidthDp = effectiveMinWidth,
                leftMaxWidthDp = SuperIslandWidthPolicy.leftContentWidth(
                    islandWidth = effectiveMaxWidth,
                    showAlbum = showAlbum,
                    showRhythm = showRhythm,
                    disableWidthLimit = disableWidthLimit
                ),
                rightMaxWidthDp = effectiveMaxWidth
            ),
            dynamicWidthBasis = dynamicWidthBasis,
            pauseBehavior = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE,
                RootConstants.DEFAULT_HOOK_ISLAND_BEHAVIOR_AFTER_PAUSE
            ),
            textSizeSp = prefs.getInt(
                RootConstants.KEY_HOOK_TEXT_SIZE,
                RootConstants.DEFAULT_HOOK_TEXT_SIZE
            ),
            textSizeRatio = getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_TEXT_SIZE_RATIO,
                RootConstants.DEFAULT_HOOK_TEXT_SIZE_RATIO
            ),
            multiLineScale = getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_MULTI_LINE_SCALE,
                RootConstants.DEFAULT_HOOK_MULTI_LINE_SCALE
            
            ),
            fontWeight = prefs.getInt(
                RootConstants.KEY_HOOK_FONT_WEIGHT,
                RootConstants.DEFAULT_HOOK_FONT_WEIGHT
            ),
            fontItalic = prefs.getBoolean(
                RootConstants.KEY_HOOK_FONT_ITALIC,
                RootConstants.DEFAULT_HOOK_FONT_ITALIC
            ),
            fadingEdgeLength = prefs.getInt(
                RootConstants.KEY_HOOK_FADING_EDGE_LENGTH,
                RootConstants.DEFAULT_HOOK_FADING_EDGE_LENGTH
            ),
            gradientProgress = prefs.getBoolean(
                RootConstants.KEY_HOOK_GRADIENT_PROGRESS,
                RootConstants.DEFAULT_HOOK_GRADIENT_PROGRESS
            ),
            wordEffect = prefs.getInt(
                RootConstants.KEY_HOOK_WORD_EFFECT,
                RootConstants.DEFAULT_HOOK_WORD_EFFECT
            ),
            wordRevealAnimation = prefs.getInt(
                RootConstants.KEY_HOOK_WORD_REVEAL_ANIMATION,
                RootConstants.DEFAULT_HOOK_WORD_REVEAL_ANIMATION
            ),
            wordRevealSpeedRate = RootConstants.normalizeHookWordRevealSpeedRate(
                prefs.getInt(
                    RootConstants.KEY_HOOK_WORD_REVEAL_SPEED_RATE,
                    RootConstants.DEFAULT_HOOK_WORD_REVEAL_SPEED_RATE
                )
            ),
            lyricAlignment = RootConstants.normalizeHookContentAlignment(
                prefs.getInt(
                    RootConstants.KEY_HOOK_LYRIC_ALIGNMENT,
                    RootConstants.DEFAULT_HOOK_LYRIC_ALIGNMENT
                )
            ),
            musicInfoAlignment = RootConstants.normalizeHookContentAlignment(
                prefs.getInt(
                    RootConstants.KEY_HOOK_MUSIC_INFO_ALIGNMENT,
                    RootConstants.DEFAULT_HOOK_MUSIC_INFO_ALIGNMENT
                )
            ),
            lyricAnimationEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_ENABLE,
                RootConstants.DEFAULT_HOOK_ANIM_ENABLE
            ),
            lyricAnimationSpec = LyricAnimationResolver.resolve(prefs),
            lyricAnimationSpeedRate = RootConstants.normalizeHookAnimSpeedRate(
                prefs.getInt(
                    RootConstants.KEY_HOOK_ANIM_SPEED_RATE,
                    RootConstants.DEFAULT_HOOK_ANIM_SPEED_RATE
                )
            ),
            lyricMarqueeEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_MODE
            ),
            lyricMarqueeSpeed = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_SPEED
            ),
            lyricMarqueeDelay = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_DELAY
            ),
            lyricMarqueeLoopDelay = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_LOOP_DELAY
            ),
            lyricMarqueeInfinite = prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_INFINITE
            ),
            lyricMarqueeStopEnd = prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_STOP_END,
                RootConstants.DEFAULT_HOOK_MARQUEE_STOP_END
            ),
            metadataMarqueeEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_MODE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_MODE
            ),
            metadataMarqueeSpeed = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_SPEED,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_SPEED
            ),
            metadataMarqueeDelay = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_DELAY
            ),
            metadataMarqueeLoopDelay = prefs.getInt(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_LOOP_DELAY,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_LOOP_DELAY
            ),
            metadataMarqueeInfinite = prefs.getBoolean(
                RootConstants.KEY_HOOK_MARQUEE_METADATA_INFINITE,
                RootConstants.DEFAULT_HOOK_MARQUEE_METADATA_INFINITE
            ),
            syllableRelative = syllableSettings.relativeProgress,
            syllableHighlight = syllableSettings.relativeHighlight,
            syllableLineDisplay = syllableSettings.lineDisplay,
            onlySecondary = if (geekActive) {
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_ONLY_SECONDARY,
                    RootConstants.DEFAULT_HOOK_ONLY_SECONDARY
                )
            } else {
                RootConstants.DEFAULT_HOOK_ONLY_SECONDARY
            },
            swapSecondary = if (geekActive) {
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_SWAP_SECONDARY,
                    RootConstants.DEFAULT_HOOK_SWAP_SECONDARY
                )
            } else {
                RootConstants.DEFAULT_HOOK_SWAP_SECONDARY
            },
            autoDuet = prefs.getBoolean(
                RootConstants.KEY_HOOK_LYRIC_AUTO_DUET,
                RootConstants.DEFAULT_HOOK_LYRIC_AUTO_DUET
            ),
            amllDuetPerformance = prefs.getBoolean(
                RootConstants.KEY_HOOK_AMLL_TTML_DUET_PERFORMANCE,
                RootConstants.DEFAULT_HOOK_AMLL_TTML_DUET_PERFORMANCE
            ),
            lyricContentDisplay = lyricContentDisplay,
            textColorStyle = colorSettings.globalStyle,
            useLineColorStyles = colorSettings.useLineColorStyles,
            adaptiveBackgroundTone = colorSettings.adaptiveBackgroundTone,
            primaryTextOpacity = getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_PRIMARY_TEXT_OPACITY,
                RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_OPACITY
            ).coerceIn(
                RootConstants.MIN_HOOK_TEXT_OPACITY,
                RootConstants.MAX_HOOK_TEXT_OPACITY
            ),
            secondaryTextOpacity = getFloatCompat(
                prefs,
                RootConstants.KEY_HOOK_SECONDARY_TEXT_OPACITY,
                RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_OPACITY
            ).coerceIn(
                RootConstants.MIN_HOOK_TEXT_OPACITY,
                RootConstants.MAX_HOOK_TEXT_OPACITY
            ),
            primaryTextOpacityDarkBg = colorSettings.primary.darkBgOpacity,
            primaryTextOpacityLightBg = colorSettings.primary.lightBgOpacity,
            secondaryTextOpacityDarkBg = colorSettings.secondary.darkBgOpacity,
            secondaryTextOpacityLightBg = colorSettings.secondary.lightBgOpacity,
            primaryTextColor = prefs.getInt(
                RootConstants.KEY_HOOK_PRIMARY_TEXT_COLOR,
                RootConstants.DEFAULT_HOOK_PRIMARY_TEXT_COLOR
            ),
            secondaryTextColor = prefs.getInt(
                RootConstants.KEY_HOOK_SECONDARY_TEXT_COLOR,
                RootConstants.DEFAULT_HOOK_SECONDARY_TEXT_COLOR
            ),
            primaryTextColorDarkBg = colorSettings.primary.darkBgColor,
            primaryTextColorLightBg = colorSettings.primary.lightBgColor,
            secondaryTextColorDarkBg = colorSettings.secondary.darkBgColor,
            secondaryTextColorLightBg = colorSettings.secondary.lightBgColor,
            primaryTextColorStyle = colorSettings.primary.style,
            secondaryTextColorStyle = colorSettings.secondary.style,
            customFontPath = prefs.getString(RootConstants.KEY_HOOK_CUSTOM_FONT_PATH, null)
                .orEmpty(),
            narrowLatinFont = prefs.getBoolean(
                RootConstants.KEY_HOOK_NARROW_LATIN_FONT,
                RootConstants.DEFAULT_HOOK_NARROW_LATIN_FONT
            ),
            wordMotionEnabled = prefs.getBoolean(
                RootConstants.KEY_HOOK_WORD_MOTION_ENABLED,
                RootConstants.DEFAULT_HOOK_WORD_MOTION_ENABLED
            ),
            wordMotionCjkLift = if (geekActive) {
                getFloatCompat(
                    prefs,
                    RootConstants.KEY_HOOK_WORD_MOTION_CJK_LIFT,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT
                )
            } else {
                RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_LIFT
            },
            wordMotionCjkWave = if (geekActive) {
                getFloatCompat(
                    prefs,
                    RootConstants.KEY_HOOK_WORD_MOTION_CJK_WAVE,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE
                )
            } else {
                RootConstants.DEFAULT_HOOK_WORD_MOTION_CJK_WAVE
            },
            wordMotionLatinByCharacter = prefs.getBoolean(
                RootConstants.KEY_HOOK_WORD_MOTION_LATIN_BY_CHARACTER,
                RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_BY_CHARACTER
            ),
            wordMotionLatinLift = if (geekActive) {
                getFloatCompat(
                    prefs,
                    RootConstants.KEY_HOOK_WORD_MOTION_LATIN_LIFT,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT
                )
            } else {
                RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_LIFT
            },
            wordMotionLatinWave = if (geekActive) {
                getFloatCompat(
                    prefs,
                    RootConstants.KEY_HOOK_WORD_MOTION_LATIN_WAVE,
                    RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE
                )
            } else {
                RootConstants.DEFAULT_HOOK_WORD_MOTION_LATIN_WAVE
            },
            wordHighlightUnsungOpacity = colorSettings.wordHighlight.unsungOpacity,
            wordHighlightSungOpacity = colorSettings.wordHighlight.sungOpacity,
            statusBarMusicInfoTopLine = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_MUSIC_INFO_TOP_LINE
            ),
            swapMusicInfoLyricStyle = prefs.getBoolean(
                RootConstants.KEY_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE,
                RootConstants.DEFAULT_HOOK_STATUS_BAR_LYRIC_SWAP_MUSIC_INFO_LYRIC_STYLE
            )
        )
        if (!HookLogger.isDebugEnabled) return config
        val summary = listOf(
            "mode=${config.activeMode}/${config.leftMode}/${config.rightMode}",
            "width=${config.geometry.isDynamicWidth}:${config.geometry.leftMinWidthDp}-" +
                    "${config.geometry.leftMaxWidthDp}/${config.geometry.rightMinWidthDp}-" +
                    "${config.geometry.rightMaxWidthDp}",
            "album=${config.geometry.showAlbum}",
            "rhythm=${config.geometry.showRhythm}",
            "pause=${config.pauseBehavior}",
            "text=${config.textSizeSp}/${config.textSizeRatio}/${config.fontWeight}/${config.fontItalic}",
            "alignment=${config.musicInfoAlignment}/${config.lyricAlignment}",
            "animation=${config.lyricAnimationEnabled}:${config.lyricAnimationSpec.id}:${config.lyricAnimationSpeedRate}",
            "wordReveal=${config.wordEffect}:${config.wordRevealAnimation}:${config.wordRevealSpeedRate}",
            "marquee=${config.lyricMarqueeEnabled}:${config.lyricMarqueeSpeed}",
            "metadataMarquee=${config.metadataMarqueeEnabled}:${config.metadataMarqueeSpeed}",
            "secondaryTransform=${config.onlySecondary}/${config.swapSecondary}",
            "autoDuet=${config.autoDuet}",
            "lyricContent=${config.lyricContentDisplay.showTranslation}/" +
                    "${config.lyricContentDisplay.showRoma}/" +
                    "${config.lyricContentDisplay.showNextLyric}/" +
                    "${config.lyricContentDisplay.showBackgroundVocal}/" +
                    "${config.lyricContentDisplay.showOverlappingLine}/" +
                    "${config.lyricContentDisplay.showAutoWrap}/" +
                    config.lyricContentDisplay.order.joinToString(",") {
                        it.preferenceValue
                    },
            "syllable=${config.syllableLineDisplay}/${config.syllableRelative}/${config.syllableHighlight}",
            "color=${config.textColorStyle}",
            "font=${config.customFontPath.isNotBlank()}/${config.narrowLatinFont}",
            "wordMotion=${config.wordMotionEnabled}",
            "wordHighlight=${config.wordHighlightUnsungOpacity}/" +
                    "${config.wordHighlightSungOpacity}"
        ).joinToString(",")
        HookLogger.dState(
            stateId = "IslandSlotRuntimeConfig",
            tag = "IslandSlotRuntimeConfig",
            state = summary
        ) {
            "超级岛歌词实际配置: $summary, styleSignature=${config.styleSignature.hashCode()}"
        }
        return config
    }

    private fun readContentMode(
        prefs: SharedPreferences,
        key: String,
        defaultValue: Int
    ): Int {
        return prefs.getInt(key, defaultValue).takeIf {
            it == RootConstants.ISLAND_CONTENT_MODE_NONE ||
                    it == RootConstants.ISLAND_CONTENT_MODE_LYRIC ||
                    it == RootConstants.ISLAND_CONTENT_MODE_CUSTOM_MUSIC_INFO
        } ?: defaultValue
    }
}

// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint

/**
 * 通过 Android 16+ AppFunctions 向具备系统特权权限的 Agent 暴露 HyperLyric 配置与控制能力
 * （服务端受 `BIND_APP_FUNCTION_SERVICE` 保护，调用方需持有 `EXECUTE_APP_FUNCTIONS`）。
 */
@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "HyperLyricAppFunctionServiceImpl",
    appFunctionXmlFileName = "hyperlyric_app_functions"
)
abstract class HyperLyricAppFunctionService : AppFunctionService() {

    private val repository: AppFunctionSettingsRepository by lazy {
        AppFunctionSettingsRepository(applicationContext)
    }

    private val advancedRepository: AppFunctionAdvancedRepository by lazy {
        AppFunctionAdvancedRepository(applicationContext)
    }

    /**
     * 获取 HyperLyric 当前整体运行状态。
     *
     * 修改配置前建议先调用此方法，查看 Xposed 连接状态、当前歌词模式以及焦点通知/超级岛白名单开关。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getHyperLyricStatus(): HyperLyricStatusResult = repository.getStatus()

    /**
     * 获取 HyperLyric 歌词内容、外观、布局、增强、白名单及媒体卡片关键配置快照。
     *
     * @param target 要查询的排版作用域：`"current"`（当前激活）、`"super_island"`（超级岛）或 `"status_bar"`（状态栏）。不传时默认 `"current"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getLyricSettingsSummary(
        target: String? = null,
    ): LyricSettingsSummaryResult = repository.getSettingsSummary(target ?: "current")

    /**
     * 开启或关闭 SystemUI Xposed 歌词总开关。
     *
     * @param enabled `true` 开启 Xposed 歌词，`false` 关闭。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setHookLyricEnabled(
        enabled: Boolean,
    ): ConfigUpdateResult = repository.setHookLyricEnabled(enabled)

    /**
     * 切换 Xposed 歌词显示类型。
     *
     * @param lyricType 目标显示类型：`"super_island"`（超级岛）或 `"status_bar"`（状态栏）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setLyricDisplayType(
        lyricType: String,
    ): ConfigUpdateResult = repository.setLyricDisplayType(lyricType)

    /**
     * 切换 Xposed 歌词源。
     *
     * @param source 歌词源标识：`"lyricon"`、`"superlyric"` 或 `"lyricinfo"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setHookLyricSource(
        source: String,
    ): ConfigUpdateResult = repository.setHookLyricSource(source)

    /**
     * 开启或关闭非 Root 通知型歌词服务。
     *
     * @param enabled `true` 开启通知型歌词并尝试绑定通知监听服务，`false` 关闭。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setNotificationLyricEnabled(
        enabled: Boolean,
    ): ConfigUpdateResult = repository.setNotificationLyricEnabled(enabled)

    /**
     * 更新歌词内容显示选项，仅修改非空参数。
     *
     * @param showTranslation 是否显示歌词翻译。
     * @param showRoma 是否显示罗马音。
     * @param showNextLine 是否在副行显示下一句歌词。
     * @param showBackgroundVocal 是否显示和声歌词。
     * @param showOverlappingLine 是否显示重叠歌词行。
     * @param showAutoWrap 是否启用长歌词自动换行到副行。
     * @param longInterludeCountdown 是否启用长间奏倒计时点。
     * @param placeholderFormat 占位符格式：`"none"`、`"title_artist"`、`"title"`、`"countdown"` 或 `"countdown_amll"`。
     * @param noLyricsBehavior 无歌词时的行为：`"keep"`、`"music_info"` 或 `"restore_default"`。
     * @param behaviorAfterPause 暂停后的行为枚举值（0、1 或 2）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricContentSettings(
        showTranslation: Boolean? = null,
        showRoma: Boolean? = null,
        showNextLine: Boolean? = null,
        showBackgroundVocal: Boolean? = null,
        showOverlappingLine: Boolean? = null,
        showAutoWrap: Boolean? = null,
        longInterludeCountdown: Boolean? = null,
        placeholderFormat: String? = null,
        noLyricsBehavior: String? = null,
        behaviorAfterPause: Int? = null,
    ): ConfigUpdateResult = repository.updateLyricContentSettings(
        showTranslation = showTranslation,
        showRoma = showRoma,
        showNextLine = showNextLine,
        showBackgroundVocal = showBackgroundVocal,
        showOverlappingLine = showOverlappingLine,
        showAutoWrap = showAutoWrap,
        longInterludeCountdown = longInterludeCountdown,
        placeholderFormat = placeholderFormat,
        noLyricsBehavior = noLyricsBehavior,
        behaviorAfterPause = behaviorAfterPause,
    )

    /**
     * 更新歌词字体排版与视觉外观设置，仅修改非空参数。
     *
     * @param target 要修改的排版作用域：`"current"`、`"super_island"` 或 `"status_bar"`。不传时默认 `"current"`。
     * @param textSize 歌词字号（sp，范围 8～32）。
     * @param multiLineScale 副行缩放比例（范围 0.30～1.20）。
     * @param fontWeight 字重（范围 100～900）。
     * @param fontItalic 是否启用斜体。
     * @param textColorStyle 文字颜色样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"follow_status_bar"`。
     * @param gradientProgress 是否启用渐变进度。
     * @param wordEffect 逐字效果：`"highlight"`（高亮）或 `"reveal"`（浮现）。
     * @param animEnabled 是否启用歌词切换动画。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricAppearanceSettings(
        target: String? = null,
        textSize: Int? = null,
        multiLineScale: Float? = null,
        fontWeight: Int? = null,
        fontItalic: Boolean? = null,
        textColorStyle: String? = null,
        gradientProgress: Boolean? = null,
        wordEffect: String? = null,
        animEnabled: Boolean? = null,
    ): ConfigUpdateResult = repository.updateLyricAppearanceSettings(
        target = target ?: "current",
        textSize = textSize,
        multiLineScale = multiLineScale,
        fontWeight = fontWeight,
        fontItalic = fontItalic,
        textColorStyle = textColorStyle,
        gradientProgress = gradientProgress,
        wordEffect = wordEffect,
        animEnabled = animEnabled,
    )

    /**
     * 更新状态栏歌词或超级岛歌词的布局与交互设置，仅修改非空参数。
     *
     * @param statusBarPortraitMaxWidthDp 状态栏歌词竖屏最大宽度（dp，范围 0～200）。
     * @param statusBarLandscapeMaxWidthDp 状态栏歌词横屏最大宽度（dp，范围 0～400）。
     * @param statusBarAdjustForIsland 状态栏歌词是否自动避让超级岛。
     * @param statusBarHideOnLockScreen 状态栏歌词是否在锁屏时隐藏。
     * @param statusBarClockHideBehavior 状态栏时钟隐藏行为：`"none"`、`"while_playing"` 或 `"when_island_present"`。
     * @param statusBarNotificationIconBehavior 状态栏通知图标行为：`"none"`、`"hide_while_playing"` 或 `"move_right_while_playing"`。
     * @param statusBarIconEnabled 状态栏歌词图标是否开启。
     * @param statusBarIconStyle 状态栏图标样式：`"music_cover"`、`"circle_cover"`、`"rotating_cover"`、`"app_icon"` 或 `"monochrome"`。
     * @param islandWidthMode 超级岛宽度模式：`"fixed"`（固定）或 `"dynamic"`（动态）。
     * @param islandDynamicMinWidthDp 超级岛动态最小宽度（dp，范围 22～170）。
     * @param islandDynamicMaxWidthDp 超级岛动态最大宽度（dp，范围 22～170）。
     * @param islandAlbumCoverStyle 超级岛专辑封面样式：`"default"`、`"circle"`、`"app_icon"`、`"rotating_circle"`、`"hidden"` 或 `"monochrome"`。
     * @param islandMusicWaveStyle 超级岛音律波样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"hidden"`。
     * @param islandLongPressBehavior 超级岛长按行为：`"lyric_share"`、`"toggle_playback"` 或 `"default"`。
     * @param islandSwipeBehavior 超级岛滑动行为：`"default"`、`"track_switch"` 或 `"track_switch_reversed"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricLayoutSettings(
        statusBarPortraitMaxWidthDp: Int? = null,
        statusBarLandscapeMaxWidthDp: Int? = null,
        statusBarAdjustForIsland: Boolean? = null,
        statusBarHideOnLockScreen: Boolean? = null,
        statusBarClockHideBehavior: String? = null,
        statusBarNotificationIconBehavior: String? = null,
        statusBarIconEnabled: Boolean? = null,
        statusBarIconStyle: String? = null,
        islandWidthMode: String? = null,
        islandDynamicMinWidthDp: Int? = null,
        islandDynamicMaxWidthDp: Int? = null,
        islandAlbumCoverStyle: String? = null,
        islandMusicWaveStyle: String? = null,
        islandLongPressBehavior: String? = null,
        islandSwipeBehavior: String? = null,
    ): ConfigUpdateResult = repository.updateLyricLayoutSettings(
        statusBarPortraitMaxWidthDp = statusBarPortraitMaxWidthDp,
        statusBarLandscapeMaxWidthDp = statusBarLandscapeMaxWidthDp,
        statusBarAdjustForIsland = statusBarAdjustForIsland,
        statusBarHideOnLockScreen = statusBarHideOnLockScreen,
        statusBarClockHideBehavior = statusBarClockHideBehavior,
        statusBarNotificationIconBehavior = statusBarNotificationIconBehavior,
        statusBarIconEnabled = statusBarIconEnabled,
        statusBarIconStyle = statusBarIconStyle,
        islandWidthMode = islandWidthMode,
        islandDynamicMinWidthDp = islandDynamicMinWidthDp,
        islandDynamicMaxWidthDp = islandDynamicMaxWidthDp,
        islandAlbumCoverStyle = islandAlbumCoverStyle,
        islandMusicWaveStyle = islandMusicWaveStyle,
        islandLongPressBehavior = islandLongPressBehavior,
        islandSwipeBehavior = islandSwipeBehavior,
    )

    /**
     * 更新非敏感的歌词增强开关（AMLL TTML 与 AI 翻译）。
     * 出于安全考虑，API Key、Base URL 与系统提示词不对外暴露。
     *
     * @param amllTtmlEnabled 是否启用 AMLL TTML 歌词增强。
     * @param aiTranslationEnabled 是否启用 AI 歌词翻译增强。
     * @param aiTranslationTargetLang AI 翻译目标语言名称（1～32 个字符）。
     * @param aiTranslationSkipExisting AI 翻译是否跳过已有翻译的歌曲。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricEnhancementToggles(
        amllTtmlEnabled: Boolean? = null,
        aiTranslationEnabled: Boolean? = null,
        aiTranslationTargetLang: String? = null,
        aiTranslationSkipExisting: Boolean? = null,
    ): ConfigUpdateResult = repository.updateLyricEnhancementToggles(
        amllTtmlEnabled = amllTtmlEnabled,
        aiTranslationEnabled = aiTranslationEnabled,
        aiTranslationTargetLang = aiTranslationTargetLang,
        aiTranslationSkipExisting = aiTranslationSkipExisting,
    )

    /**
     * 更新通知栏或超级岛展开态媒体卡片视觉样式，仅修改非空参数。
     *
     * @param target 目标媒体卡片：`"notification"`（通知栏）或 `"island_expanded"`（超级岛展开态）。
     * @param layoutStyle 布局风格：`"system"`、`"ios"`、`"coloros"`、`"oneui"`、`"miui"` 或 `"pixel"`。
     * @param backgroundStyle 背景风格：`"default"`、`"cover_art"`、`"blurred_cover"`、`"radial_gradient"`、`"linear_gradient"` 或 `"soft_cover"`。
     * @param coverStyle 封面样式：`"default"`、`"circle"`、`"rotating_circle"` 或 `"hidden"`。
     * @param ambientFlowMode 流光模式：`"default"`、`"dynamic"`、`"disabled"`、`"cover_color"` 或 `"custom_full"`。
     * @param themeMode 主题模式：`"follow_system"`、`"always_light"` 或 `"always_dark"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateMediaCardStyle(
        target: String,
        layoutStyle: String? = null,
        backgroundStyle: String? = null,
        coverStyle: String? = null,
        ambientFlowMode: String? = null,
        themeMode: String? = null,
    ): ConfigUpdateResult = repository.updateMediaCardStyle(
        target = target,
        layoutStyle = layoutStyle,
        backgroundStyle = backgroundStyle,
        coverStyle = coverStyle,
        ambientFlowMode = ambientFlowMode,
        themeMode = themeMode,
    )

    /**
     * 更新 HyperOS 焦点通知与超级岛白名单移除开关。
     *
     * @param removeFocusWhitelist 是否移除 HyperOS 焦点通知白名单。
     * @param removeIslandWhitelist 是否移除 HyperOS 超级岛白名单。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateWhitelistBypassSettings(
        removeFocusWhitelist: Boolean? = null,
        removeIslandWhitelist: Boolean? = null,
    ): ConfigUpdateResult = repository.updateWhitelistBypassSettings(
        removeFocusWhitelist = removeFocusWhitelist,
        removeIslandWhitelist = removeIslandWhitelist,
    )

    /**
     * 通过 libxposed API 102 请求 SystemUI 模块热重载，使 Hook 设置变更立即生效。
     *
     * @param reason 描述本次触发热重载原因的简短标签。不传时默认 `"app_function"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun requestSystemUiHotReload(
        reason: String? = null,
    ): HotReloadRequestResult = repository.requestSystemUiHotReload(reason ?: "app_function")

    /**
     * 开启或关闭极客模式，行为与 App 设置页完全一致。
     *
     * 极客模式由两个状态组成：UI 开关 `geekModeEnabled`（`KEY_GEEK_MODE`）与 Hook 侧生效开关 `geekSettingsActive`（`KEY_HOOK_GEEK_SETTINGS_ACTIVE`）。
     * 当 `enabled=true` 时同时开启两者；当 `enabled=false` 时通过 `disableBehavior` 控制已修改的极客项如何处理。
     *
     * @param enabled `true` 开启极客模式并使极客项生效，`false` 关闭极客模式。
     * @param disableBehavior 仅在 `enabled=false` 时生效，对应 UI 关闭弹窗的三个选项：
     * `"keep_inactive"`（默认，保留数值但不生效）、`"keep_active"`（保留数值并且生效）、`"reset"`（重置极客项数值并恢复默认生效状态）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setGeekModeEnabled(
        enabled: Boolean,
        disableBehavior: String? = null,
    ): ConfigUpdateResult = advancedRepository.setGeekModeEnabled(
        enabled = enabled,
        disableBehavior = disableBehavior ?: "keep_inactive",
    )

    /**
     * 【极客项】设置指定 Lyricon 歌词源应用的延迟偏移（毫秒）。
     * 若 `geekSettingsActive=false`，数值会保存但不会在 Hook 侧生效。
     *
     * @param providerPackage 目标音乐或歌词源应用包名。
     * @param delayMs 延迟偏移（毫秒，范围 -5000～5000，正值延后，负值提前）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun setLyriconProviderDelay(
        providerPackage: String,
        delayMs: Int,
    ): ConfigUpdateResult = advancedRepository.setLyriconProviderDelay(providerPackage, delayMs)

    /**
     * 查询内置歌词动画预设 ID、当前自定义动画草稿 JSON 及已保存的自定义动画列表。
     * 建议在修改或生成自定义动画前先调用此方法。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun listCustomLyricAnimations(): CustomLyricAnimationsResult =
        advancedRepository.listCustomLyricAnimations()

    /**
     * 更新歌词切换动画开关、选中的动画 ID、速度倍率及是否使用自定义草稿。
     *
     * @param animEnabled 是否启用歌词切换动画。
     * @param animId 动画 ID：内置预设（`fade`/`slide_up`/`slide_down`/`slide_left`/`slide_right`/`zoom`/`landing`/`bounce_up`）或以 `user:` 开头的自定义动画 ID。
     * @param animSpeedRate 动画速度倍率百分比：`75`、`100`、`125`、`150`、`175`、`200` 或 `300`。
     * @param customEnabled 【极客项】是否启用自定义动画草稿。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricAnimationSettings(
        animEnabled: Boolean? = null,
        animId: String? = null,
        animSpeedRate: Int? = null,
        customEnabled: Boolean? = null,
    ): ConfigUpdateResult = advancedRepository.updateLyricAnimationSettings(
        animEnabled = animEnabled,
        animId = animId,
        animSpeedRate = animSpeedRate,
        customEnabled = customEnabled,
    )

    /**
     * 【极客项】解析并应用自定义歌词切换动画 JSON。所有数值会自动夹紧到合法范围，缺失字段使用默认值。
     * 若 `geekSettingsActive=false`，草稿会保存但不会在 Hook 侧生效。
     *
     * JSON 结构示例：
     * `{"name":"轻柔上滑","out":{"d":220,"e":"ACCELERATE","a":[1,0],"y":[0,-0.2]},"in":{"d":380,"e":"OVERSHOOT","t":1.4,"a":[0,1],"y":[0.25,0],"sx":[0.92,1],"sy":[0.92,1]}}`
     *
     * 阶段字段说明：`d`=时长ms(50~2000)，`dl`=延迟ms(0~1000)，`e`=缓动(`LINEAR`/`ACCELERATE`/`DECELERATE`/`STANDARD`/`STRONG_DECELERATE`/`OVERSHOOT`)，
     * `t`=过冲张力(0~5)，`a`=透明度[from,to](0~1)，`x`/`y`=位移比例[from,to](-1~1)，`sx`/`sy`=缩放[from,to](0~3)，
     * `r`/`rx`/`ry`=旋转角度[from,to](-720~720)，`px`/`py`=轴心比例(0~1)。
     *
     * @param animationJson 自定义动画 `LyricAnimSpec` JSON 字符串，必须包含 `out` 和 `in` 对象。
     * @param enableAnimation 应用后是否同时开启歌词切换动画总开关。不传时默认 `true`。
     * @param saveToList 是否同时保存到用户自定义动画列表（最多 10 个）。不传时默认 `false`。
     * @param activateSaved 当 `saveToList=true` 时是否直接选中已保存条目作为当前动画。不传时默认 `false`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun applyCustomLyricAnimation(
        animationJson: String,
        enableAnimation: Boolean? = null,
        saveToList: Boolean? = null,
        activateSaved: Boolean? = null,
    ): ApplyCustomAnimationResult = advancedRepository.applyCustomLyricAnimation(
        animationJson = animationJson,
        enableAnimation = enableAnimation ?: true,
        saveToList = saveToList ?: false,
        activateSaved = activateSaved ?: false,
    )

    /**
     * 更新歌词与歌曲元数据两套跑马灯（滚动）设置，仅修改非空参数。
     *
     * @param lyricEnabled 歌词跑马灯开关。
     * @param lyricSpeed 歌词滚动速度（1～200）。
     * @param lyricDelayMs 歌词首次滚动延迟（ms，0～20000）。
     * @param lyricLoopDelayMs 歌词循环滚动间隔（ms，0～20000）。
     * @param lyricInfinite 歌词是否无限循环滚动。
     * @param lyricStopAtEnd 歌词滚动至末尾后是否停顿。
     * @param metadataEnabled 元数据（歌名/歌手）跑马灯开关。
     * @param metadataSpeed 元数据滚动速度（1～200）。
     * @param metadataDelayMs 元数据首次滚动延迟（ms，0～20000）。
     * @param metadataLoopDelayMs 元数据循环滚动间隔（ms，0～20000）。
     * @param metadataInfinite 元数据是否无限循环滚动。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateMarqueeSettings(
        lyricEnabled: Boolean? = null,
        lyricSpeed: Int? = null,
        lyricDelayMs: Int? = null,
        lyricLoopDelayMs: Int? = null,
        lyricInfinite: Boolean? = null,
        lyricStopAtEnd: Boolean? = null,
        metadataEnabled: Boolean? = null,
        metadataSpeed: Int? = null,
        metadataDelayMs: Int? = null,
        metadataLoopDelayMs: Int? = null,
        metadataInfinite: Boolean? = null,
    ): ConfigUpdateResult = advancedRepository.updateMarqueeSettings(
        lyricEnabled = lyricEnabled,
        lyricSpeed = lyricSpeed,
        lyricDelayMs = lyricDelayMs,
        lyricLoopDelayMs = lyricLoopDelayMs,
        lyricInfinite = lyricInfinite,
        lyricStopAtEnd = lyricStopAtEnd,
        metadataEnabled = metadataEnabled,
        metadataSpeed = metadataSpeed,
        metadataDelayMs = metadataDelayMs,
        metadataLoopDelayMs = metadataLoopDelayMs,
        metadataInfinite = metadataInfinite,
    )

    /**
     * 更新歌词高级内容、副行顺序与时序阈值，仅修改非空参数。
     * 其中标注【极客项】的参数仅在 `geekSettingsActive=true` 时生效。
     *
     * @param onlySecondary 【极客项】是否仅显示翻译/罗马音（副行）。
     * @param swapSecondary 【极客项】是否对调主行与副行位置。
     * @param secondaryOrder 副行优先级顺序，逗号分隔：`background_vocal,overlapping_line,translation,next_line,roma`。
     * @param autoDuet 是否启用自动对唱样式。
     * @param lyricPreview 是否启用歌词预览。
     * @param disableBuiltinLyriconCentral 是否禁用内置 Lyricon Central。
     * @param tailTimeoutBehavior 尾奏超时行为：`"keep"`、`"music_info"` 或 `"restore_default"`。
     * @param tailTimeoutDelaySeconds 【极客项】尾奏超时秒数（0～30）。
     * @param placeholderMinDurationSeconds 【极客项】占位符显示最小时长秒数（0～30）。
     * @param longInterludeMinGapSeconds 【极客项】长间奏倒计时最小间隔秒数（1～30）。
     * @param lyricMode 歌词模式整数值（0～5）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricTimingAndAdvancedContent(
        onlySecondary: Boolean? = null,
        swapSecondary: Boolean? = null,
        secondaryOrder: String? = null,
        autoDuet: Boolean? = null,
        lyricPreview: Boolean? = null,
        disableBuiltinLyriconCentral: Boolean? = null,
        tailTimeoutBehavior: String? = null,
        tailTimeoutDelaySeconds: Int? = null,
        placeholderMinDurationSeconds: Int? = null,
        longInterludeMinGapSeconds: Int? = null,
        lyricMode: Int? = null,
    ): ConfigUpdateResult = advancedRepository.updateLyricTimingAndAdvancedContent(
        onlySecondary = onlySecondary,
        swapSecondary = swapSecondary,
        secondaryOrder = secondaryOrder,
        autoDuet = autoDuet,
        lyricPreview = lyricPreview,
        disableBuiltinLyriconCentral = disableBuiltinLyriconCentral,
        tailTimeoutBehavior = tailTimeoutBehavior,
        tailTimeoutDelaySeconds = tailTimeoutDelaySeconds,
        placeholderMinDurationSeconds = placeholderMinDurationSeconds,
        longInterludeMinGapSeconds = longInterludeMinGapSeconds,
        lyricMode = lyricMode,
    )

    /**
     * 更新逐字歌词效果、不透明度及中英文动效微调参数，仅修改非空参数。
     * 其中标注【极客项】的参数仅在 `geekSettingsActive=true` 时生效。
     *
     * @param wordEffect 逐字效果：`"highlight"`（高亮）或 `"reveal"`（浮现）。
     * @param wordRevealAnimation 浮现动画类型整数值（0～10）。
     * @param wordRevealSpeedRate 浮现速度倍率：`50`、`75`、`100`、`125`、`150`、`175` 或 `200`。
     * @param syllableRelative 是否使用相对音节时间。
     * @param syllableHighlight 是否开启音节高亮。
     * @param syllableLineDisplay 是否启用音节整行显示。
     * @param unsungOpacity 【极客项】未演唱歌词不透明度（0.0～1.0）。
     * @param sungOpacity 【极客项】已演唱歌词不透明度（0.0～1.0）。
     * @param wordMotionEnabled 是否开启逐字上浮动效。
     * @param cjkLift 【极客项】中文上浮系数（0.0～0.20）。
     * @param cjkWave 【极客项】中文波长系数（0.0～2.0）。
     * @param latinByCharacter 英文是否按字符执行动效。
     * @param latinLift 【极客项】英文上浮系数（0.0～0.20）。
     * @param latinWave 【极客项】英文波长系数（0.0～2.0）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateWordEffectAndMotionSettings(
        wordEffect: String? = null,
        wordRevealAnimation: Int? = null,
        wordRevealSpeedRate: Int? = null,
        syllableRelative: Boolean? = null,
        syllableHighlight: Boolean? = null,
        syllableLineDisplay: Boolean? = null,
        unsungOpacity: Float? = null,
        sungOpacity: Float? = null,
        wordMotionEnabled: Boolean? = null,
        cjkLift: Float? = null,
        cjkWave: Float? = null,
        latinByCharacter: Boolean? = null,
        latinLift: Float? = null,
        latinWave: Float? = null,
    ): ConfigUpdateResult = advancedRepository.updateWordEffectAndMotionSettings(
        wordEffect = wordEffect,
        wordRevealAnimation = wordRevealAnimation,
        wordRevealSpeedRate = wordRevealSpeedRate,
        syllableRelative = syllableRelative,
        syllableHighlight = syllableHighlight,
        syllableLineDisplay = syllableLineDisplay,
        unsungOpacity = unsungOpacity,
        sungOpacity = sungOpacity,
        wordMotionEnabled = wordMotionEnabled,
        cjkLift = cjkLift,
        cjkWave = cjkWave,
        latinByCharacter = latinByCharacter,
        latinLift = latinLift,
        latinWave = latinWave,
    )

    /**
     * 更新歌词字号比例、渐隐边缘、字体及对齐方式，仅修改非空参数。
     *
     * @param target 作用域：`"current"`、`"super_island"` 或 `"status_bar"`。
     * @param textSizeRatio 文字大小比例（0.1～1.0）。
     * @param fadingEdgeLength 边缘渐隐长度（0～100）。
     * @param narrowLatinFont 是否启用窄拉丁字体。
     * @param customFontPath 自定义字体文件路径（空字符串表示恢复默认）。
     * @param lyricAlignment 歌词对齐方式：`"left"`、`"center"` 或 `"right"`。
     * @param musicInfoAlignment 音乐信息对齐方式：`"left"`、`"center"` 或 `"right"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricTypographyExtras(
        target: String? = null,
        textSizeRatio: Float? = null,
        fadingEdgeLength: Int? = null,
        narrowLatinFont: Boolean? = null,
        customFontPath: String? = null,
        lyricAlignment: String? = null,
        musicInfoAlignment: String? = null,
    ): ConfigUpdateResult = advancedRepository.updateLyricTypographyExtras(
        target = target ?: "current",
        textSizeRatio = textSizeRatio,
        fadingEdgeLength = fadingEdgeLength,
        narrowLatinFont = narrowLatinFont,
        customFontPath = customFontPath,
        lyricAlignment = lyricAlignment,
        musicInfoAlignment = musicInfoAlignment,
    )

    /**
     * 【极客项】更新主/副行独立颜色样式、深浅背景自定义颜色（ARGB 整数）与不透明度，仅修改非空参数。
     * 本方法全部参数属于极客模式，仅在 `geekSettingsActive=true` 时生效。
     *
     * @param target 作用域：`"current"`、`"super_island"` 或 `"status_bar"`。
     * @param adaptiveBackgroundTone 是否启用深浅背景自适应。
     * @param primaryColorStyle 主行颜色样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"custom"`。
     * @param secondaryColorStyle 副行颜色样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"custom"`。
     * @param primaryDarkBgColor 主行深色背景自定义颜色（ARGB 整数）。
     * @param primaryLightBgColor 主行浅色背景自定义颜色（ARGB 整数）。
     * @param secondaryDarkBgColor 副行深色背景自定义颜色（ARGB 整数）。
     * @param secondaryLightBgColor 副行浅色背景自定义颜色（ARGB 整数）。
     * @param primaryDarkBgOpacity 主行深色背景不透明度（0.0～1.0）。
     * @param primaryLightBgOpacity 主行浅色背景不透明度（0.0～1.0）。
     * @param secondaryDarkBgOpacity 副行深色背景不透明度（0.0～1.0）。
     * @param secondaryLightBgOpacity 副行浅色背景不透明度（0.0～1.0）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricLineColorSettings(
        target: String? = null,
        adaptiveBackgroundTone: Boolean? = null,
        primaryColorStyle: String? = null,
        secondaryColorStyle: String? = null,
        primaryDarkBgColor: Int? = null,
        primaryLightBgColor: Int? = null,
        secondaryDarkBgColor: Int? = null,
        secondaryLightBgColor: Int? = null,
        primaryDarkBgOpacity: Float? = null,
        primaryLightBgOpacity: Float? = null,
        secondaryDarkBgOpacity: Float? = null,
        secondaryLightBgOpacity: Float? = null,
    ): ConfigUpdateResult = advancedRepository.updateLyricLineColorSettings(
        target = target ?: "current",
        adaptiveBackgroundTone = adaptiveBackgroundTone,
        primaryColorStyle = primaryColorStyle,
        secondaryColorStyle = secondaryColorStyle,
        primaryDarkBgColor = primaryDarkBgColor,
        primaryLightBgColor = primaryLightBgColor,
        secondaryDarkBgColor = secondaryDarkBgColor,
        secondaryLightBgColor = secondaryLightBgColor,
        primaryDarkBgOpacity = primaryDarkBgOpacity,
        primaryLightBgOpacity = primaryLightBgOpacity,
        secondaryDarkBgOpacity = secondaryDarkBgOpacity,
        secondaryLightBgOpacity = secondaryLightBgOpacity,
    )

    /**
     * 更新状态栏歌词的完整布局、隐藏策略、图标与手势设置，仅修改非空参数。
     * 其中标注【极客项】的参数仅在 `geekSettingsActive=true` 时生效。
     *
     * @param insertionOrder 【极客项】插入位置：`"before_clock"` 或 `"after_clock"`。
     * @param contentMode 【极客项】内容模式：`"none"`、`"lyric"` 或 `"music_info"`。
     * @param musicInfoTopLine 主行常驻音乐信息（仅在状态栏显示内容为 `"lyric"` 时生效；开启后歌词在副行显示，双行歌词设置不生效）。
     * @param swapMusicInfoLyricStyle 主副行文字样式互换（配合 `musicInfoTopLine=true` 生效）。
     * @param portraitMaxWidthDp 竖屏最大宽度（dp，0～200）。
     * @param landscapeMaxWidthDp 横屏最大宽度（dp，0～400）。
     * @param paddingLeftDp 【极客项】左侧内边距（dp，-32～32）。
     * @param paddingRightDp 【极客项】右侧内边距（dp，-32～32）。
     * @param adjustForIsland 是否自动避让超级岛。
     * @param hideOnLockScreen 是否锁屏隐藏。
     * @param clockHideBehavior 时钟隐藏行为：`"none"`、`"while_playing"` 或 `"when_island_present"`。
     * @param notificationIconBehavior 通知图标行为：`"none"`、`"hide_while_playing"` 或 `"move_right_while_playing"`。
     * @param islandHideBehavior 超级岛隐藏行为：`"none"`、`"while_playing"` 或 `"always"`。
     * @param iconEnabled 是否启用图标。
     * @param iconStyle 图标样式：`"music_cover"`、`"circle_cover"`、`"rotating_cover"`、`"app_icon"` 或 `"monochrome"`。
     * @param iconOrder 【极客项】图标位置：`"before_lyric"` 或 `"after_lyric"`。
     * @param iconSizeDp 图标大小（dp，10～24）。
     * @param iconSpacingDp 【极客项】图标间距（dp，0～16）。
     * @param gestureEnabled 是否启用状态栏歌词手势。
     * @param gestureHapticFeedback 是否启用手势震动反馈。
     * @param doubleTapAction 双击动作：`"none"`、`"toggle_playback"`、`"temporary_clock"`、`"open_media_app"`、`"temporary_hide_lyric"`、`"open_media_app_freeform"`、`"toggle_content_mode"` 或 `"hide_lyric"`。
     * @param longPressAction 长按动作，枚举同 `doubleTapAction`。
     * @param swipeLeftAction 左滑手势：`"none"`、`"previous"` 或 `"next"`。
     * @param swipeRightAction 右滑手势：`"none"`、`"previous"` 或 `"next"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateStatusBarLyricSettings(
        insertionOrder: String? = null,
        contentMode: String? = null,
        musicInfoTopLine: Boolean? = null,
        swapMusicInfoLyricStyle: Boolean? = null,
        portraitMaxWidthDp: Int? = null,
        landscapeMaxWidthDp: Int? = null,
        paddingLeftDp: Float? = null,
        paddingRightDp: Float? = null,
        adjustForIsland: Boolean? = null,
        hideOnLockScreen: Boolean? = null,
        clockHideBehavior: String? = null,
        notificationIconBehavior: String? = null,
        islandHideBehavior: String? = null,
        iconEnabled: Boolean? = null,
        iconStyle: String? = null,
        iconOrder: String? = null,
        iconSizeDp: Int? = null,
        iconSpacingDp: Int? = null,
        gestureEnabled: Boolean? = null,
        gestureHapticFeedback: Boolean? = null,
        doubleTapAction: String? = null,
        longPressAction: String? = null,
        swipeLeftAction: String? = null,
        swipeRightAction: String? = null,
    ): ConfigUpdateResult = advancedRepository.updateStatusBarLyricSettings(
        insertionOrder = insertionOrder,
        contentMode = contentMode,
        musicInfoTopLine = musicInfoTopLine,
        swapMusicInfoLyricStyle = swapMusicInfoLyricStyle,
        portraitMaxWidthDp = portraitMaxWidthDp,
        landscapeMaxWidthDp = landscapeMaxWidthDp,
        paddingLeftDp = paddingLeftDp,
        paddingRightDp = paddingRightDp,
        adjustForIsland = adjustForIsland,
        hideOnLockScreen = hideOnLockScreen,
        clockHideBehavior = clockHideBehavior,
        notificationIconBehavior = notificationIconBehavior,
        islandHideBehavior = islandHideBehavior,
        iconEnabled = iconEnabled,
        iconStyle = iconStyle,
        iconOrder = iconOrder,
        iconSizeDp = iconSizeDp,
        iconSpacingDp = iconSpacingDp,
        gestureEnabled = gestureEnabled,
        gestureHapticFeedback = gestureHapticFeedback,
        doubleTapAction = doubleTapAction,
        longPressAction = longPressAction,
        swipeLeftAction = swipeLeftAction,
        swipeRightAction = swipeRightAction,
    )

    /**
     * 更新超级岛歌词的进阶布局、音乐信息格式、宽度与进度条样式，仅修改非空参数。
     * 其中标注【极客项】的参数仅在 `geekSettingsActive=true` 时生效。
     *
     * @param contentLeft 左侧内容模式：`"none"`、`"lyric"` 或 `"music_info"`。
     * @param contentRight 右侧内容模式：`"none"`、`"lyric"` 或 `"music_info"`。
     * @param musicInfoFirstLine 音乐信息第一行字段（例如 `"title"`）。
     * @param musicInfoSecondLine 音乐信息第二行字段（例如 `"artist"`）。
     * @param musicInfoSeparator 【极客项】音乐信息字段连接符（例如 `"hyphen"`）。
     * @param musicInfoHideTitleAlias 【极客项】是否隐藏歌名别名。
     * @param leftPaddingLeft 【极客项】左侧槽位左边距（-32～64）。
     * @param leftPaddingRight 【极客项】左侧槽位右边距（-32～64）。
     * @param rightPaddingLeft 【极客项】右侧槽位左边距（-32～64）。
     * @param rightPaddingRight 【极客项】右侧槽位右边距（-32～64）。
     * @param rightContentMaxWidth 右侧内容最大宽度（dp，22～170）。
     * @param widthMode 宽度模式：`"fixed"` 或 `"dynamic"`。
     * @param dynamicMinWidthDp 动态最小宽度（dp，22～170）。
     * @param dynamicMaxWidthDp 动态最大宽度（dp，22～170）。
     * @param dynamicWidthBasis 【极客项】动态宽度依据：`"all"` 或 `"lyric_only"`。
     * @param disableWidthLimit 是否解除系统宽度限制。
     * @param swipeThresholdDp 滑动切歌阈值（dp，50～150）。
     * @param modificationScope 修改范围：`"all_media"` 或 `"injected_lyric"`。
     * @param progressStyle 超级岛进度条样式整数值（0～6）。
     * @param progressGlow 是否开启进度条光晕。
     * @param glowColorMode 光晕颜色模式：`"default"`、`"cover"` 或 `"cover_gradient"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateSuperIslandSettings(
        contentLeft: String? = null,
        contentRight: String? = null,
        musicInfoFirstLine: String? = null,
        musicInfoSecondLine: String? = null,
        musicInfoSeparator: String? = null,
        musicInfoHideTitleAlias: Boolean? = null,
        leftPaddingLeft: Int? = null,
        leftPaddingRight: Int? = null,
        rightPaddingLeft: Int? = null,
        rightPaddingRight: Int? = null,
        rightContentMaxWidth: Int? = null,
        widthMode: String? = null,
        dynamicMinWidthDp: Int? = null,
        dynamicMaxWidthDp: Int? = null,
        dynamicWidthBasis: String? = null,
        disableWidthLimit: Boolean? = null,
        swipeThresholdDp: Int? = null,
        modificationScope: String? = null,
        progressStyle: Int? = null,
        progressGlow: Boolean? = null,
        glowColorMode: String? = null,
    ): ConfigUpdateResult = advancedRepository.updateSuperIslandSettings(
        contentLeft = contentLeft,
        contentRight = contentRight,
        musicInfoFirstLine = musicInfoFirstLine,
        musicInfoSecondLine = musicInfoSecondLine,
        musicInfoSeparator = musicInfoSeparator,
        musicInfoHideTitleAlias = musicInfoHideTitleAlias,
        leftPaddingLeft = leftPaddingLeft,
        leftPaddingRight = leftPaddingRight,
        rightPaddingLeft = rightPaddingLeft,
        rightPaddingRight = rightPaddingRight,
        rightContentMaxWidth = rightContentMaxWidth,
        widthMode = widthMode,
        dynamicMinWidthDp = dynamicMinWidthDp,
        dynamicMaxWidthDp = dynamicMaxWidthDp,
        dynamicWidthBasis = dynamicWidthBasis,
        disableWidthLimit = disableWidthLimit,
        swipeThresholdDp = swipeThresholdDp,
        modificationScope = modificationScope,
        progressStyle = progressStyle,
        progressGlow = progressGlow,
        glowColorMode = glowColorMode,
    )

    /**
     * 更新通知栏或超级岛展开态媒体卡片的进阶元素显隐、进度条、背景与多卡片切换器设置。
     *
     * @param target 目标卡片：`"notification"` 或 `"island_expanded"`。
     * @param removeAmbientFlowOnPause 暂停时是否移除流光。
     * @param hideCoverSource 是否隐藏封面来源角标。
     * @param hideCoverShadow 是否隐藏封面阴影（仅通知栏卡片生效）。
     * @param disableCoverFlip 是否禁用封面翻转动画。
     * @param hideDeviceSwitch 是否隐藏设备切换按钮。
     * @param hideCustomActions 是否隐藏自定义操作按钮。
     * @param progressStyle 进度条样式：`"default"` 或 `"wave"`。
     * @param progressHeadGlow 是否启用进度条头部光晕。
     * @param thumbStyle 滑块样式：`"default"`、`"vertical"` 或 `"hidden"`。
     * @param actionAlignLeft 操作按钮是否左对齐。
     * @param actionOrder 操作按钮排序：`"default"`、`"custom_right"` 或 `"play_left"`。
     * @param backgroundBlur 背景模糊度（1～20）。
     * @param backgroundColorAnimation 是否启用背景色动画。
     * @param backgroundAutoInvert 是否启用背景自动反色。
     * @param softCoverTone 柔和封面色调：`"light"`、`"dark"` 或 `"follow_system"`。
     * @param switcherEnabled 是否启用多卡片切换器。
     * @param switcherMode 切换器模式：`"single"` 或 `"multi"`。
     * @param switcherMaxCount 【极客项】切换器最大卡片数（2～6）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateMediaCardDetailSettings(
        target: String,
        removeAmbientFlowOnPause: Boolean? = null,
        hideCoverSource: Boolean? = null,
        hideCoverShadow: Boolean? = null,
        disableCoverFlip: Boolean? = null,
        hideDeviceSwitch: Boolean? = null,
        hideCustomActions: Boolean? = null,
        progressStyle: String? = null,
        progressHeadGlow: Boolean? = null,
        thumbStyle: String? = null,
        actionAlignLeft: Boolean? = null,
        actionOrder: String? = null,
        backgroundBlur: Int? = null,
        backgroundColorAnimation: Boolean? = null,
        backgroundAutoInvert: Boolean? = null,
        softCoverTone: String? = null,
        switcherEnabled: Boolean? = null,
        switcherMode: String? = null,
        switcherMaxCount: Int? = null,
    ): ConfigUpdateResult = advancedRepository.updateMediaCardDetailSettings(
        target = target,
        removeAmbientFlowOnPause = removeAmbientFlowOnPause,
        hideCoverSource = hideCoverSource,
        hideCoverShadow = hideCoverShadow,
        disableCoverFlip = disableCoverFlip,
        hideDeviceSwitch = hideDeviceSwitch,
        hideCustomActions = hideCustomActions,
        progressStyle = progressStyle,
        progressHeadGlow = progressHeadGlow,
        thumbStyle = thumbStyle,
        actionAlignLeft = actionAlignLeft,
        actionOrder = actionOrder,
        backgroundBlur = backgroundBlur,
        backgroundColorAnimation = backgroundColorAnimation,
        backgroundAutoInvert = backgroundAutoInvert,
        softCoverTone = softCoverTone,
        switcherEnabled = switcherEnabled,
        switcherMode = switcherMode,
        switcherMaxCount = switcherMaxCount,
    )

    /**
     * 更新控制中心媒体卡片与熄屏显示（AOD）媒体卡片设置，仅修改非空参数。
     *
     * @param squareCover 控制中心媒体卡片是否使用方形封面。
     * @param progressHeadGlow 控制中心媒体卡片是否开启进度条头部光晕。
     * @param customActions 控制中心媒体卡片是否显示自定义操作按钮。
     * @param coverFlip 控制中心封面翻转策略：`"default"`、`"disabled"` 或 `"enabled"`。
     * @param aodDisableMediaCardCollapsing 是否禁止 AOD 媒体卡片折叠。
     * @param aodRefreshRate AOD 息屏显示媒体卡片进度刷新频率：`"default"`、`"per_minute"`、`"every_30s"`、`"every_10s"` 或 `"realtime"`。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateControlCenterAndAodSettings(
        squareCover: Boolean? = null,
        progressHeadGlow: Boolean? = null,
        customActions: Boolean? = null,
        coverFlip: String? = null,
        aodDisableMediaCardCollapsing: Boolean? = null,
        aodRefreshRate: String? = null,
    ): ConfigUpdateResult = advancedRepository.updateControlCenterAndAodSettings(
        squareCover = squareCover,
        progressHeadGlow = progressHeadGlow,
        customActions = customActions,
        coverFlip = coverFlip,
        aodDisableMediaCardCollapsing = aodDisableMediaCardCollapsing,
        aodRefreshRate = aodRefreshRate,
    )

    /**
     * 更新歌词增强（AMLL TTML 与 AI 翻译）进阶参数，仅修改非空参数。
     * 出于安全考虑，AI API Key、AI Base URL、AMLL Base URL 与系统提示词不对外暴露。
     *
     * @param amllTtmlEnabled 是否启用 AMLL TTML 歌词增强。
     * @param amllPlatformProbe 是否启用 AMLL 平台探测。
     * @param amllDuetPerformance 是否启用 AMLL 对唱表现。
     * @param amllShowAuthor 是否显示 AMLL 作者信息。
     * @param amllCacheMaxEntries 【极客项】AMLL 缓存最大条目数（1～100000）。
     * @param aiTranslationEnabled 是否启用 AI 歌词翻译。
     * @param aiProvider AI 服务商类型：`"OPENAI"` 或 `"ANTHROPIC"`。
     * @param aiModel AI 模型名称。
     * @param aiTargetLang AI 翻译目标语言（1～32 字符）。
     * @param aiSkipExisting 是否跳过已有翻译的歌曲。
     * @param aiSkipLanguagesEnabled 是否启用跳过指定语言。
     * @param aiSkipLanguagesCsv 跳过的语言代码列表，逗号分隔（例如 `"zh,en"`）。
     * @param aiForceOverride 是否强制覆盖已有翻译。
     * @param aiTemperature 【极客项】AI 温度参数（0.0～2.0）。
     * @param aiTopP 【极客项】AI Top-P 参数（0.0～1.0）。
     * @param aiMaxTokens 【极客项】AI 最大 Token 数（0～1000000，0 表示默认）。
     * @param aiCacheMaxEntries 【极客项】AI 翻译缓存最大条目数（1～100000）。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateLyricEnhancementAdvancedSettings(
        amllTtmlEnabled: Boolean? = null,
        amllPlatformProbe: Boolean? = null,
        amllDuetPerformance: Boolean? = null,
        amllShowAuthor: Boolean? = null,
        amllCacheMaxEntries: Int? = null,
        aiTranslationEnabled: Boolean? = null,
        aiProvider: String? = null,
        aiModel: String? = null,
        aiTargetLang: String? = null,
        aiSkipExisting: Boolean? = null,
        aiSkipLanguagesEnabled: Boolean? = null,
        aiSkipLanguagesCsv: String? = null,
        aiForceOverride: Boolean? = null,
        aiTemperature: Float? = null,
        aiTopP: Float? = null,
        aiMaxTokens: Long? = null,
        aiCacheMaxEntries: Int? = null,
    ): ConfigUpdateResult = advancedRepository.updateLyricEnhancementAdvancedSettings(
        amllTtmlEnabled = amllTtmlEnabled,
        amllPlatformProbe = amllPlatformProbe,
        amllDuetPerformance = amllDuetPerformance,
        amllShowAuthor = amllShowAuthor,
        amllCacheMaxEntries = amllCacheMaxEntries,
        aiTranslationEnabled = aiTranslationEnabled,
        aiProvider = aiProvider,
        aiModel = aiModel,
        aiTargetLang = aiTargetLang,
        aiSkipExisting = aiSkipExisting,
        aiSkipLanguagesEnabled = aiSkipLanguagesEnabled,
        aiSkipLanguagesCsv = aiSkipLanguagesCsv,
        aiForceOverride = aiForceOverride,
        aiTemperature = aiTemperature,
        aiTopP = aiTopP,
        aiMaxTokens = aiMaxTokens,
        aiCacheMaxEntries = aiCacheMaxEntries,
    )

    /**
     * 查询非 Root 通知型歌词（App 进程 `ServiceConstants`）的全部配置快照。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getNotificationLyricSettings(): NotificationLyricSettingsResult =
        advancedRepository.getNotificationLyricSettings()

    /**
     * 更新非 Root 通知型歌词（App 进程 `ServiceConstants`）配置，仅修改非空参数。
     *
     * @param notificationType 通知类型整数值（0～5）。
     * @param focusStyle 焦点通知样式整数值（0～10）。
     * @param focusShow 是否显示焦点通知。
     * @param leftIcon 左侧图标样式（0～3）。
     * @param leftIconNormal 普通通知左侧图标样式（0～3）。
     * @param leftIconFocus 焦点通知左侧图标样式（0～3）。
     * @param titleStyle 普通通知标题样式（0～10）。
     * @param clickAction 通知点击动作（0～5）。
     * @param showProgress 是否显示进度条。
     * @param progressColor 是否使用封面取色进度条。
     * @param showAlbum 是否显示专辑信息。
     * @param disableLyricSplit 是否禁用歌词切分。
     * @param limitWidth 是否限制通知歌词宽度。
     * @param maxWidth 通知歌词最大宽度（像素，100～2000）。
     * @param highlightColor 是否启用歌词高亮色。
     * @param songInfoHighlightColor 是否启用歌曲信息高亮色。
     * @param bypassFocusNotificationLimit 是否绕过焦点通知限制。
     * @param serviceLyricSource 通知型歌词源：`0=auto`、`1=online`、`2=lyric_info`、`3=lrc`、`4=title`。
     * @param whitelistPackagesCsv 允许监听的应用包名列表，逗号分隔。
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun updateNotificationLyricSettings(
        notificationType: Int? = null,
        focusStyle: Int? = null,
        focusShow: Boolean? = null,
        leftIcon: Int? = null,
        leftIconNormal: Int? = null,
        leftIconFocus: Int? = null,
        titleStyle: Int? = null,
        clickAction: Int? = null,
        showProgress: Boolean? = null,
        progressColor: Boolean? = null,
        showAlbum: Boolean? = null,
        disableLyricSplit: Boolean? = null,
        limitWidth: Boolean? = null,
        maxWidth: Int? = null,
        highlightColor: Boolean? = null,
        songInfoHighlightColor: Boolean? = null,
        bypassFocusNotificationLimit: Boolean? = null,
        serviceLyricSource: Int? = null,
        whitelistPackagesCsv: String? = null,
    ): ConfigUpdateResult = advancedRepository.updateNotificationLyricSettings(
        notificationType = notificationType,
        focusStyle = focusStyle,
        focusShow = focusShow,
        leftIcon = leftIcon,
        leftIconNormal = leftIconNormal,
        leftIconFocus = leftIconFocus,
        titleStyle = titleStyle,
        clickAction = clickAction,
        showProgress = showProgress,
        progressColor = progressColor,
        showAlbum = showAlbum,
        disableLyricSplit = disableLyricSplit,
        limitWidth = limitWidth,
        maxWidth = maxWidth,
        highlightColor = highlightColor,
        songInfoHighlightColor = songInfoHighlightColor,
        bypassFocusNotificationLimit = bypassFocusNotificationLimit,
        serviceLyricSource = serviceLyricSource,
        whitelistPackagesCsv = whitelistPackagesCsv,
    )
}

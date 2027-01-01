// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.appfunction

import androidx.appfunctions.AppFunctionSerializable

/**
 * HyperLyric 的整体运行状态。
 *
 * @property workMode 当前工作模式（0 = Xposed/Root 模式，其他值 = 非 Root 通知模式）。
 * @property xposedConnected 当前 LSPosed/libxposed 远程服务是否已连接。
 * @property hookLyricEnabled SystemUI Xposed 歌词总开关是否开启。
 * @property lyricType 当前激活的 Xposed 歌词显示类型：`"super_island"`（超级岛）或 `"status_bar"`（状态栏）。
 * @property hookLyricSource 当前激活的 Xposed 歌词源：`"lyricon"`、`"superlyric"` 或 `"lyricinfo"`。
 * @property notificationLyricEnabled 非 Root 通知型歌词服务是否开启。
 * @property geekModeEnabled 应用内极客模式 UI 开关是否开启（`KEY_GEEK_MODE`）。
 * @property geekSettingsActive 极客模式配置在 Hook 侧是否实际生效（`KEY_HOOK_GEEK_SETTINGS_ACTIVE`）。为 `false` 时，即使已写入极客项数值，系统界面也不会应用这些数值。
 * @property hasNonDefaultGeekSettings 当前是否存在非默认的极客模式配置。
 * @property removeFocusWhitelist 是否开启移除 HyperOS 焦点通知白名单。
 * @property removeIslandWhitelist 是否开启移除 HyperOS 超级岛白名单。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class HyperLyricStatusResult(
    val workMode: Int,
    val xposedConnected: Boolean,
    val hookLyricEnabled: Boolean,
    val lyricType: String,
    val hookLyricSource: String,
    val notificationLyricEnabled: Boolean,
    val geekModeEnabled: Boolean,
    val geekSettingsActive: Boolean,
    val hasNonDefaultGeekSettings: Boolean,
    val removeFocusWhitelist: Boolean,
    val removeIslandWhitelist: Boolean,
)

/**
 * HyperLyric 歌词内容、外观、布局、增强、白名单与媒体卡片关键配置快照。
 *
 * @property scope 字体排版字段对应的作用域：`"super_island"`（超级岛）或 `"status_bar"`（状态栏）。
 * @property hookLyricEnabled SystemUI Xposed 歌词总开关是否开启。
 * @property lyricType 当前激活的 Xposed 歌词显示类型：`"super_island"` 或 `"status_bar"`。
 * @property hookLyricSource 当前激活的 Xposed 歌词源：`"lyricon"`、`"superlyric"` 或 `"lyricinfo"`。
 * @property showTranslation 是否显示歌词翻译。
 * @property showRoma 是否显示罗马音。
 * @property showNextLine 是否在副行显示下一句歌词。
 * @property showBackgroundVocal 是否显示和声歌词。
 * @property showOverlappingLine 是否显示重叠歌词行。
 * @property showAutoWrap 是否启用长歌词自动换行到副行。
 * @property longInterludeCountdown 是否启用长间奏倒计时点。
 * @property placeholderFormat 占位符格式：`"none"`、`"title_artist"`、`"title"`、`"countdown"` 或 `"countdown_amll"`。
 * @property noLyricsBehavior 无歌词时的行为：`"keep"`、`"music_info"` 或 `"restore_default"`。
 * @property behaviorAfterPause 暂停后的行为枚举值（整数）。
 * @property textSize [scope] 对应的歌词字号（sp）。
 * @property multiLineScale [scope] 对应的副行缩放比例（0.30～1.20）。
 * @property fontWeight [scope] 对应的字重（例如 400、500、600、700）。
 * @property fontItalic [scope] 是否启用斜体。
 * @property textColorStyle 文字颜色样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"follow_status_bar"`。
 * @property gradientProgress 是否启用渐变进度。
 * @property wordEffect 逐字效果：`"highlight"`（高亮）或 `"reveal"`（浮现）。
 * @property animEnabled 是否启用歌词切换动画。
 * @property statusBarPortraitMaxWidthDp 状态栏歌词竖屏最大宽度（dp，0～200）。
 * @property statusBarLandscapeMaxWidthDp 状态栏歌词横屏最大宽度（dp，0～400）。
 * @property statusBarAdjustForIsland 状态栏歌词是否自动避让超级岛。
 * @property statusBarHideOnLockScreen 状态栏歌词是否在锁屏时隐藏。
 * @property statusBarClockHideBehavior 状态栏时钟隐藏行为：`"none"`、`"while_playing"` 或 `"when_island_present"`。
 * @property statusBarNotificationIconBehavior 状态栏通知图标行为：`"none"`、`"hide_while_playing"` 或 `"move_right_while_playing"`。
 * @property statusBarIconEnabled 状态栏歌词图标是否开启。
 * @property statusBarIconStyle 状态栏歌词图标样式：`"music_cover"`、`"circle_cover"`、`"rotating_cover"`、`"app_icon"` 或 `"monochrome"`。
 * @property statusBarMusicInfoTopLine 状态栏歌词是否在主行常驻显示音乐信息（开启后歌词在副行显示）。
 * @property statusBarSwapMusicInfoLyricStyle 状态栏主行常驻音乐信息模式下是否互换主副行文字样式。
 * @property islandWidthMode 超级岛宽度模式：`"fixed"`（固定）或 `"dynamic"`（动态）。
 * @property islandDynamicMinWidthDp 超级岛动态最小宽度（dp）。
 * @property islandDynamicMaxWidthDp 超级岛动态最大宽度（dp）。
 * @property islandAlbumCoverStyle 超级岛专辑封面样式：`"default"`、`"circle"`、`"app_icon"`、`"rotating_circle"`、`"hidden"` 或 `"monochrome"`。
 * @property islandMusicWaveStyle 超级岛音律波样式：`"default"`、`"cover_color"`、`"cover_gradient"` 或 `"hidden"`。
 * @property islandLongPressBehavior 超级岛长按行为：`"lyric_share"`、`"toggle_playback"` 或 `"default"`。
 * @property islandSwipeBehavior 超级岛滑动行为：`"default"`、`"track_switch"` 或 `"track_switch_reversed"`。
 * @property amllTtmlEnabled 是否启用 AMLL TTML 歌词增强。
 * @property aiTranslationEnabled 是否启用 AI 歌词翻译增强。
 * @property aiTranslationTargetLang AI 翻译目标语言名称。
 * @property aiTranslationSkipExisting AI 翻译是否跳过已有翻译的歌曲。
 * @property removeFocusWhitelist 是否开启移除 HyperOS 焦点通知白名单。
 * @property removeIslandWhitelist 是否开启移除 HyperOS 超级岛白名单。
 * @property notificationMediaCardLayout 通知栏媒体卡片布局风格。
 * @property islandMediaCardLayout 超级岛展开态媒体卡片布局风格。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class LyricSettingsSummaryResult(
    val scope: String,
    val hookLyricEnabled: Boolean,
    val lyricType: String,
    val hookLyricSource: String,
    val showTranslation: Boolean,
    val showRoma: Boolean,
    val showNextLine: Boolean,
    val showBackgroundVocal: Boolean,
    val showOverlappingLine: Boolean,
    val showAutoWrap: Boolean,
    val longInterludeCountdown: Boolean,
    val placeholderFormat: String,
    val noLyricsBehavior: String,
    val behaviorAfterPause: Int,
    val textSize: Int,
    val multiLineScale: Float,
    val fontWeight: Int,
    val fontItalic: Boolean,
    val textColorStyle: String,
    val gradientProgress: Boolean,
    val wordEffect: String,
    val animEnabled: Boolean,
    val statusBarPortraitMaxWidthDp: Int,
    val statusBarLandscapeMaxWidthDp: Int,
    val statusBarAdjustForIsland: Boolean,
    val statusBarHideOnLockScreen: Boolean,
    val statusBarClockHideBehavior: String,
    val statusBarNotificationIconBehavior: String,
    val statusBarIconEnabled: Boolean,
    val statusBarIconStyle: String,
    val statusBarMusicInfoTopLine: Boolean,
    val statusBarSwapMusicInfoLyricStyle: Boolean,
    val islandWidthMode: String,
    val islandDynamicMinWidthDp: Int,
    val islandDynamicMaxWidthDp: Int,
    val islandAlbumCoverStyle: String,
    val islandMusicWaveStyle: String,
    val islandLongPressBehavior: String,
    val islandSwipeBehavior: String,
    val amllTtmlEnabled: Boolean,
    val aiTranslationEnabled: Boolean,
    val aiTranslationTargetLang: String,
    val aiTranslationSkipExisting: Boolean,
    val removeFocusWhitelist: Boolean,
    val removeIslandWhitelist: Boolean,
    val notificationMediaCardLayout: String,
    val islandMediaCardLayout: String,
)

/**
 * 配置更新操作的结果。
 *
 * @property appliedFields 本次实际写入的字段名称列表。
 * @property syncedToXposed 本次修改是否已成功同步到 LSPosed/libxposed 远程偏好。
 * @property message 可读的结果说明。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ConfigUpdateResult(
    val appliedFields: List<String>,
    val syncedToXposed: Boolean,
    val message: String,
)

/**
 * 通过 libxposed API 102 请求 SystemUI 模块热重载的结果。
 *
 * @property dispatched 热重载请求是否已成功受理并调度。
 * @property xposedConnected 当前 Xposed 远程服务是否已连接。
 * @property message 可读的状态详情。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class HotReloadRequestResult(
    val dispatched: Boolean,
    val xposedConnected: Boolean,
    val message: String,
)

/**
 * 单条已保存自定义歌词动画的摘要信息。
 *
 * @property id 动画唯一标识（通常以 `"user:"` 开头）。
 * @property name 动画显示名称。
 * @property json 动画规范 JSON 字符串，可直接基于此微调后重新调用 `applyCustomLyricAnimation`。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class CustomLyricAnimationItem(
    val id: String,
    val name: String,
    val json: String,
)

/**
 * 自定义歌词动画列表与内置预设列表快照。
 *
 * @property animEnabled 歌词切换动画总开关是否开启。
 * @property activeAnimId 当前选中的动画 ID（内置预设 ID 或 `"user:xxx"`）。
 * @property customDraftEnabled 是否正在使用自定义动画草稿。
 * @property customDraftJson 当前已应用的自定义动画草稿 JSON（未设置时为 `null`）。
 * @property presetIds 全部内置动画预设 ID 列表。
 * @property savedAnimations 用户已保存的自定义动画列表（最多 10 个）。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class CustomLyricAnimationsResult(
    val animEnabled: Boolean,
    val activeAnimId: String,
    val customDraftEnabled: Boolean,
    val customDraftJson: String?,
    val presetIds: List<String>,
    val savedAnimations: List<CustomLyricAnimationItem>,
)

/**
 * 应用自定义歌词动画 JSON 的结果。
 *
 * @property animationId 解析/保存后的动画 ID。
 * @property animationName 规范化后的动画名称。
 * @property normalizedJson 经合法范围夹紧后实际写入的 JSON 字符串。
 * @property savedToList 是否已保存到用户自定义动画列表。
 * @property syncedToXposed 是否已同步到 LSPosed/libxposed 远程偏好。
 * @property message 可读的结果说明。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ApplyCustomAnimationResult(
    val animationId: String,
    val animationName: String,
    val normalizedJson: String,
    val savedToList: Boolean,
    val syncedToXposed: Boolean,
    val message: String,
)

/**
 * 非 Root 通知型歌词（App 进程 `ServiceConstants`）配置快照。
 *
 * @property enabled 通知型歌词总开关是否开启。
 * @property notificationType 通知类型（整数枚举）。
 * @property focusStyle 焦点通知样式（整数枚举）。
 * @property focusShow 是否显示焦点通知。
 * @property leftIcon 左侧图标样式（整数枚举）。
 * @property leftIconNormal 普通通知左侧图标样式。
 * @property leftIconFocus 焦点通知左侧图标样式。
 * @property titleStyle 普通通知标题样式。
 * @property clickAction 通知点击动作。
 * @property showProgress 是否显示进度条。
 * @property progressColor 是否使用封面取色进度条。
 * @property showAlbum 是否显示专辑信息。
 * @property disableLyricSplit 是否禁用歌词切分。
 * @property limitWidth 是否限制通知歌词宽度。
 * @property maxWidth 通知歌词最大宽度（像素）。
 * @property highlightColor 是否启用歌词高亮色。
 * @property songInfoHighlightColor 是否启用歌曲信息高亮色。
 * @property bypassFocusNotificationLimit 是否绕过焦点通知限制。
 * @property serviceLyricSource 通知型歌词源：`0=auto`、`1=online`、`2=lyric_info`、`3=lrc`、`4=title`。
 * @property whitelistPackages 允许监听的音乐应用包名列表。
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class NotificationLyricSettingsResult(
    val enabled: Boolean,
    val notificationType: Int,
    val focusStyle: Int,
    val focusShow: Boolean,
    val leftIcon: Int,
    val leftIconNormal: Int,
    val leftIconFocus: Int,
    val titleStyle: Int,
    val clickAction: Int,
    val showProgress: Boolean,
    val progressColor: Boolean,
    val showAlbum: Boolean,
    val disableLyricSplit: Boolean,
    val limitWidth: Boolean,
    val maxWidth: Int,
    val highlightColor: Boolean,
    val songInfoHighlightColor: Boolean,
    val bypassFocusNotificationLimit: Boolean,
    val serviceLyricSource: Int,
    val whitelistPackages: List<String>,
)

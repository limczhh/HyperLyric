package com.lidesheng.hyperlyric.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.lidesheng.hyperlyric.ui.page.ChangelogPage
import com.lidesheng.hyperlyric.ui.page.ContributorsPage
import com.lidesheng.hyperlyric.ui.page.DynamicIslandNotificationPage
import com.lidesheng.hyperlyric.ui.page.HelpPage
import com.lidesheng.hyperlyric.ui.page.HookSettingsPage
import com.lidesheng.hyperlyric.ui.page.LicensesPage
import com.lidesheng.hyperlyric.ui.page.LogPage
import com.lidesheng.hyperlyric.ui.page.MainPage
import com.lidesheng.hyperlyric.ui.page.PoetryPage
import com.lidesheng.hyperlyric.ui.page.SettingsPage
import com.lidesheng.hyperlyric.ui.page.ThemeSettingsPage
import com.lidesheng.hyperlyric.ui.page.SetupPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.LyricAnimationPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.LyricSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.LyricSourcePage
import com.lidesheng.hyperlyric.ui.page.hooksettings.SuperIslandSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.StatusBarLyricSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.contentlayout.LyricContentPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.contentlayout.MusicInfoPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.display.LyricDisplayPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.verbatim.VerbatimLyricPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.media.MediaCardSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.media.aod.AlwaysOnDisplayPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.media.controlcenter.ControlCenterMediaCardPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.media.island.IslandExpandedMediaCardPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.media.notification.NotificationCenterMediaCardPage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.LyricEnhancementPage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.LyricEnhancementSettingsPage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.AiTranslationCachePage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.AiTranslationCacheDetailPage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.AmllTtmlCachePage
import com.lidesheng.hyperlyric.ui.page.lyricenhancement.AmllTtmlCacheDetailPage
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

@Composable
fun AppNavigation(startRoute: Route) {
    val backStack = rememberNavBackStack<Route>(startRoute)
    val navigator = remember { Navigator(backStack) }
    val systemCornerRadius = rememberNavSystemCornerRadius()
    val blurEnabled = LocalBlurEnabled.current
    val backdrop = if (blurEnabled) rememberBlurBackdrop() else null
    val surfaceColor = MiuixTheme.colorScheme.surface

    CompositionLocalProvider(LocalNavigator provides navigator, LocalAppBackdrop provides backdrop) {
        Scaffold(containerColor = MiuixTheme.colorScheme.surface, contentWindowInsets = WindowInsets(0)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
            ) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { navigator.pop() },
                    effects = NavDisplayEffects(cornerClipRadius = systemCornerRadius)
                ) {
                    entry<Route.Setup> {
                        SetupPage(onNavigateToMain = {
                            navigator.popUpTo(Route.Setup, inclusive = true)
                            navigator.navigate(Route.Main)
                        })
                    }
                    entry<Route.Main> { MainPage() }

                    entry<Route.Settings> { SettingsPage() }
                    entry<Route.ThemeSettings> { ThemeSettingsPage() }
                    entry<Route.LyricEnhancement> { LyricEnhancementPage() }
                    entry<Route.LyricEnhancementSettings> {
                        LyricEnhancementSettingsPage(it.featureId)
                    }
                    entry<Route.AmllTtmlCache> { AmllTtmlCachePage() }
                    entry<Route.AmllTtmlCacheDetail> { AmllTtmlCacheDetailPage(it) }
                    entry<Route.AiTranslationCache> { AiTranslationCachePage() }
                    entry<Route.AiTranslationCacheDetail> { AiTranslationCacheDetailPage(it) }
                    entry<Route.HookSettings> { HookSettingsPage() }
                    entry<Route.LyricSource> { LyricSourcePage() }
                    entry<Route.LyricAnimation> { LyricAnimationPage() }
                    entry<Route.LyricSettings> { LyricSettingsPage() }
                    entry<Route.LyricDisplay> { LyricDisplayPage() }
                    entry<Route.MusicInfoSettings> { MusicInfoPage() }
                    entry<Route.LyricContentSettings> { LyricContentPage() }
                    entry<Route.VerbatimLyric> { VerbatimLyricPage() }
                    entry<Route.StatusBarLyricSettings> { StatusBarLyricSettingsPage() }
                    entry<Route.StatusBarLyricDisplay> { LyricDisplayPage(statusBarLyrics = true) }
                    entry<Route.SuperIslandSettings> { SuperIslandSettingsPage() }
                    entry<Route.MediaCardSettings> { MediaCardSettingsPage() }
                    entry<Route.ControlCenterMediaCardSettings> { ControlCenterMediaCardPage() }
                    entry<Route.NotificationMediaCardSettings> { NotificationCenterMediaCardPage() }
                    entry<Route.SuperIslandMediaCardSettings> { IslandExpandedMediaCardPage() }
                    entry<Route.AlwaysOnDisplaySettings> { AlwaysOnDisplayPage() }
                    entry<Route.DynamicIslandNotification> { DynamicIslandNotificationPage() }
                    entry<Route.Log> { LogPage() }
                    entry<Route.Licenses> { LicensesPage() }
                    entry<Route.Poetry>(
                        transition = NavTransitions.expansion(containerColor = surfaceColor),
                    ) { PoetryPage() }
                    entry<Route.Help> { HelpPage() }
                    entry<Route.Changelog> { ChangelogPage() }
                    entry<Route.Contributors> { ContributorsPage() }
                }
            }
        }
    }
}


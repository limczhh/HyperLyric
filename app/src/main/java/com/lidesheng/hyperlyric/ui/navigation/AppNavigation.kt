package com.lidesheng.hyperlyric.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.search.SearchHighlightState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.lidesheng.hyperlyric.ui.page.about.ChangelogPage
import com.lidesheng.hyperlyric.ui.page.about.ContributorsPage
import com.lidesheng.hyperlyric.ui.page.notification.DynamicIslandNotificationPage
import com.lidesheng.hyperlyric.ui.page.notification.DynamicIslandNotificationSettingsPage
import com.lidesheng.hyperlyric.ui.page.notification.DynamicIslandNotificationWhitelistPage
import com.lidesheng.hyperlyric.ui.page.about.HelpPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.HookSettingsPage
import com.lidesheng.hyperlyric.ui.page.about.LicensesPage
import com.lidesheng.hyperlyric.ui.page.settings.log.LogPage
import com.lidesheng.hyperlyric.ui.page.main.MainPage
import com.lidesheng.hyperlyric.ui.page.special.SpecialFeaturesPage
import com.lidesheng.hyperlyric.ui.page.main.PoetryPage
import com.lidesheng.hyperlyric.ui.page.settings.SettingsPage
import com.lidesheng.hyperlyric.ui.page.settings.ThemeSettingsPage
import com.lidesheng.hyperlyric.ui.page.setup.SetupPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.animation.LyricAnimationPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.source.LyricSourcePage
import com.lidesheng.hyperlyric.ui.page.hooksettings.SuperIslandSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.StatusBarLyricSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.LyricContentPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.MusicInfoPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.LyricDisplayPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.lyrics.VerbatimLyricPage
import com.lidesheng.hyperlyric.ui.page.mediacard.MediaCardSettingsPage
import com.lidesheng.hyperlyric.ui.page.mediacard.AlwaysOnDisplayPage
import com.lidesheng.hyperlyric.ui.page.mediacard.ControlCenterMediaCardPage
import com.lidesheng.hyperlyric.ui.page.mediacard.IslandExpandedMediaCardPage
import com.lidesheng.hyperlyric.ui.page.mediacard.NotificationCenterMediaCardPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.LyricEnhancementPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.LyricEnhancementSettingsPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.AiTranslationCachePage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.AiTranslationCacheDetailPage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.AmllTtmlCachePage
import com.lidesheng.hyperlyric.ui.page.hooksettings.enhancement.AmllTtmlCacheDetailPage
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
        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.changedToDownIgnoreConsumed() }) {
                                    SearchHighlightState.cancelActive()
                                }
                            }
                        }
                    }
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
                    entry<Route.DynamicIslandNotificationSettings> { DynamicIslandNotificationSettingsPage() }
                    entry<Route.DynamicIslandNotificationWhitelist> { DynamicIslandNotificationWhitelistPage() }
                    entry<Route.SpecialFeatures> { SpecialFeaturesPage() }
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


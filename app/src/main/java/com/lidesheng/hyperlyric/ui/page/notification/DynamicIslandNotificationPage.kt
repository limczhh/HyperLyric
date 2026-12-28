package com.lidesheng.hyperlyric.ui.page.notification

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DynamicIslandNotificationPage() {
    val navigator = LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val snackbarHostState = remember { SnackbarHostState() }
    val sheetSnackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val stateHolder = rememberNotificationLyricStateHolder(
        snackbarHostState = snackbarHostState,
        sheetSnackbarHostState = sheetSnackbarHostState
    )
    val uiState = stateHolder.uiState

    var showHelpDialog by remember { mutableStateOf(false) }

    val msgPermissionGranted = stringResource(R.string.toast_permission_granted)
    val msgPermissionDenied = stringResource(R.string.toast_permission_denied)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            coroutineScope.launch {
                sheetSnackbarHostState.showSnackbar(
                    message = if (isGranted) msgPermissionGranted else msgPermissionDenied,
                    duration = SnackbarDuration.Custom(2000L)
                )
            }
        }
    )

    val isContentScrolled by remember { derivedStateOf { lazyListState.canScrollBackward } }

    val highlight = rememberSearchHighlightController(
        route = Route.DynamicIslandNotification,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "dyn_source", "dyn_type" -> 0
                "dyn_whitelist" -> 1
                "dyn_bypass_limit" -> 3
                else -> null
            }
        },
        isSettingCollapsed = { id ->
            when (id) {
                "dyn_bypass_limit" -> uiState.notificationType != 1
                else -> false
            }
        }
    )

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_dynamic_island_lyrics),
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    actions = {
                        AdaptiveIconButton(onClick = { showHelpDialog = true }) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Help,
                                contentDescription = stringResource(R.string.title_help)
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        val contentPadding = pageContentPadding(padding, extraBottom = 16.dp)

        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            ProvideSearchHighlight(highlight) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.pageScrollModifiers(
                        enableScrollEndHaptic = true,
                        showTopAppBar = true,
                        topAppBarScrollBehavior = scrollBehavior
                    ),
                    contentPadding = contentPadding
                ) {
                    notificationOverviewSections(
                        state = uiState,
                        actions = stateHolder,
                        onNotificationSettingsClick = {
                            navigator.navigate(Route.DynamicIslandNotificationSettings)
                        },
                        onWhitelistClick = {
                            navigator.navigate(Route.DynamicIslandNotificationWhitelist)
                        }
                    )
                }
            }
        }
    }

    DynamicIslandHelpDialog(
        show = showHelpDialog,
        onDismissRequest = { showHelpDialog = false }
    )

    DynamicIslandPermissionSheet(
        show = stateHolder.showPermissionSheet,
        snackbarHostState = sheetSnackbarHostState,
        onDismissRequest = stateHolder::dismissPermissionSheet,
        onConfirm = stateHolder::confirmPermissionSheet,
        onRequestPostNotification = {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        onOpenListenerSettings = stateHolder::openNotificationListenerSettings
    )
}

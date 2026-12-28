package com.lidesheng.hyperlyric.ui.page.notification

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.feature.lyric.ConfigRepository
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DynamicIslandNotificationWhitelistPage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val msgAppExists = stringResource(R.string.toast_app_exists)
    val msgPkgEmpty = stringResource(R.string.toast_pkg_empty)

    LaunchedEffect(Unit) { ConfigRepository.initWhitelist(context) }

    val whitelistSet by ConfigRepository.whitelistState.collectAsState()
    val whitelist = remember(whitelistSet) { whitelistSet.toList() }

    var showAddWhitelistDialog by remember { mutableStateOf(false) }
    var holdAddWhitelistDialog by remember { mutableStateOf(false) }
    var showDeleteWhitelistDialog by remember { mutableStateOf(false) }
    var holdDeleteWhitelistDialog by remember { mutableStateOf(false) }
    var tempWhitelistInput by remember { mutableStateOf("") }
    var packageToDelete by remember { mutableStateOf("") }

    val isContentScrolled by remember { derivedStateOf { lazyListState.canScrollBackward } }

    Scaffold(
        snackbarHost = { SnackbarHost(state = snackbarHostState) },
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.title_lyric_whitelist),
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = isContentScrolled,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        val contentPadding = pageContentPadding(padding, extraBottom = 16.dp)

        TextInputDialog(
            show = showAddWhitelistDialog,
            title = stringResource(R.string.dialog_add_whitelist_title),
            initialValue = tempWhitelistInput,
            label = stringResource(R.string.dialog_add_whitelist_hint),
            confirmText = stringResource(R.string.save),
            onDismiss = { showAddWhitelistDialog = false },
            onDismissFinished = { if (!showAddWhitelistDialog) holdAddWhitelistDialog = false },
            onConfirm = { input ->
                if (input.isNotBlank()) {
                    val success = ConfigRepository.addPackageToWhitelist(context, input)
                    if (success) {
                        showAddWhitelistDialog = false
                    } else {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                message = msgAppExists,
                                duration = SnackbarDuration.Custom(2000L)
                            )
                        }
                    }
                } else {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            message = msgPkgEmpty,
                            duration = SnackbarDuration.Custom(2000L)
                        )
                    }
                }
            }
        )

        SimpleDialog(
            show = showDeleteWhitelistDialog,
            title = stringResource(R.string.dialog_delete_whitelist_title),
            onDismiss = { showDeleteWhitelistDialog = false },
            onDismissFinished = { if (!showDeleteWhitelistDialog) holdDeleteWhitelistDialog = false },
            onConfirm = {
                ConfigRepository.removePackageFromWhitelist(context, packageToDelete)
                showDeleteWhitelistDialog = false
            }
        )

        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LyricNotificationWhitelistTab(
                lazyListState = lazyListState,
                scrollBehavior = scrollBehavior,
                contentPadding = contentPadding,
                whitelist = whitelist,
                onAddClick = {
                    tempWhitelistInput = ""
                    holdAddWhitelistDialog = true
                    showAddWhitelistDialog = true
                },
                showAddDialog = holdAddWhitelistDialog,
                onDeleteClick = { pkg ->
                    packageToDelete = pkg
                    holdDeleteWhitelistDialog = true
                    showDeleteWhitelistDialog = true
                },
                showDeleteDialog = holdDeleteWhitelistDialog,
                packageToDelete = packageToDelete
            )
        }
    }
}

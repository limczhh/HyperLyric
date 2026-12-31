// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.notification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheetIconButton
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DynamicIslandHelpDialog(
    show: Boolean,
    onDismissRequest: () -> Unit
) {
    AdaptiveDialog(
        show = show,
        title = stringResource(R.string.title_help),
        maxWidth = 560.dp,
        onDismissRequest = onDismissRequest
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                dynamicIslandHelpSections()
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                AdaptiveDialogButton(
                    text = stringResource(R.string.close),
                    onClick = onDismissRequest,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun DynamicIslandPermissionSheet(
    show: Boolean,
    snackbarHostState: SnackbarHostState,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
    onRequestPostNotification: () -> Unit,
    onOpenListenerSettings: () -> Unit
) {
    AdaptiveBottomSheet(
        show = show,
        title = stringResource(R.string.sheet_permission_title),
        startAction = {
            AdaptiveBottomSheetIconButton(
                symbol = MiuixIcons.Symbol.Close,
                contentDescription = stringResource(R.string.close),
                onClick = onDismissRequest
            )
        },
        endAction = {
            AdaptiveBottomSheetIconButton(
                symbol = MiuixIcons.Symbol.Ok,
                contentDescription = stringResource(R.string.confirm),
                onClick = onConfirm
            )
        },
        onDismissRequest = onDismissRequest
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = adaptiveBottomSheetCardColors()
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.title_permission_post_notification),
                        onClick = onRequestPostNotification
                    )
                    ArrowPreference(
                        title = stringResource(R.string.title_permission_listener),
                        onClick = onOpenListenerSettings
                    )
                }
            }
            SnackbarHost(
                state = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    }
}

private fun LazyListScope.dynamicIslandHelpSections() {
    item(key = "dynamic_island_help_content") {
        Card(
            modifier = Modifier
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.summary_help_dynamic_island_hint),
                    style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.summary_help_focus_whitelist_hint),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = stringResource(R.string.summary_help_dynamic_island_step_metadata),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = stringResource(R.string.summary_help_dynamic_island_step_background),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

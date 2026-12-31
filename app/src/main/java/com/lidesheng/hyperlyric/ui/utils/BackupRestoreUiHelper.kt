// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.utils

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.root.RootApplication
import com.lidesheng.hyperlyric.utils.BackupRestoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class BackupRestoreHelper(
    private val backupLauncher: ActivityResultLauncher<String>,
    private val restoreLauncher: ActivityResultLauncher<Array<String>>
) {
    fun launchBackup() {
        val dateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
        backupLauncher.launch("hyperlyric_backup_$dateTime.zip")
    }

    fun launchRestore() {
        restoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
    }
}

@Composable
fun rememberBackupRestoreHelper(snackbarHostState: SnackbarHostState): BackupRestoreHelper {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val msgBackupSuccess = stringResource(R.string.toast_backup_success)
    val fmtBackupFailed = stringResource(R.string.toast_backup_failed)
    val msgRestoreEmpty = stringResource(R.string.toast_restore_empty)
    val msgRestoreSuccess = stringResource(R.string.toast_restore_success)
    val msgRestoreInvalid = stringResource(R.string.toast_restore_invalid)
    val msgRestoreFailed = stringResource(R.string.toast_restore_failed)

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: throw java.io.IOException("Unable to open output stream")
                        out.use {
                            BackupRestoreManager.writeBackupZip(context, it)
                            it.flush()
                        }
                    }
                    snackbarHostState.showSnackbar(
                        message = msgBackupSuccess,
                        duration = SnackbarDuration.Custom(2000L)
                    )
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar(
                        message = fmtBackupFailed.format(e.message),
                        duration = SnackbarDuration.Custom(2000L)
                    )
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            coroutineScope.launch {
                try {
                    val result = BackupRestoreManager.restoreFromUri(context, uri)
                    if (result.success) RootApplication.syncAllPreferences()
                    val message = if (result.empty) {
                        msgRestoreEmpty
                    } else if (!result.success) {
                        msgRestoreInvalid
                    } else {
                        msgRestoreSuccess
                    }
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Custom(2000L)
                    )
                } catch (_: Exception) {
                    snackbarHostState.showSnackbar(
                        message = msgRestoreFailed,
                        duration = SnackbarDuration.Custom(2000L)
                    )
                }
            }
        }
    )

    return remember(backupLauncher, restoreLauncher) {
        BackupRestoreHelper(backupLauncher, restoreLauncher)
    }
}

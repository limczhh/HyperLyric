package com.lidesheng.hyperlyric.ui.page.mediacard.editor

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.layout.referencedCustomAssetIds
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class MediaLayoutPreviewStyleSnapshot(
    val showShadow: Boolean,
    val coverStyle: Int,
    val hideCoverSource: Boolean,
    val disableCoverFlip: Boolean,
    val actionOrder: Int,
    val actionAlignLeft: Boolean,
    val cardTheme: Int,
    val backgroundStyle: Int,
    val backgroundBlur: Int,
    val backgroundColorAnimation: Boolean,
    val backgroundAutoInvert: Boolean,
    val softCoverTone: Int,
    val ambientFlowMode: Int,
    val removeAmbientFlowOnPause: Boolean,
    val waveProgress: Boolean,
    val progressHeadGlow: Boolean,
    val verticalProgressThumb: Boolean,
    val hideProgressThumb: Boolean,
)

@Stable
internal class MediaCardLayoutPresetController(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val presetsPrefKey: String,
    private val activePresetPrefKey: String,
    private val scope: CoroutineScope,
    val isIsland: Boolean,
    private val onApplyCustomSpec: (MediaCardLayoutSpec) -> Unit,
    private val onClearCustomSpec: () -> Unit,
    private val onOpenEditorPage: (editPresetId: String?) -> Unit,
) {
    var userPresets by mutableStateOf(
        MediaCardLayoutSpecCodec.decodeList(prefs.getString(presetsPrefKey, null))
    )
        private set

    var activePresetId by mutableStateOf(
        prefs.getString(activePresetPrefKey, null)?.takeIf { id ->
            userPresets.any { it.id == id }
        }
    )
        private set

    var editingList by mutableStateOf(false)
    var showCustomMenu by mutableStateOf(false)
    var deleteCandidate by mutableStateOf<MediaCardLayoutSpec?>(null)
    internal var importFileLauncher: (() -> Unit)? = null
    internal var exportFileLauncher: ((String) -> Unit)? = null
    private var pendingExportSpecs: List<MediaCardLayoutSpec> = emptyList()

    fun reloadFromPrefs() {
        val loaded = MediaCardLayoutSpecCodec.decodeList(prefs.getString(presetsPrefKey, null))
        userPresets = loaded
        activePresetId = prefs.getString(activePresetPrefKey, null)?.takeIf { id ->
            loaded.any { it.id == id }
        }
        if (loaded.isEmpty()) editingList = false
    }

    private fun persistPresets(list: List<MediaCardLayoutSpec>) {
        userPresets = list
        prefs.edit {
            putString(presetsPrefKey, MediaCardLayoutSpecCodec.encodeList(list))
        }
    }

    fun setActivePreset(id: String?) {
        activePresetId = id
        prefs.edit {
            if (id == null) remove(activePresetPrefKey) else putString(activePresetPrefKey, id)
        }
    }

    fun clearActivePreset() {
        if (activePresetId != null) setActivePreset(null)
    }

    fun selectPreset(preset: MediaCardLayoutSpec) {
        setActivePreset(preset.id)
        onApplyCustomSpec(preset.clamped())
    }

    fun selectCustomStyle() {
        val target = userPresets.firstOrNull { it.id == activePresetId } ?: userPresets.firstOrNull()
        if (target != null) {
            selectPreset(target)
        } else {
            openNewEditor()
        }
    }

    fun openNewEditor() {
        onOpenEditorPage(null)
    }

    fun openEditPreset(entry: MediaCardLayoutSpec) {
        onOpenEditorPage(entry.id)
    }

    fun deletePreset(entry: MediaCardLayoutSpec) {
        val nextList = userPresets.filter { it.id != entry.id }
        persistPresets(nextList)
        if (nextList.isEmpty()) editingList = false
        if (activePresetId == entry.id) {
            setActivePreset(null)
            onClearCustomSpec()
        }
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            MediaCustomAssetStore.cleanupUnreferencedAssets(appCtx)
            com.lidesheng.hyperlyric.common.CustomFontStore.cleanupUnreferencedFonts(appCtx)
        }
    }

    fun sharePreset(entry: MediaCardLayoutSpec) {
        pendingExportSpecs = listOf(entry)
        val safeName = entry.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "media_layout" }
        exportFileLauncher?.invoke("$safeName.json")
    }

    private fun mergeImportedPresets(imported: List<MediaCardLayoutSpec>) {
        if (imported.isEmpty()) return
        val room = (MediaCardLayoutSpecCodec.MAX_USER_PRESETS - userPresets.size).coerceAtLeast(0)
        if (room <= 0) return
        val takenNames = userPresets.mapTo(mutableSetOf()) { it.name }
        val accepted = imported.take(room).map { preset ->
            val uniqueName = MediaCardLayoutSpecCodec.generateUniqueName(preset.name, takenNames)
            takenNames += uniqueName
            preset.copy(name = uniqueName)
        }
        if (accepted.isNotEmpty()) {
            persistPresets(userPresets + accepted)
        }
    }

    fun importPresets() {
        importFileLauncher?.invoke()
    }

    fun importFromFileUri(uri: Uri) {
        val host = if (isIsland) MediaCardHost.ISLAND_EXPANDED else MediaCardHost.NOTIFICATION
        val room = (MediaCardLayoutSpecCodec.MAX_USER_PRESETS - userPresets.size).coerceAtLeast(0)
        if (room <= 0) return
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val maxBytes = 4 * 1024 * 1024
                        val buf = ByteArray(16 * 1024)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > maxBytes) return@use null
                            out.write(buf, 0, n)
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                }.getOrNull()
                MediaCardLayoutSpecCodec.decodeImport(
                    raw = content,
                    host = host,
                    maxCount = room,
                    importAssetPayload = { payload ->
                        MediaCustomAssetStore.importEncodedPayload(context, payload)
                    },
                )
            }
            mergeImportedPresets(imported)
        }
    }

    fun exportPresets() {
        if (userPresets.isEmpty()) return
        pendingExportSpecs = userPresets
        val fileName = when {
            isIsland -> "hyperlyric_island_media_layouts.json"
            presetsPrefKey == UIConstants.KEY_AOD_MEDIA_LAYOUT_PRESETS -> "hyperlyric_aod_media_layouts.json"
            else -> "hyperlyric_notification_media_layouts.json"
        }
        exportFileLauncher?.invoke(fileName)
    }

    fun exportToFileUri(uri: Uri) {
        val snapshot = pendingExportSpecs.ifEmpty { userPresets }
        pendingExportSpecs = emptyList()
        if (snapshot.isEmpty()) return
        scope.launch {
            val json = withContext(Dispatchers.IO) {
                val assetIds = snapshot.flatMapTo(HashSet()) { it.referencedCustomAssetIds() }
                val assets = MediaCustomAssetStore.exportPayloads(context, assetIds)
                MediaCardLayoutSpecCodec.encodeExport(snapshot, assets)
            }
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                }
            }
        }
    }
}

@Composable
internal fun rememberMediaCardLayoutPresetController(
    prefs: SharedPreferences,
    presetsPrefKey: String,
    activePresetPrefKey: String,
    isIsland: Boolean,
    onApplyCustomSpec: (MediaCardLayoutSpec) -> Unit,
    onClearCustomSpec: () -> Unit,
    onOpenEditorPage: (editPresetId: String?) -> Unit,
): MediaCardLayoutPresetController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(prefs, presetsPrefKey, activePresetPrefKey, isIsland) {
        MediaCardLayoutPresetController(
            context = context,
            prefs = prefs,
            presetsPrefKey = presetsPrefKey,
            activePresetPrefKey = activePresetPrefKey,
            scope = scope,
            isIsland = isIsland,
            onApplyCustomSpec = onApplyCustomSpec,
            onClearCustomSpec = onClearCustomSpec,
            onOpenEditorPage = onOpenEditorPage,
        )
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) controller.importFromFileUri(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) controller.exportToFileUri(uri)
    }
    DisposableEffect(controller, importLauncher, exportLauncher) {
        controller.importFileLauncher = {
            importLauncher.launch(
                arrayOf("application/json", "text/plain", "*/*")
            )
        }
        controller.exportFileLauncher = { suggestedName ->
            exportLauncher.launch(suggestedName)
        }
        onDispose {
            controller.importFileLauncher = null
            controller.exportFileLauncher = null
        }
    }
    DisposableEffect(prefs, presetsPrefKey, activePresetPrefKey) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == presetsPrefKey || key == activePresetPrefKey) {
                controller.reloadFromPrefs()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return controller
}

@Composable
internal fun mediaLayoutStyleLabel(style: Int): String = stringResource(
    when (style) {
        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS ->
            R.string.option_notification_media_layout_ios
        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS ->
            R.string.option_notification_media_layout_coloros
        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI ->
            R.string.option_notification_media_layout_oneui
        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI ->
            R.string.option_notification_media_layout_miui
        RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL ->
            R.string.option_notification_media_layout_pixelos
        else ->
            R.string.option_notification_media_layout_system
    }
)

/**
 * 布局 Tab 下的自定义预设区块（点击新建/编辑进入独立全屏编辑器页面）。
 */
internal fun LazyListScope.mediaCardCustomLayoutPresetItems(
    keyPrefix: String,
    controller: MediaCardLayoutPresetController,
    hasCustomSpec: Boolean,
    highlightId: String? = null,
) {
    item(key = "${keyPrefix}_custom_presets_title") {
        Box(modifier = Modifier.fillMaxWidth()) {
            SmallTitle(
                text = stringResource(R.string.title_media_layout_custom),
                modifier = if (highlightId != null) Modifier.searchHighlightTarget(highlightId) else Modifier,
            )
            if (controller.userPresets.isNotEmpty()) {
                Text(
                    text = stringResource(
                        id = if (controller.editingList) R.string.cancel else R.string.action_edit
                    ),
                    color = MiuixTheme.colorScheme.primary,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            controller.editingList = !controller.editingList
                        }
                )
            }
        }
    }

    if (controller.userPresets.isNotEmpty()) {
        item(key = "${keyPrefix}_custom_presets_list") {
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 10.dp)
                    .fillMaxWidth()
            ) {
                Column {
                    controller.userPresets.forEach { entry ->
                        BasicComponent(
                            title = entry.name,
                            onClick = {
                                if (!controller.editingList) controller.selectPreset(entry)
                            },
                            endActions = {
                                Box(
                                    modifier = Modifier
                                        .width(82.dp)
                                        .height(22.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    if (controller.editingList) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .background(Color(0xFFFFC107), CircleShape)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        controller.openEditPreset(entry)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                                                    contentDescription = stringResource(R.string.action_edit),
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .background(Color(0xFFF44336), CircleShape)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        controller.deleteCandidate = entry
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                                    contentDescription = stringResource(R.string.action_delete),
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .background(Color(0xFF2196F3), CircleShape)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        controller.sharePreset(entry)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = MiuixIcons.Symbol.Share.toImageVector(),
                                                    contentDescription = stringResource(R.string.action_share),
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        RadioButton(
                                            selected = hasCustomSpec && controller.activePresetId == entry.id,
                                            onClick = null
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    item(key = "${keyPrefix}_custom_presets_add") {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
        ) {
            BasicComponent(
                title = stringResource(R.string.action_add_custom_media_layout),
                titleColor = BasicComponentDefaults.titleColor(
                    color = MiuixTheme.colorScheme.primary
                ),
                onClick = { controller.showCustomMenu = true }
            )
        }
    }
}

/**
 * 布局 Tab 下的预设管理弹窗（删除确认 + 新建/导入/导出菜单）。
 */
@Composable
internal fun MediaCardLayoutPresetDialogs(
    controller: MediaCardLayoutPresetController,
) {
    AdaptiveDialog(
        show = controller.deleteCandidate != null,
        title = stringResource(R.string.dialog_media_layout_delete_title),
        summary = stringResource(
            R.string.dialog_media_layout_delete_summary,
            controller.deleteCandidate?.name.orEmpty()
        ),
        onDismissRequest = { controller.deleteCandidate = null }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                text = stringResource(R.string.cancel),
                onClick = { controller.deleteCandidate = null },
                modifier = Modifier.weight(1f)
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_delete),
                contentColor = MiuixTheme.colorScheme.error,
                onClick = {
                    controller.deleteCandidate?.let(controller::deletePreset)
                    controller.deleteCandidate = null
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    AdaptiveDialog(
        show = controller.showCustomMenu,
        title = stringResource(R.string.title_media_layout_custom),
        onDismissRequest = { controller.showCustomMenu = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                text = stringResource(R.string.action_import_media_layout_clipboard),
                onClick = {
                    controller.showCustomMenu = false
                    controller.importPresets()
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_export_media_layout_clipboard),
                onClick = {
                    controller.showCustomMenu = false
                    controller.exportPresets()
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(R.string.action_new_custom_media_layout),
                onClick = {
                    controller.showCustomMenu = false
                    controller.openNewEditor()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

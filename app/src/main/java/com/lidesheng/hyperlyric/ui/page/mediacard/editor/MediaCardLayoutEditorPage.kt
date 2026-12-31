// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.editor

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.common.media.layout.isElementVisible
import com.lidesheng.hyperlyric.common.media.layout.elementPosition
import com.lidesheng.hyperlyric.common.media.layout.toggleElementVisible
import com.lidesheng.hyperlyric.common.media.layout.elementSize
import com.lidesheng.hyperlyric.common.media.layout.isTextElement
import com.lidesheng.hyperlyric.common.media.layout.supportsCustomAsset
import com.lidesheng.hyperlyric.common.media.layout.supportsCustomize
import com.lidesheng.hyperlyric.common.media.layout.referencedCustomFontTokens
import com.lidesheng.hyperlyric.common.media.layout.textSpecOf
import com.lidesheng.hyperlyric.common.media.layout.withTextSpec
import com.lidesheng.hyperlyric.common.media.layout.elementCustomAssetId
import com.lidesheng.hyperlyric.common.media.layout.setElementCustomAssetId
import com.lidesheng.hyperlyric.common.media.layout.elementSecondaryAssetId
import com.lidesheng.hyperlyric.common.media.layout.setElementSecondaryAssetId
import com.lidesheng.hyperlyric.common.media.layout.resizeElement
import com.lidesheng.hyperlyric.common.media.layout.setElementSize
import com.lidesheng.hyperlyric.common.media.layout.snapElementSize
import com.lidesheng.hyperlyric.common.media.layout.setElementPosition
import com.lidesheng.hyperlyric.common.media.layout.normalizedForEditor
import com.lidesheng.hyperlyric.common.media.layout.translateElement
import com.lidesheng.hyperlyric.common.media.layout.snapElementPosition
import com.lidesheng.hyperlyric.common.media.layout.centerElementsHorizontally
import com.lidesheng.hyperlyric.common.media.layout.centerElementsVertically
import com.lidesheng.hyperlyric.common.media.layout.MediaBoxSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPresets
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpecCodec
import com.lidesheng.hyperlyric.common.media.layout.MediaConstraintSetXmlParser
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.common.media.layout.MediaLayoutElement
import com.lidesheng.hyperlyric.common.media.layout.MediaTextSpec
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.component.adaptiveFloatingSurface
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.page.mediacard.preview.MediaPreviewCard
import com.lidesheng.hyperlyric.ui.page.mediacard.preview.previewMediaTracks
import com.lidesheng.hyperlyric.ui.page.mediacard.preview.resolveMediaPreviewCardWidth
import com.lidesheng.hyperlyric.ui.utils.LocalAppBackdrop
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.ControlCenter
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.MultiSelect
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.ScreenSize
import top.yukonga.miuix.kmp.icon.symbol.MultipleFiles
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.Viewfinder
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.roundToInt

private const val MAX_UNDO_HISTORY = 40
private const val CANVAS_MIN_SCALE = 0.65f
private const val CANVAS_MAX_SCALE = 2.80f

private fun allLayerElements(isIsland: Boolean): List<MediaLayoutElement> = buildList {
    add(MediaLayoutElement.ALBUM_ART)
    add(MediaLayoutElement.TITLE)
    add(MediaLayoutElement.ARTIST)
    add(MediaLayoutElement.PROGRESS_BAR)
    add(MediaLayoutElement.ELAPSED_TIME)
    add(MediaLayoutElement.TOTAL_TIME)
    add(MediaLayoutElement.ACTION_0)
    add(MediaLayoutElement.ACTION_1)
    add(MediaLayoutElement.ACTION_2)
    add(MediaLayoutElement.ACTION_3)
    add(MediaLayoutElement.ACTION_4)
    add(MediaLayoutElement.SEAMLESS)
    add(MediaLayoutElement.APP_ICON)
    add(MediaLayoutElement.APP_NAME)
    if (isIsland) add(MediaLayoutElement.MUSIC_WAVE)
}

/**
 * Procreate 风格全屏媒体卡片画布编辑器：
 * - 全屏可双指缩放、双指平移的沉浸式点阵工作台（不压暗、无顶部压迫感）；
 * - 顶部单行极简工具栏：返回、可点击改名预设标题、撤销/重做历史栈、边界参考线开关、图层与画布浮窗、保存；
 * - 中央真实比例画布：编辑模式下点选即选中、单指直拖定位、拖右下角句柄缩放、长按多选、底边抓手直拉卡片高度；
 * - 左下悬浮视图控制：缩放比例一键 100% 归位 + 编辑/试玩切换（试玩模式可正常播放/切歌/拖进度条）；
 * - 右上悬浮图层与画布面板（平时收起不占空间）+ 底部非模态九宫格微调与样式面板（选中组件按需呼出）。
 */
@Composable
fun MediaCardLayoutEditorPage(route: Route.MediaCardLayoutEditor) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }

    val isIsland = route.isIsland
    val isAod = route.isAod
    val host = if (isIsland) MediaCardHost.ISLAND_EXPANDED else MediaCardHost.NOTIFICATION
    val presetsPrefKey = when {
        isAod -> UIConstants.KEY_AOD_MEDIA_LAYOUT_PRESETS
        isIsland -> UIConstants.KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_PRESETS
        else -> UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_PRESETS
    }
    val activePresetPrefKey = when {
        isAod -> UIConstants.KEY_AOD_MEDIA_LAYOUT_ACTIVE_PRESET_ID
        isIsland -> UIConstants.KEY_ISLAND_EXPANDED_MEDIA_LAYOUT_ACTIVE_PRESET_ID
        else -> UIConstants.KEY_NOTIFICATION_MEDIA_LAYOUT_ACTIVE_PRESET_ID
    }
    val specPrefKey = when {
        isAod -> RootConstants.KEY_HOOK_AOD_MEDIA_LAYOUT_SPEC
        isIsland -> RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_SPEC
        else -> RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC
    }
    val stylePrefKey = if (isIsland) {
        RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE
    } else {
        RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
    }
    val defaultStyle = if (isIsland) {
        RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_LAYOUT_STYLE
    } else {
        RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_LAYOUT_STYLE
    }

    val previewSnapshot = remember(prefs, isIsland) {
        loadMediaPreviewStyleSnapshot(prefs, isIsland)
    }
    val currentBuiltInStyle = remember(prefs, stylePrefKey, defaultStyle) {
        prefs.getInt(stylePrefKey, defaultStyle)
    }

    val initialLoad = remember(route) {
        val existingPresets = MediaCardLayoutSpecCodec.decodeList(prefs.getString(presetsPrefKey, null))
        val editingEntry = route.editPresetId?.let { id -> existingPresets.firstOrNull { it.id == id } }
        if (editingEntry != null) {
            Triple(editingEntry.id, editingEntry.name, editingEntry.normalizedForEditor())
        } else {
            val defaultName = context.getString(
                R.string.format_media_layout_default_name,
                existingPresets.size + 1
            )
            // 息屏显示新建预设时，直接继承当前通知中心正在生效的布局作为初始起点
            val defaultSpec = if (isAod) {
                MediaCardLayoutSpecCodec.decode(
                    prefs.getString(RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_LAYOUT_SPEC, null)
                ) ?: MediaCardLayoutPresets.forStyle(currentBuiltInStyle, host)
            } else {
                MediaCardLayoutPresets.forStyle(
                    RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM,
                    host
                )
            }
            Triple(
                null,
                defaultName,
                defaultSpec.normalizedForEditor()
                    .copy(id = MediaCardLayoutSpecCodec.newUserId(), name = defaultName)
            )
        }
    }

    val specSaver = remember(initialLoad.third) {
        Saver<MediaCardLayoutSpec, String>(
            save = { MediaCardLayoutSpecCodec.encode(it) },
            restore = { MediaCardLayoutSpecCodec.decode(it) ?: initialLoad.third },
        )
    }
    val offsetSaver = remember {
        Saver<Offset, FloatArray>(
            save = { floatArrayOf(it.x, it.y) },
            restore = { if (it.size == 2) Offset(it[0], it[1]) else Offset.Zero },
        )
    }
    val elementSetSaver = remember {
        Saver<Set<MediaLayoutElement>, ArrayList<String>>(
            save = { set -> ArrayList(set.map { it.name }) },
            restore = { list ->
                list.mapNotNull { name -> MediaLayoutElement.entries.find { it.name == name } }.toSet()
            },
        )
    }
    val nullableElementSaver = remember {
        Saver<MediaLayoutElement?, String>(
            save = { it?.name.orEmpty() },
            restore = { name -> MediaLayoutElement.entries.find { it.name == name } },
        )
    }
    val padTargetSaver = remember {
        Saver<TactilePadTarget, String>(
            save = { it.name },
            restore = { name ->
                TactilePadTarget.entries.find { it.name == name } ?: TactilePadTarget.POSITION
            },
        )
    }

    var editId by rememberSaveable(route.isIsland, route.isAod, route.editPresetId) {
        mutableStateOf(initialLoad.first)
    }
    var presetName by rememberSaveable(route.isIsland, route.isAod, route.editPresetId) {
        mutableStateOf(initialLoad.second)
    }
    var spec by rememberSaveable(route.isIsland, route.isAod, route.editPresetId, stateSaver = specSaver) {
        mutableStateOf(initialLoad.third)
    }
    var initialName by rememberSaveable(route.isIsland, route.isAod, route.editPresetId) {
        mutableStateOf(initialLoad.second)
    }
    var initialSpec by rememberSaveable(route.isIsland, route.isAod, route.editPresetId, stateSaver = specSaver) {
        mutableStateOf(initialLoad.third)
    }
    val isDirty by remember(route.isIsland, route.isAod, route.editPresetId) {
        derivedStateOf { spec != initialSpec || presetName != initialName }
    }

    // 撤销 / 重做历史栈（会话内临时状态，避免塞入 SavedState Bundle 触发 TransactionTooLargeException）
    val undoStack = remember(route.isIsland, route.editPresetId) {
        mutableStateListOf<MediaCardLayoutSpec>()
    }
    val redoStack = remember(route.isIsland, route.editPresetId) {
        mutableStateListOf<MediaCardLayoutSpec>()
    }

    var pendingUndoStart by remember { mutableStateOf<MediaCardLayoutSpec?>(null) }

    fun pushUndoSnapshot(snapshot: MediaCardLayoutSpec = spec) {
        if (undoStack.lastOrNull() == snapshot) return
        undoStack.add(snapshot)
        if (undoStack.size > MAX_UNDO_HISTORY) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    fun beginSpecChange() {
        if (pendingUndoStart == null) {
            pendingUndoStart = spec
        }
    }

    fun updateSpecPreview(next: MediaCardLayoutSpec) {
        if (next == spec) return
        if (pendingUndoStart == null) {
            pendingUndoStart = spec
        }
        spec = next
    }

    fun commitSpecPreview() {
        val start = pendingUndoStart ?: return
        pendingUndoStart = null
        if (start != spec) {
            pushUndoSnapshot(start)
        }
    }

    fun updateSpecWithUndo(next: MediaCardLayoutSpec) {
        commitSpecPreview()
        if (next == spec) return
        pushUndoSnapshot(spec)
        spec = next
    }

    fun performUndo() {
        commitSpecPreview()
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(spec)
        spec = prev
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun performRedo() {
        commitSpecPreview()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(spec)
        spec = next
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // 画布视口变换状态（双指缩放 + 平移）
    var canvasScale by rememberSaveable { mutableFloatStateOf(1f) }
    var canvasOffset by rememberSaveable(stateSaver = offsetSaver) { mutableStateOf(Offset.Zero) }

    var showLayoutBounds by rememberSaveable { mutableStateOf(false) }
    var showGrid by rememberSaveable { mutableStateOf(false) }
    var multiSelectMode by rememberSaveable { mutableStateOf(false) }
    var showControlCenterPopover by remember { mutableStateOf(false) }
    var showLayersPopover by remember { mutableStateOf(false) }
    var showFloatingPad by rememberSaveable { mutableStateOf(false) }
    var padTarget by rememberSaveable(stateSaver = padTargetSaver) {
        mutableStateOf(TactilePadTarget.POSITION)
    }

    var selectedElements by rememberSaveable(stateSaver = elementSetSaver) {
        mutableStateOf<Set<MediaLayoutElement>>(emptySet())
    }
    val selectedElement: MediaLayoutElement? = selectedElements.firstOrNull()
    val activeElements = remember(selectedElements) {
        selectedElements.filter { it != MediaLayoutElement.CANVAS }
    }
    val isMultiSelectActive = multiSelectMode || activeElements.size > 1
    val canShowPadAction = activeElements.isNotEmpty()
    val canShowSizeAction = canShowPadAction
    val canShowCustomizeAction = activeElements.size == 1 && spec.supportsCustomize(activeElements.first())
    val isSingleCoverSelected = activeElements.size == 1 && activeElements.first() == MediaLayoutElement.ALBUM_ART
    val isCircleCover = previewSnapshot.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE ||
        previewSnapshot.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE
    val layerElements = remember(isIsland) { allLayerElements(isIsland) }

    LaunchedEffect(activeElements, padTarget, canShowCustomizeAction) {
        if (!showFloatingPad) return@LaunchedEffect
        if (activeElements.isEmpty()) {
            commitSpecPreview()
            showFloatingPad = false
            return@LaunchedEffect
        }
        if (padTarget == TactilePadTarget.CUSTOMIZE && !canShowCustomizeAction) {
            commitSpecPreview()
            padTarget = TactilePadTarget.POSITION
        }
    }

    fun handleCanvasElementClick(element: MediaLayoutElement) {
        // 单选和多选均不因点击画布空白区域而退出选择
        if (element == MediaLayoutElement.CANVAS) return
        if (multiSelectMode) {
            val next = if (element in selectedElements) {
                selectedElements - element
            } else {
                selectedElements + element
            }
            selectedElements = next
            if (next.isEmpty()) showFloatingPad = false
        } else {
            selectedElements = setOf(element)
        }
    }

    fun handleLayerRowClick(element: MediaLayoutElement) {
        if (element == MediaLayoutElement.CANVAS) return
        if (multiSelectMode) {
            val next = if (element in selectedElements) {
                selectedElements - element
            } else {
                selectedElements + element
            }
            selectedElements = next
            if (next.isEmpty()) showFloatingPad = false
        } else {
            selectedElements = setOf(element)
        }
    }

    fun handleCanvasLongSelect(element: MediaLayoutElement) {
        if (element == MediaLayoutElement.CANVAS) return
        if (selectedElements.isEmpty()) {
            selectedElements = setOf(element)
            return
        }
        if (element !in selectedElements) {
            selectedElements = selectedElements + element
            multiSelectMode = true
        }
    }

    fun toggleMultiSelectMode(enabled: Boolean) {
        multiSelectMode = enabled
        if (!enabled && selectedElements.size > 1) {
            selectedElements = setOf(selectedElements.first())
        }
    }

    var selectedTemplateIndex by rememberSaveable(route.isIsland, route.editPresetId) {
        mutableIntStateOf(0)
    }
    var showNameDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var floatInputRequest by remember { mutableStateOf<SpecFloatInputRequest?>(null) }
    var pairInputRequest by remember { mutableStateOf<SpecPairInputRequest?>(null) }
    var hexColorInputRequest by remember { mutableStateOf<SpecHexColorInputRequest?>(null) }
    var pendingAssetElement by rememberSaveable(stateSaver = nullableElementSaver) {
        mutableStateOf<MediaLayoutElement?>(null)
    }
    var pendingAssetSecondary by rememberSaveable { mutableStateOf(false) }
    var assetActionElement by remember { mutableStateOf<MediaLayoutElement?>(null) }
    var pendingFontElement by rememberSaveable(stateSaver = nullableElementSaver) {
        mutableStateOf<MediaLayoutElement?>(null)
    }
    var fontActionElement by remember { mutableStateOf<MediaLayoutElement?>(null) }
    var previewBgIsDarkOverride by remember { mutableStateOf<Boolean?>(null) }

    fun toast(message: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Custom(2000L)
            )
        }
    }

    val assetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetEl = pendingAssetElement
        val isSecondary = pendingAssetSecondary
        pendingAssetElement = null
        pendingAssetSecondary = false
        if (uri == null || targetEl == null) return@rememberLauncherForActivityResult
        scope.launch {
            val importedId = withContext(Dispatchers.IO) {
                MediaCustomAssetStore.importFromUri(
                    context = context,
                    uri = uri,
                    isLargeSurface = false,
                    allowLottie = targetEl == MediaLayoutElement.MUSIC_WAVE,
                )
            }
            if (importedId != null) {
                val updated = if (isSecondary) {
                    spec.setElementSecondaryAssetId(targetEl, importedId)
                } else {
                    spec.setElementCustomAssetId(targetEl, importedId)
                }
                updateSpecWithUndo(updated)
                toast(context.getString(R.string.toast_media_asset_imported))
            } else {
                toast(context.getString(R.string.toast_media_asset_import_failed))
            }
        }
    }

    val xmlPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val maxBytes = 1024 * 1024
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
                MediaConstraintSetXmlParser.parse(content, host = host, name = presetName)
            }
            if (parsed != null) {
                updateSpecWithUndo(parsed.normalizedForEditor().copy(id = spec.id, name = presetName))
                toast(context.getString(R.string.toast_media_xml_imported))
            } else {
                toast(context.getString(R.string.toast_media_xml_import_failed))
            }
        }
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetEl = pendingFontElement
        pendingFontElement = null
        if (uri == null || targetEl == null) return@rememberLauncherForActivityResult
        scope.launch {
            val token = withContext(Dispatchers.IO) {
                CustomFontStore.importFontFromUri(context, uri)
            }
            if (token != null) {
                val cur = spec.textSpecOf(targetEl)
                if (cur != null) {
                    updateSpecWithUndo(spec.withTextSpec(targetEl, cur.copy(fontFamily = token)))
                }
                toast(context.getString(R.string.toast_custom_font_imported, CustomFontStore.displayNameOf(token)))
            } else {
                toast(context.getString(R.string.toast_custom_font_import_failed))
            }
        }
    }

    fun cleanupOrphanResourcesAsync() {
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            MediaCustomAssetStore.cleanupUnreferencedAssets(appCtx)
            CustomFontStore.cleanupUnreferencedFonts(appCtx)
        }
    }

    fun applyCustomSpecToPrefs(target: MediaCardLayoutSpec, activeId: String?) {
        val clamped = target.clamped()
        val encoded = MediaCardLayoutSpecCodec.encode(clamped)
        prefs.edit {
            if (activeId == null) remove(activePresetPrefKey) else putString(activePresetPrefKey, activeId)
        }
        PrefsBridge.putString(specPrefKey, encoded)
    }

    fun savePreset(): Boolean {
        commitSpecPreview()
        val currentList = MediaCardLayoutSpecCodec.decodeList(prefs.getString(presetsPrefKey, null))
        val cleanName = MediaCardLayoutSpecCodec.sanitizeName(presetName, initialName)
        if (currentList.any { it.name == cleanName && it.id != editId }) {
            toast(context.getString(R.string.toast_media_layout_name_taken))
            return false
        }
        val currentEditId = editId
        val saved: MediaCardLayoutSpec
        val nextList: List<MediaCardLayoutSpec>
        if (currentEditId != null && currentList.any { it.id == currentEditId }) {
            saved = spec.clamped().copy(id = currentEditId, name = cleanName)
            nextList = currentList.map { if (it.id == currentEditId) saved else it }
        } else {
            if (currentList.size >= MediaCardLayoutSpecCodec.MAX_USER_PRESETS) {
                toast(
                    context.getString(
                        R.string.toast_media_layout_limit,
                        MediaCardLayoutSpecCodec.MAX_USER_PRESETS
                    )
                )
                return false
            }
            saved = spec.clamped().copy(id = MediaCardLayoutSpecCodec.newUserId(), name = cleanName)
            nextList = currentList + saved
        }
        prefs.edit {
            putString(presetsPrefKey, MediaCardLayoutSpecCodec.encodeList(nextList))
        }
        applyCustomSpecToPrefs(saved, saved.id)
        cleanupOrphanResourcesAsync()
        editId = saved.id
        presetName = saved.name
        spec = saved
        initialName = saved.name
        initialSpec = saved
        return true
    }

    fun handleBack() {
        when {
            showControlCenterPopover -> showControlCenterPopover = false
            showLayersPopover -> showLayersPopover = false
            showFloatingPad -> showFloatingPad = false
            isDirty -> showUnsavedDialog = true
            else -> {
                cleanupOrphanResourcesAsync()
                navigator.pop()
            }
        }
    }

    BackHandler(enabled = showControlCenterPopover || showLayersPopover || showFloatingPad || isDirty) {
        handleBack()
    }

    val backdrop = rememberBlurBackdrop()

    val labelX = stringResource(R.string.label_media_spec_coord_x)
    val labelY = stringResource(R.string.label_media_spec_coord_y)
    val labelW = stringResource(R.string.label_media_spec_dim_w)
    val labelH = stringResource(R.string.label_media_spec_dim_h)
    val labelFont = stringResource(R.string.label_media_spec_font_size)

    fun openStatusPairInput(targetElement: MediaLayoutElement, title: String) {
        val isText = spec.isTextElement(targetElement)
        if (padTarget == TactilePadTarget.POSITION) {
            val p = spec.elementPosition(targetElement) ?: return
            pairInputRequest = SpecPairInputRequest(
                title = title,
                labelFirst = labelX,
                labelSecond = labelY,
                first = p.first,
                second = p.second,
                minFirst = MediaBoxSpec.Limits.COORD_X_MIN,
                maxFirst = MediaBoxSpec.Limits.COORD_X_MAX,
                minSecond = MediaBoxSpec.Limits.COORD_Y_MIN,
                maxSecond = MediaBoxSpec.Limits.COORD_Y_MAX,
                apply = { nx, ny -> updateSpecWithUndo(spec.setElementPosition(targetElement, nx, ny)) }
            )
        } else {
            val s = spec.elementSize(targetElement) ?: return
            pairInputRequest = SpecPairInputRequest(
                title = title,
                labelFirst = labelW,
                labelSecond = labelH,
                first = s.first,
                second = s.second,
                minFirst = if (isText) MediaTextSpec.Limits.WIDTH_MIN else MediaBoxSpec.Limits.SIZE_MIN,
                maxFirst = if (isText) MediaTextSpec.Limits.WIDTH_MAX else MediaBoxSpec.Limits.WIDTH_MAX,
                minSecond = if (isText) 0f else MediaBoxSpec.Limits.SIZE_MIN,
                maxSecond = if (isText) MediaTextSpec.Limits.HEIGHT_MAX else MediaBoxSpec.Limits.HEIGHT_MAX,
                apply = { nw, nh -> updateSpecWithUndo(spec.setElementSize(targetElement, nw, nh)) }
            )
        }
    }

    // 沿用应用常规 Miuix 页面底色与渐进模糊玻璃顶栏
    val pageBg = MiuixTheme.colorScheme.surface
    val primaryContent = MiuixTheme.colorScheme.onSurface
    val popupWidth = 216.dp
    val layersMaxHeight = 312.dp
    val isDockExpanded = showFloatingPad && canShowPadAction
    val headerBlurBackdrop = if (backdrop != null && LocalBlurEnabled.current && isRuntimeShaderSupported()) {
        backdrop
    } else {
        null
    }
    val controlCenterAnchor = rememberGlassPopupAnchor()
    val layersAnchor = rememberGlassPopupAnchor()

    CompositionLocalProvider(LocalAppBackdrop provides backdrop) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBg),
            ) {
                // ================= 1. 可缩放/平移画布（单独录制 backdrop，供外部悬浮层与底部面板采样） =================
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(pageBg)
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                        .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (canvasScale * zoom).coerceIn(
                                CANVAS_MIN_SCALE,
                                CANVAS_MAX_SCALE
                            )
                            canvasScale = nextScale
                            canvasOffset = Offset(
                                x = (canvasOffset.x + pan.x).coerceIn(-680f * nextScale, 680f * nextScale),
                                y = (canvasOffset.y + pan.y).coerceIn(-680f * nextScale, 680f * nextScale),
                            )
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        // 点击画布空白区域只关闭弹出面板，不退出单选/多选状态
                        when {
                            showControlCenterPopover -> showControlCenterPopover = false
                            showLayersPopover -> showLayersPopover = false
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                // 居中可缩放平移的媒体卡片实体 + 底边高度拖动手柄（区分横竖屏卡片宽度）
                val configuration = LocalConfiguration.current
                val fixedCardWidth = remember(configuration.screenWidthDp, configuration.screenHeightDp, isIsland) {
                    resolveMediaPreviewCardWidth(
                        screenWidthDp = configuration.screenWidthDp,
                        screenHeightDp = configuration.screenHeightDp,
                        isIsland = isIsland,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(fixedCardWidth)
                        .graphicsLayer {
                            translationX = canvasOffset.x
                            translationY = canvasOffset.y
                            scaleX = canvasScale
                            scaleY = canvasScale
                            transformOrigin = TransformOrigin.Center
                        },
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        MediaPreviewCard(
                            showShadow = previewSnapshot.showShadow,
                            coverStyle = previewSnapshot.coverStyle,
                            hideCoverSource = previewSnapshot.hideCoverSource,
                            disableCoverFlip = previewSnapshot.disableCoverFlip,
                            actionOrder = previewSnapshot.actionOrder,
                            actionAlignLeft = previewSnapshot.actionAlignLeft,
                            layoutStyle = currentBuiltInStyle,
                            customLayoutSpec = spec,
                            isIslandPreview = isIsland,
                            canvasMode = true,
                            showLayoutBounds = showLayoutBounds,
                            showLayoutGrid = showGrid,
                            selectedElement = selectedElement,
                            selectedElements = selectedElements,
                            onSelectElement = ::handleCanvasElementClick,
                            onLongSelectElement = ::handleCanvasLongSelect,
                            onDragElementStart = { _ ->
                                beginSpecChange()
                            },
                            onDragElement = { el, dx, dy ->
                                val targets = if (el in selectedElements) activeElements else listOf(el)
                                var next = spec
                                targets.forEach { target -> next = next.translateElement(target, dx, dy) }
                                updateSpecPreview(next)
                            },
                            onDragElementEnd = { el ->
                                val targets = if (el in selectedElements) activeElements else listOf(el)
                                var next = spec
                                targets.forEach { target -> next = next.snapElementPosition(target, step = 0.5f) }
                                spec = next
                                commitSpecPreview()
                            },
                            onResizeElementStart = if (isMultiSelectActive) null else { _ ->
                                beginSpecChange()
                            },
                            onResizeElement = if (isMultiSelectActive) null else { el, dw, dh ->
                                updateSpecPreview(spec.resizeElement(el, dw, dh))
                            },
                            onResizeElementEnd = if (isMultiSelectActive) null else { el ->
                                spec = spec.snapElementSize(el, step = 0.5f)
                                commitSpecPreview()
                            },
                            cardTheme = when {
                                previewBgIsDarkOverride == true &&
                                    previewSnapshot.backgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT ->
                                    RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK
                                previewBgIsDarkOverride == false &&
                                    previewSnapshot.backgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT ->
                                    RootConstants.MEDIA_CARD_THEME_ALWAYS_LIGHT
                                else -> previewSnapshot.cardTheme
                            },
                            previewColorBgIsDarkOverride = previewBgIsDarkOverride,
                            backgroundStyle = previewSnapshot.backgroundStyle,
                            backgroundBlur = previewSnapshot.backgroundBlur,
                            backgroundColorAnimation = previewSnapshot.backgroundColorAnimation,
                            backgroundAutoInvert = previewSnapshot.backgroundAutoInvert,
                            softCoverTone = previewSnapshot.softCoverTone,
                            ambientFlowMode = previewSnapshot.ambientFlowMode,
                            removeAmbientFlowOnPause = previewSnapshot.removeAmbientFlowOnPause,
                            waveProgress = previewSnapshot.waveProgress,
                            progressHeadGlow = previewSnapshot.progressHeadGlow,
                            verticalProgressThumb = previewSnapshot.verticalProgressThumb,
                            hideProgressThumb = previewSnapshot.hideProgressThumb,
                        )
                    }

                    // 卡片底边高度拖动手柄（始终占位避免显隐时卡片上下跳动）
                    CanvasHeightResizeHandle(
                        visible = activeElements.isEmpty(),
                        cardHeight = spec.cardHeight,
                        pillBg = MiuixTheme.colorScheme.surfaceContainer,
                        onDragStart = {
                            beginSpecChange()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onHeightDelta = { deltaU ->
                            updateSpecPreview(spec.copy(cardHeight = (spec.cardHeight + deltaU)).clamped())
                        },
                        onDragEnd = {
                            spec = spec.copy(cardHeight = spec.cardHeight.roundToInt().toFloat()).clamped()
                            commitSpecPreview()
                        },
                    )
                }
            }

            // ================= 2. 顶部渐进渐变模糊区域：区域1（预设名 + 返回/撤销/重做/保存）+ 区域2（组件状态 + 控制中心/图层） =================
            val headerPrimaryEl = activeElements.firstOrNull()
            val statusTitle = when {
                activeElements.isEmpty() -> ""
                activeElements.size == 1 && headerPrimaryEl != null -> mediaLayoutElementFullTitle(headerPrimaryEl)
                else -> stringResource(R.string.format_media_multi_selected, activeElements.size)
            }
            val statusDetail = when {
                activeElements.isEmpty() -> stringResource(
                    if (multiSelectMode) {
                        R.string.hint_media_canvas_multi_select
                    } else {
                        R.string.hint_media_canvas_edit_idle
                    }
                )
                activeElements.size == 1 && headerPrimaryEl != null -> {
                    val posPair = spec.elementPosition(headerPrimaryEl)
                    val sizePair = spec.elementSize(headerPrimaryEl)
                    val xText = posPair?.let { formatStatusNumber(it.first) }.orEmpty()
                    val yText = posPair?.let { formatStatusNumber(it.second) }.orEmpty()
                    val wText = sizePair?.let { formatStatusNumber(it.first) }.orEmpty()
                    val hText = sizePair?.let { formatStatusNumber(it.second) }.orEmpty()
                    val tSpec = spec.textSpecOf(headerPrimaryEl)
                    if (tSpec != null) {
                        val hDisplay = if (tSpec.height <= 0f) {
                            stringResource(R.string.label_media_size_auto)
                        } else {
                            formatStatusNumber(tSpec.height)
                        }
                        val sText = formatStatusNumber(tSpec.fontSize)
                        "X $xText  Y $yText  ·  W $wText  H $hDisplay  S $sText"
                    } else {
                        "X $xText  Y $yText  ·  $wText × $hText"
                    }
                }
                else -> stringResource(R.string.hint_media_canvas_multi_select)
            }
            val headerBandBrush = remember(pageBg) { GlassTopAppBarDefaults.bandBrush(pageBg) }
            val headerBlurGradient = remember { ProgressiveBlur.Top.copy(curve = 0.6f) }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
            ) {
                // 渐变透明度 + 渐进模糊背景层（涵盖状态栏、两行顶部区域及向下淡出余量）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(
                            if (headerBlurBackdrop != null) {
                                Modifier.progressiveTextureBlur(
                                    backdrop = headerBlurBackdrop,
                                    shape = RectangleShape,
                                    gradient = headerBlurGradient,
                                    blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                                    enabled = true,
                                )
                            } else {
                                Modifier
                            }
                        )
                        .background(brush = headerBandBrush),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 6.dp, bottom = GlassTopAppBarDefaults.BandOverhang),
                ) {
                    // 区域 1：返回 + 预设名（点击改名）+ 撤销 / 重做 / 保存（图标间距 8dp）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EditorGlassCircleButton(
                            backdrop = headerBlurBackdrop,
                            onClick = ::handleBack,
                        ) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(R.string.back),
                                tint = primaryContent,
                            )
                        }

                        Text(
                            text = presetName.ifBlank { stringResource(R.string.title_media_layout_custom) },
                            color = primaryContent,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showNameDialog = true }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        )

                        EditorGlassCircleButton(
                            enabled = undoStack.isNotEmpty(),
                            backdrop = headerBlurBackdrop,
                            onClick = ::performUndo,
                        ) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Undo,
                                contentDescription = stringResource(R.string.action_media_canvas_undo),
                                tint = primaryContent.copy(alpha = if (undoStack.isNotEmpty()) 1f else 0.30f),
                            )
                        }
                        EditorGlassCircleButton(
                            enabled = redoStack.isNotEmpty(),
                            backdrop = headerBlurBackdrop,
                            onClick = ::performRedo,
                        ) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Redo,
                                contentDescription = stringResource(R.string.action_media_canvas_redo),
                                tint = primaryContent.copy(alpha = if (redoStack.isNotEmpty()) 1f else 0.30f),
                            )
                        }
                        EditorGlassCircleButton(
                            backdrop = headerBlurBackdrop,
                            onClick = {
                                if (!isDirty && editId != null) {
                                    navigator.pop()
                                } else if (savePreset()) {
                                    navigator.pop()
                                }
                            },
                        ) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.Save,
                                contentDescription = stringResource(R.string.save),
                                tint = primaryContent,
                            )
                        }
                    }

                    // 区域 2：48dp 整条玻璃悬浮胶囊行（材质与模糊采样对齐标准 GlassTopAppBarDefaults）
                    val statusBarShape = rememberSquircleShape(GlassCapsule)
                    val statusBarFill = GlassTopAppBarDefaults.buttonFill()
                    val statusBarMaterial = GlassTopAppBarDefaults.buttonMaterial()
                    val statusBarStroke = GlassTopAppBarDefaults.buttonStroke()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(48.dp)
                            .glassPanel(
                                backdrop = headerBlurBackdrop,
                                shape = statusBarShape,
                                material = statusBarMaterial,
                                stroke = statusBarStroke,
                                shadow = GlassShadows.Regular,
                                shading = false,
                                fallback = Modifier.background(statusBarFill),
                            )
                            .then(
                                if (headerBlurBackdrop != null) {
                                    Modifier.background(
                                        color = statusBarFill.copy(alpha = 0.36f),
                                        shape = statusBarShape,
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 4.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (statusTitle.isNotEmpty()) {
                                Text(
                                    text = statusTitle,
                                    style = MiuixTheme.textStyles.footnote1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = statusDetail,
                                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (activeElements.isNotEmpty()) {
                            AdaptiveIconButton(
                                onClick = {
                                    if (multiSelectMode && activeElements.size >= 2) {
                                        multiSelectMode = false
                                    }
                                    selectedElements = emptySet()
                                    showFloatingPad = false
                                },
                                minWidth = 36.dp,
                                minHeight = 36.dp,
                            ) {
                                AdaptiveTopBarIcon(
                                    symbol = MiuixIcons.Symbol.Close,
                                    contentDescription = stringResource(R.string.action_media_canvas_clear_selection),
                                    tint = primaryContent,
                                )
                            }
                        }

                        AdaptiveIconButton(
                            onClick = {
                                if (!showControlCenterPopover) {
                                    showLayersPopover = false
                                    showFloatingPad = false
                                }
                                showControlCenterPopover = !showControlCenterPopover
                            },
                            minWidth = 36.dp,
                            minHeight = 36.dp,
                            modifier = Modifier.glassPopupAnchor(
                                anchor = controlCenterAnchor,
                                cornerRadius = 18.dp,
                                floating = false,
                            ),
                        ) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.ControlCenter,
                                contentDescription = stringResource(R.string.action_media_canvas_control_center),
                                tint = primaryContent,
                                modifier = Modifier.glassPopupAnchorContent(controlCenterAnchor),
                            )
                        }

                        AdaptiveIconButton(
                            onClick = {
                                if (!showLayersPopover) {
                                    showControlCenterPopover = false
                                    showFloatingPad = false
                                }
                                showLayersPopover = !showLayersPopover
                            },
                            minWidth = 36.dp,
                            minHeight = 36.dp,
                            modifier = Modifier.glassPopupAnchor(
                                anchor = layersAnchor,
                                cornerRadius = 18.dp,
                                floating = false,
                            ),
                        ) {
                            AdaptiveTopBarIcon(
                                symbol = MiuixIcons.Symbol.MultipleFiles,
                                contentDescription = stringResource(R.string.action_media_canvas_layers),
                                tint = primaryContent,
                                modifier = Modifier.glassPopupAnchorContent(layersAnchor),
                            )
                        }
                    }
                }
            }

            // ================= 3. Miuix 原生形变展开面板（原图标隐藏，从按钮原位放大展开） =================
            GlassTransformPopup(
                show = showControlCenterPopover,
                onDismissRequest = { showControlCenterPopover = false },
                anchor = controlCenterAnchor,
                backdrop = headerBlurBackdrop,
                sizing = GlassPopupSizing(
                    minWidth = popupWidth,
                    maxWidth = popupWidth,
                    maxHeight = 420.dp,
                    safeMargin = 12.dp,
                ),
                // 居中对齐结合右侧安全边距裁剪，使控制面板右缘与图层按钮对齐并遮住图层按钮
                horizontalAlignment = Alignment.CenterHorizontally,
                anchorContent = {
                    AdaptiveTopBarIcon(
                        symbol = MiuixIcons.Symbol.ControlCenter,
                        contentDescription = null,
                        tint = primaryContent,
                    )
                },
            ) {
                CanvasControlCenterItems(
                    showLayoutBounds = showLayoutBounds,
                    onToggleLayoutBounds = { showLayoutBounds = it },
                    showGrid = showGrid,
                    onToggleGrid = { showGrid = it },
                    multiSelectMode = multiSelectMode,
                    onToggleMultiSelectMode = ::toggleMultiSelectMode,
                    spec = spec,
                    selectedTemplateIndex = selectedTemplateIndex,
                    isGlassStyle = true,
                    onSelectBuiltInTemplate = { idx, style ->
                        selectedTemplateIndex = idx
                        val tpl = MediaCardLayoutPresets.forStyle(style, host).normalizedForEditor()
                        updateSpecWithUndo(tpl.copy(id = spec.id, name = presetName))
                    },
                    onSpecChange = ::updateSpecWithUndo,
                    onRequestImportXml = {
                        showControlCenterPopover = false
                        xmlPickerLauncher.launch(arrayOf("application/xml", "text/xml", "text/plain", "*/*"))
                    },
                    onRequestFloatInput = { req ->
                        showControlCenterPopover = false
                        floatInputRequest = req
                    },
                )
            }

            GlassTransformPopup(
                show = showLayersPopover,
                onDismissRequest = { showLayersPopover = false },
                anchor = layersAnchor,
                backdrop = headerBlurBackdrop,
                sizing = GlassPopupSizing(
                    minWidth = popupWidth,
                    maxWidth = popupWidth,
                    maxHeight = layersMaxHeight,
                    safeMargin = 12.dp,
                ),
                horizontalAlignment = Alignment.End,
                anchorContent = {
                    AdaptiveTopBarIcon(
                        symbol = MiuixIcons.Symbol.MultipleFiles,
                        contentDescription = null,
                        tint = primaryContent,
                    )
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    CanvasLayersItems(
                        elements = layerElements,
                        selectedElements = selectedElements,
                        spec = spec,
                        onRowClick = ::handleLayerRowClick,
                        onToggleVisible = { el ->
                            updateSpecWithUndo(spec.toggleElementVisible(el))
                        },
                        onClickAsset = { el ->
                            if (!spec.supportsCustomAsset(el)) return@CanvasLayersItems
                            val hasAnyAsset = spec.elementCustomAssetId(el) != null ||
                                spec.elementSecondaryAssetId(el) != null
                            if (el == MediaLayoutElement.ACTION_2 || hasAnyAsset) {
                                showLayersPopover = false
                                assetActionElement = el
                            } else {
                                showLayersPopover = false
                                pendingAssetElement = el
                                pendingAssetSecondary = false
                                assetPickerLauncher.launch(arrayOf("*/*"))
                            }
                        },
                    )
                }
            }

            // ================= 4. 一体式底部悬浮工具栏与展开属性面板（无标题/无关闭按钮，原底栏常驻底部） =================
            val primaryElForTitle = activeElements.firstOrNull()
            val primaryElTitle = primaryElForTitle?.let { mediaLayoutElementFullTitle(it) }.orEmpty()
            val zoomPct = (canvasScale * 100f).roundToInt()

            fun toggleDockTarget(target: TactilePadTarget) {
                commitSpecPreview()
                if (isDockExpanded && padTarget == target) {
                    showFloatingPad = false
                } else {
                    showControlCenterPopover = false
                    showLayersPopover = false
                    padTarget = target
                    showFloatingPad = true
                }
            }

            val isSystemDark = isSystemInDarkTheme()
            val defaultPreviewDarkBg = when (previewSnapshot.cardTheme) {
                RootConstants.MEDIA_CARD_THEME_ALWAYS_LIGHT -> false
                RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK -> true
                else -> isSystemDark
            }

            FloatingEditorDock(
                expanded = isDockExpanded,
                elements = activeElements,
                spec = spec,
                target = padTarget,
                isCircleCover = isCircleCover,
                initialPreviewDarkBg = defaultPreviewDarkBg,
                onPreviewDarkBgChange = { previewBgIsDarkOverride = it },
                onRequestImportFont = { el ->
                    val currentFont = spec.textSpecOf(el)?.fontFamily.orEmpty()
                    if (currentFont.isNotBlank()) {
                        fontActionElement = el
                    } else {
                        pendingFontElement = el
                        fontPickerLauncher.launch(arrayOf("*/*"))
                    }
                },
                backdrop = headerBlurBackdrop,
                onSpecChange = ::updateSpecWithUndo,
                onSpecPreviewChange = ::updateSpecPreview,
                onSpecCommit = ::commitSpecPreview,
                onDeltaPos = { dx, dy ->
                    var next = spec
                    activeElements.forEach { el -> next = next.translateElement(el, dx, dy) }
                    updateSpecPreview(next)
                },
                onSnapPos = {
                    var next = spec
                    activeElements.forEach { el -> next = next.snapElementPosition(el, 0.5f) }
                    spec = next
                    commitSpecPreview()
                },
                onCenterH = {
                    updateSpecWithUndo(spec.centerElementsHorizontally(activeElements))
                },
                onCenterV = {
                    updateSpecWithUndo(spec.centerElementsVertically(activeElements))
                },
                onStatusClick = {
                    if (activeElements.size == 1 && primaryElForTitle != null) {
                        openStatusPairInput(primaryElForTitle, primaryElTitle)
                    }
                },
                onRequestFloatInput = { floatInputRequest = it },
                onRequestHexColorInput = { hexColorInputRequest = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // 左侧：缩放百分比（与右侧按钮统一胶囊容器风格，点击一键归位 100% 居中）
                    BottomBarActionPill(
                        text = "$zoomPct%",
                        enabled = true,
                        primary = false,
                        tabularNumbers = true,
                        fixedWidth = 56.dp,
                        onClick = {
                            canvasScale = 1f
                            canvasOffset = Offset.Zero
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                    )

                    // 右侧：「位置」「尺寸」「颜色/不透明度」「自定义」四个独立按钮（全部一视同仁，选中态高亮）
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BottomBarActionPill(
                            text = stringResource(R.string.label_media_pad_target_pos),
                            enabled = canShowPadAction,
                            primary = isDockExpanded && padTarget == TactilePadTarget.POSITION,
                            onClick = { toggleDockTarget(TactilePadTarget.POSITION) },
                        )
                        BottomBarActionPill(
                            text = stringResource(R.string.label_media_pad_target_size),
                            enabled = canShowSizeAction,
                            primary = isDockExpanded && padTarget == TactilePadTarget.SIZE,
                            onClick = { toggleDockTarget(TactilePadTarget.SIZE) },
                        )
                        BottomBarActionPill(
                            text = stringResource(
                                if (isSingleCoverSelected) {
                                    R.string.label_media_layer_opacity
                                } else {
                                    R.string.label_media_style_color
                                }
                            ),
                            enabled = canShowPadAction,
                            primary = isDockExpanded && padTarget == TactilePadTarget.COLOR,
                            onClick = { toggleDockTarget(TactilePadTarget.COLOR) },
                        )
                        BottomBarActionPill(
                            text = stringResource(R.string.label_media_pad_target_customize),
                            enabled = canShowCustomizeAction,
                            primary = isDockExpanded && padTarget == TactilePadTarget.CUSTOMIZE,
                            onClick = { toggleDockTarget(TactilePadTarget.CUSTOMIZE) },
                        )
                    }
                }
            }
        }
    }
    }

    // ================= 7. 弹窗宿主（数值、双值、Hex、改名、未保存拦截） =================
    SpecFloatInputDialogHost(
        request = floatInputRequest,
        onDismiss = { floatInputRequest = null }
    )
    SpecPairInputDialogHost(
        request = pairInputRequest,
        onDismiss = { pairInputRequest = null }
    )
    SpecHexColorInputDialogHost(
        request = hexColorInputRequest,
        onDismiss = { hexColorInputRequest = null }
    )
    TextInputDialog(
        show = showNameDialog,
        title = stringResource(R.string.title_media_layout_preset_name),
        label = "",
        initialValue = presetName,
        onDismiss = { showNameDialog = false },
        onConfirm = { presetName = it }
    )

    val activeAssetActionEl = assetActionElement
    val isPlayPauseAssetEl = activeAssetActionEl == MediaLayoutElement.ACTION_2
    val hasClearableAsset = activeAssetActionEl != null && (
        spec.elementCustomAssetId(activeAssetActionEl) != null ||
            spec.elementSecondaryAssetId(activeAssetActionEl) != null
        )
    AdaptiveDialog(
        show = activeAssetActionEl != null,
        title = activeAssetActionEl?.let { mediaLayoutElementFullTitle(it) }
            ?: stringResource(R.string.dialog_media_asset_action_title),
        summary = stringResource(R.string.dialog_media_asset_action_summary),
        onDismissRequest = { assetActionElement = null },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isPlayPauseAssetEl) {
                AdaptiveDialogButton(
                    role = AdaptiveDialogButtonRole.Primary,
                    text = stringResource(R.string.action_media_set_play_asset),
                    onClick = {
                        val target = assetActionElement
                        assetActionElement = null
                        if (target != null) {
                            pendingAssetElement = target
                            pendingAssetSecondary = false
                            assetPickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                AdaptiveDialogButton(
                    text = stringResource(R.string.action_media_set_pause_asset),
                    onClick = {
                        val target = assetActionElement
                        assetActionElement = null
                        if (target != null) {
                            pendingAssetElement = target
                            pendingAssetSecondary = true
                            assetPickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                AdaptiveDialogButton(
                    role = AdaptiveDialogButtonRole.Primary,
                    text = stringResource(R.string.action_media_replace_asset),
                    onClick = {
                        val target = assetActionElement
                        assetActionElement = null
                        if (target != null) {
                            pendingAssetElement = target
                            pendingAssetSecondary = false
                            assetPickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (hasClearableAsset) {
                AdaptiveDialogButton(
                    text = stringResource(R.string.action_media_clear_asset),
                    onClick = {
                        val target = assetActionElement
                        assetActionElement = null
                        if (target != null) {
                            updateSpecWithUndo(
                                spec.setElementCustomAssetId(target, null)
                                    .setElementSecondaryAssetId(target, null)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val activeFontActionEl = fontActionElement
    AdaptiveDialog(
        show = activeFontActionEl != null,
        title = activeFontActionEl?.let { mediaLayoutElementFullTitle(it) }
            ?: stringResource(R.string.label_media_style_font),
        summary = stringResource(R.string.dialog_custom_font_action_summary),
        onDismissRequest = { fontActionElement = null },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(R.string.action_replace_custom_font),
                onClick = {
                    val target = fontActionElement
                    fontActionElement = null
                    if (target != null) {
                        pendingFontElement = target
                        fontPickerLauncher.launch(arrayOf("*/*"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_clear_custom_font),
                onClick = {
                    val target = fontActionElement
                    fontActionElement = null
                    if (target != null) {
                        val cur = spec.textSpecOf(target)
                        if (cur != null) {
                            updateSpecWithUndo(spec.withTextSpec(target, cur.copy(fontFamily = "")))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    AdaptiveDialog(
        show = showUnsavedDialog,
        title = stringResource(R.string.dialog_media_layout_unsaved_title),
        summary = stringResource(R.string.dialog_media_layout_unsaved_summary),
        onDismissRequest = { showUnsavedDialog = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(
                    id = if (editId != null) {
                        R.string.action_save_changes
                    } else {
                        R.string.action_save_as_new_media_layout
                    }
                ),
                onClick = {
                    if (savePreset()) {
                        showUnsavedDialog = false
                        navigator.pop()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.action_discard_changes),
                onClick = {
                    showUnsavedDialog = false
                    cleanupOrphanResourcesAsync()
                    navigator.pop()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CanvasHeightResizeHandle(
    visible: Boolean,
    cardHeight: Float,
    pillBg: Color,
    onDragStart: () -> Unit,
    onHeightDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val barColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val latestOnDragStart by androidx.compose.runtime.rememberUpdatedState(onDragStart)
    val latestOnHeightDelta by androidx.compose.runtime.rememberUpdatedState(onHeightDelta)
    val latestOnDragEnd by androidx.compose.runtime.rememberUpdatedState(onDragEnd)
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "canvas_height_handle_alpha",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(top = 8.dp)
            .graphicsLayer { this.alpha = alpha }
            .then(
                if (visible) {
                    Modifier.pointerInput(density) {
                        detectVerticalDragGestures(
                            onDragStart = { latestOnDragStart() },
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragEnd() },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                // 手柄位于画布 graphicsLayer 内部，Compose 已按画布缩放自动换算局部坐标，无需二次除以 scale
                                val deltaDp = with(density) { dragAmount.toDp().value }
                                latestOnHeightDelta(deltaDp)
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(barColor)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${cardHeight.roundToInt()} u",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = barColor,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(pillBg)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

private fun formatStatusNumber(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    val normalized = if (rounded == 0f) 0f else rounded
    return String.format(Locale.ROOT, "%.1f", normalized).removeSuffix(".0")
}

@Composable
private fun EditorGlassCircleButton(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    GlassIconButton(
        onClick = { if (enabled) onClick() },
        modifier = modifier,
        backdrop = backdrop,
        inheritTopBarMaterial = false,
        size = GlassTopAppBarDefaults.ButtonSize,
        fill = GlassTopAppBarDefaults.buttonFill(),
        material = GlassTopAppBarDefaults.buttonMaterial(),
        stroke = GlassTopAppBarDefaults.buttonStroke(),
        shadow = GlassShadows.Regular,
        content = content,
    )
}

@Composable
private fun BottomBarActionPill(
    text: String,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
    tabularNumbers: Boolean = false,
    fixedWidth: androidx.compose.ui.unit.Dp? = null,
) {
    val targetBg = when {
        !enabled -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.035f)
        primary -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    }
    val targetText = when {
        !enabled -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        primary -> MiuixTheme.colorScheme.onPrimary
        else -> MiuixTheme.colorScheme.onSurface
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 160),
        label = "dock_pill_bg",
    )
    val textColor by animateColorAsState(
        targetValue = targetText,
        animationSpec = tween(durationMillis = 160),
        label = "dock_pill_fg",
    )
    val baseTextStyle = MiuixTheme.textStyles.footnote1
    Box(
        modifier = Modifier
            .then(if (fixedWidth != null) Modifier.width(fixedWidth) else Modifier)
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (fixedWidth != null) 0.dp else 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = if (tabularNumbers) baseTextStyle.copy(fontFeatureSettings = "tnum") else baseTextStyle,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun CanvasControlCenterItems(
    showLayoutBounds: Boolean,
    onToggleLayoutBounds: (Boolean) -> Unit,
    showGrid: Boolean,
    onToggleGrid: (Boolean) -> Unit,
    multiSelectMode: Boolean,
    onToggleMultiSelectMode: (Boolean) -> Unit,
    spec: MediaCardLayoutSpec,
    selectedTemplateIndex: Int,
    isGlassStyle: Boolean,
    onSelectBuiltInTemplate: (Int, Int) -> Unit,
    onSpecChange: (MediaCardLayoutSpec) -> Unit,
    onRequestImportXml: () -> Unit,
    onRequestFloatInput: (SpecFloatInputRequest) -> Unit,
) {
    val styleOptions = remember {
        listOf(
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM,
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_IOS,
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_COLOROS,
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_ONEUI,
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_MIUI,
            RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_PIXEL,
        )
    }
    var showTemplateMenu by remember { mutableStateOf(false) }
    val heightTitle = stringResource(R.string.label_media_spec_card_height)
    val heightDesc = stringResource(R.string.desc_media_spec_card_height)
    val loadTemplateTitle = stringResource(R.string.title_media_canvas_load_params)
    val multiTitle = stringResource(R.string.title_media_canvas_multi_select)
    val boundsTitle = stringResource(R.string.title_media_canvas_show_bounds)
    val gridTitle = stringResource(R.string.title_media_canvas_show_grid)
    val heightValueText = "${formatSpecNumber(spec.cardHeight)} u"

    if (showTemplateMenu) {
        GlassPopupItem(
            text = stringResource(R.string.back),
            icon = adaptiveBackIcon(),
            onClick = { showTemplateMenu = false },
        )
        styleOptions.forEachIndexed { idx, style ->
            GlassPopupItem(
                text = mediaLayoutStyleLabel(style),
                selected = idx == selectedTemplateIndex,
                onClick = {
                    onSelectBuiltInTemplate(idx, style)
                    showTemplateMenu = false
                },
            )
        }
        return
    }

    val openHeightDialog: () -> Unit = {
        onRequestFloatInput(
            SpecFloatInputRequest(
                title = heightTitle,
                summary = heightDesc,
                value = spec.cardHeight,
                min = MediaCardLayoutSpec.Limits.CARD_HEIGHT_MIN,
                max = MediaCardLayoutSpec.Limits.CARD_HEIGHT_MAX,
                unit = "u",
                apply = { onSpecChange(spec.copy(cardHeight = it).clamped()) },
            )
        )
    }

    GlassPopupItem(
        text = multiTitle,
        icon = MiuixIcons.Symbol.MultiSelect.toImageVector(),
        selected = multiSelectMode,
        onClick = { onToggleMultiSelectMode(!multiSelectMode) },
    )
    GlassPopupItem(
        text = boundsTitle,
        icon = MiuixIcons.Symbol.Viewfinder.toImageVector(),
        selected = showLayoutBounds,
        onClick = { onToggleLayoutBounds(!showLayoutBounds) },
    )
    GlassPopupItem(
        text = gridTitle,
        icon = MiuixIcons.Symbol.GridView.toImageVector(),
        selected = showGrid,
        onClick = { onToggleGrid(!showGrid) },
    )
    GlassPopupItem(
        text = loadTemplateTitle,
        icon = MiuixIcons.Symbol.Import.toImageVector(),
        showArrow = true,
        onClick = { showTemplateMenu = true },
    )
    GlassPopupItem(
        text = stringResource(R.string.title_media_canvas_import_xml),
        icon = MiuixIcons.Symbol.Import.toImageVector(),
        onClick = onRequestImportXml,
    )
    GlassPopupItem(
        text = heightTitle,
        summary = heightValueText,
        icon = MiuixIcons.Symbol.ScreenSize.toImageVector(),
        onClick = openHeightDialog,
    )
}

@Composable
private fun CanvasLayersItems(
    elements: List<MediaLayoutElement>,
    selectedElements: Set<MediaLayoutElement>,
    spec: MediaCardLayoutSpec,
    onRowClick: (MediaLayoutElement) -> Unit,
    onToggleVisible: (MediaLayoutElement) -> Unit,
    onClickAsset: (MediaLayoutElement) -> Unit,
) {
    val itemCornerRadius = if (LocalGlassStyle.current) GlassPopupDefaults.ItemPressRadius else 10.dp
    elements.forEach { element ->
        CanvasLayerRow(
            element = element,
            selected = element in selectedElements,
            visible = spec.isElementVisible(element),
            supportsAsset = spec.supportsCustomAsset(element),
            customAssetId = spec.elementCustomAssetId(element),
            itemCornerRadius = itemCornerRadius,
            onClick = { onRowClick(element) },
            onToggleVisible = { onToggleVisible(element) },
            onClickAsset = { onClickAsset(element) },
        )
    }
}

@Composable
private fun CanvasLayerRow(
    element: MediaLayoutElement,
    selected: Boolean,
    visible: Boolean,
    supportsAsset: Boolean,
    customAssetId: String?,
    itemCornerRadius: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onToggleVisible: () -> Unit,
    onClickAsset: () -> Unit,
) {
    val rowBg = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent
    val contentColor = when {
        selected -> MiuixTheme.colorScheme.onPrimary
        visible -> MiuixTheme.colorScheme.onSurface
        else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.42f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(itemCornerRadius))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Show / Hide icon（隐藏时用斜线穿过眼睛表示）
        val eyeTint = if (selected) {
            MiuixTheme.colorScheme.onPrimary.copy(alpha = if (visible) 1f else 0.55f)
        } else {
            MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = if (visible) 1f else 0.45f)
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleVisible),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .then(
                        if (!visible) {
                            Modifier
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    val start = Offset(size.width * 0.16f, size.height * 0.16f)
                                    val end = Offset(size.width * 0.84f, size.height * 0.84f)
                                    // 先擦除斜线旁边的眼睛轮廓，再绘制清晰斜线
                                    drawLine(
                                        color = Color.Transparent,
                                        start = start,
                                        end = end,
                                        strokeWidth = 3.2.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        blendMode = BlendMode.Clear,
                                    )
                                    drawLine(
                                        color = eyeTint,
                                        start = start,
                                        end = end,
                                        strokeWidth = 1.45.dp.toPx(),
                                        cap = StrokeCap.Round,
                                    )
                                }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Show.toImageVector(),
                    contentDescription = stringResource(R.string.label_media_pad_visible),
                    tint = eyeTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // 2. 当前素材缩略图区域（支持导入的元素点击直接导入，已有素材时点击弹出更换/清除弹窗）
        LayerAssetThumbnail(
            element = element,
            selected = selected,
            supportsAsset = supportsAsset,
            customAssetId = customAssetId,
            contentColor = contentColor,
            onClick = onClickAsset,
        )

        // 3. 图层文字
        Text(
            text = mediaLayoutElementFullTitle(element),
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LayerAssetThumbnail(
    element: MediaLayoutElement,
    selected: Boolean,
    supportsAsset: Boolean,
    customAssetId: String?,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val customBitmap = remember(customAssetId) {
        MediaCustomAssetStore.loadBitmapFromContext(context, customAssetId)
    }
    val boxBg = if (selected) {
        Color.White.copy(alpha = 0.18f)
    } else {
        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    }
    val iconTint = if (selected) Color.White else contentColor.copy(alpha = 0.85f)

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(boxBg)
            .then(
                if (supportsAsset) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (customBitmap != null && !customBitmap.isRecycled) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            return@Box
        }

        when (element) {
            MediaLayoutElement.ALBUM_ART -> {
                Image(
                    painter = painterResource(previewMediaTracks.first().coverRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            MediaLayoutElement.APP_ICON -> {
                Image(
                    painter = painterResource(R.drawable.media_app_icon),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            MediaLayoutElement.ACTION_0 -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_fav, tint = iconTint)
            }
            MediaLayoutElement.ACTION_1 -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_prev, tint = iconTint)
            }
            MediaLayoutElement.ACTION_2 -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_play, tint = iconTint)
            }
            MediaLayoutElement.ACTION_3 -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_next, tint = iconTint)
            }
            MediaLayoutElement.ACTION_4 -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_lyric, tint = iconTint)
            }
            MediaLayoutElement.SEAMLESS -> {
                DrawableThumbIcon(resId = R.drawable.ic_media_seamless, tint = iconTint)
            }
            MediaLayoutElement.PROGRESS_BAR -> {
                Canvas(modifier = Modifier.size(18.dp)) {
                    val cy = size.height / 2f
                    val trackH = 2.dp.toPx()
                    drawRoundRect(
                        color = iconTint.copy(alpha = 0.35f),
                        topLeft = Offset(1.dp.toPx(), cy - trackH / 2f),
                        size = Size(size.width - 2.dp.toPx(), trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                    )
                    drawRoundRect(
                        color = iconTint,
                        topLeft = Offset(1.dp.toPx(), cy - trackH / 2f),
                        size = Size(size.width * 0.52f, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                    )
                    drawCircle(
                        color = iconTint,
                        radius = 2.4.dp.toPx(),
                        center = Offset(size.width * 0.54f, cy),
                    )
                }
            }
            MediaLayoutElement.MUSIC_WAVE -> {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val barW = 2.dp.toPx()
                    val heights = floatArrayOf(0.45f, 0.85f, 0.60f)
                    val step = size.width / 4f
                    heights.forEachIndexed { idx, ratio ->
                        val h = size.height * ratio
                        val cx = step * (idx + 1)
                        drawRoundRect(
                            color = iconTint,
                            topLeft = Offset(cx - barW / 2f, (size.height - h) / 2f),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }
            }
            MediaLayoutElement.ELAPSED_TIME,
            MediaLayoutElement.TOTAL_TIME -> {
                Text(
                    text = "0:0",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = iconTint,
                    maxLines = 1,
                )
            }
            else -> {
                Text(
                    text = "Aa",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = iconTint,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DrawableThumbIcon(
    resId: Int,
    tint: Color,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { 18.dp.roundToPx() }.coerceAtLeast(16)
    val bitmap = remember(resId, sizePx) {
        ContextCompat.getDrawable(context, resId)?.toBitmap(width = sizePx, height = sizePx)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(16.dp),
        )
    }
}

internal fun loadMediaPreviewStyleSnapshot(
    prefs: android.content.SharedPreferences,
    isIsland: Boolean,
): MediaLayoutPreviewStyleSnapshot {
    return if (isIsland) {
        val rawFlowMode = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE
        )
        val mappedFlowMode = when (rawFlowMode) {
            RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DEFAULT ->
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DYNAMIC
            RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_DISABLED ->
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
            RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR ->
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_COVER_COLOR
            RootConstants.ISLAND_EXPANDED_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL ->
                RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_CUSTOM_FULL
            else -> RootConstants.NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE_DISABLED
        }
        val progressStyle = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE
        )
        val thumbStyle = prefs.getInt(
            RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE,
            RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_THUMB_STYLE
        )
        MediaLayoutPreviewStyleSnapshot(
            showShadow = false,
            coverStyle = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_COVER_STYLE
            ),
            hideCoverSource = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_HIDE_COVER_SOURCE
            ),
            disableCoverFlip = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_DISABLE_COVER_FLIP
            ),
            actionOrder = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ORDER
            ),
            actionAlignLeft = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_ACTION_ALIGN_LEFT
            ),
            cardTheme = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_CARD_THEME
            ),
            backgroundStyle = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_STYLE
            ),
            backgroundBlur = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_BLUR
            ),
            backgroundColorAnimation = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_COLOR_ANIMATION
            ),
            backgroundAutoInvert = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_BACKGROUND_AUTO_INVERT
            ),
            softCoverTone = prefs.getInt(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_SOFT_COVER_TONE
            ),
            ambientFlowMode = mappedFlowMode,
            removeAmbientFlowOnPause = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
            ),
            waveProgress = progressStyle == RootConstants.ISLAND_EXPANDED_MEDIA_PROGRESS_STYLE_WAVE,
            progressHeadGlow = prefs.getBoolean(
                RootConstants.KEY_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW,
                RootConstants.DEFAULT_HOOK_ISLAND_EXPANDED_MEDIA_PROGRESS_HEAD_GLOW
            ),
            verticalProgressThumb = thumbStyle == RootConstants.ISLAND_EXPANDED_MEDIA_THUMB_STYLE_VERTICAL,
            hideProgressThumb = thumbStyle == RootConstants.ISLAND_EXPANDED_MEDIA_THUMB_STYLE_HIDDEN,
        )
    } else {
        val progressStyle = prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_STYLE
        )
        val thumbStyle = prefs.getInt(
            RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE,
            RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_THUMB_STYLE
        )
        MediaLayoutPreviewStyleSnapshot(
            showShadow = !prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SHADOW
            ),
            coverStyle = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_COVER_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_COVER_STYLE
            ),
            hideCoverSource = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_HIDE_COVER_SOURCE
            ),
            disableCoverFlip = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_DISABLE_COVER_FLIP
            ),
            actionOrder = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ORDER
            ),
            actionAlignLeft = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_ACTION_ALIGN_LEFT
            ),
            cardTheme = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_CARD_THEME,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_CARD_THEME
            ),
            backgroundStyle = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_STYLE
            ),
            backgroundBlur = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_BLUR
            ),
            backgroundColorAnimation = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_COLOR_ANIMATION
            ),
            backgroundAutoInvert = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_BACKGROUND_AUTO_INVERT
            ),
            softCoverTone = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_SOFT_COVER_TONE
            ),
            ambientFlowMode = prefs.getInt(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_AMBIENT_FLOW_MODE
            ),
            removeAmbientFlowOnPause = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_REMOVE_AMBIENT_FLOW_ON_PAUSE
            ),
            waveProgress = progressStyle == RootConstants.NOTIFICATION_MEDIA_PROGRESS_STYLE_WAVE,
            progressHeadGlow = prefs.getBoolean(
                RootConstants.KEY_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW,
                RootConstants.DEFAULT_HOOK_NOTIFICATION_MEDIA_PROGRESS_HEAD_GLOW
            ),
            verticalProgressThumb = thumbStyle == RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_VERTICAL,
            hideProgressThumb = thumbStyle == RootConstants.NOTIFICATION_MEDIA_THUMB_STYLE_HIDDEN,
        )
    }
}

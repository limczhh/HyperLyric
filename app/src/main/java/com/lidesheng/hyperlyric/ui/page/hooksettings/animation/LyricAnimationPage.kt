// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.hooksettings.animation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimSpec
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimSpecCodec
import com.lidesheng.hyperlyric.lyric.view.animation.LyricAnimationPresets
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButtonRole
import com.lidesheng.hyperlyric.ui.component.dialog.SimpleDialog
import com.lidesheng.hyperlyric.ui.component.dialog.TextInputDialog
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.navigation.Route
import com.lidesheng.hyperlyric.ui.search.rememberSearchHighlightController
import com.lidesheng.hyperlyric.ui.search.ProvideSearchHighlight
import com.lidesheng.hyperlyric.ui.search.searchHighlightTarget
import com.lidesheng.hyperlyric.ui.component.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheet
import com.lidesheng.hyperlyric.ui.component.AdaptiveBottomSheetIconButton
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import com.lidesheng.hyperlyric.ui.component.rememberNavPagerState
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopBarIcon
import com.lidesheng.hyperlyric.ui.utils.LocalGlassStyle
import com.lidesheng.hyperlyric.ui.component.adaptiveBottomSheetCardColors
import com.lidesheng.hyperlyric.ui.component.AdaptiveTopAppBar
import com.lidesheng.hyperlyric.ui.component.BlurredBar
import com.lidesheng.hyperlyric.ui.component.adaptiveBackIcon
import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.RadioButton
import androidx.compose.ui.Alignment
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.preference.RadioButtonPreferenceDefaults
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun presetLabel(id: String): String = stringResource(
    when (id) {
        "fade" -> R.string.option_anim_preset_fade
        "slide_up" -> R.string.option_anim_preset_slide_up
        "slide_down" -> R.string.option_anim_preset_slide_down
        "slide_left" -> R.string.option_anim_preset_slide_left
        "slide_right" -> R.string.option_anim_preset_slide_right
        "zoom" -> R.string.option_anim_preset_zoom
        "landing" -> R.string.option_anim_preset_landing
        "bounce_up" -> R.string.option_anim_preset_bounce_up
        else -> R.string.option_anim_preset_fade
    }
)

@Composable
fun LyricAnimationPage() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }

    val geekUi = remember {
        prefs.getBoolean(UIConstants.KEY_GEEK_MODE, UIConstants.DEFAULT_GEEK_MODE)
    }

    var animEnable by remember {
        mutableStateOf(
            prefs.getBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, RootConstants.DEFAULT_HOOK_ANIM_ENABLE)
        )
    }
    var animSpeedRate by remember {
        mutableIntStateOf(
            RootConstants.normalizeHookAnimSpeedRate(
                prefs.getInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, RootConstants.DEFAULT_HOOK_ANIM_SPEED_RATE)
            )
        )
    }
    var userList by remember {
        mutableStateOf(
            LyricAnimSpecCodec.decodeList(prefs.getString(RootConstants.KEY_HOOK_ANIM_USER_LIST, null))
        )
    }
    var animId by remember {
        val stored = prefs.getString(RootConstants.KEY_HOOK_ANIM_ID, RootConstants.DEFAULT_HOOK_ANIM_ID)
        val valid = LyricAnimationPresets.getById(stored) != null ||
                (geekUi && userList.any { it.id == stored })
        mutableStateOf(if (valid && stored != null) stored else RootConstants.DEFAULT_HOOK_ANIM_ID)
    }
    var customEnabled by remember {
        mutableStateOf(
            geekUi && prefs.getBoolean(
                RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED,
                RootConstants.DEFAULT_HOOK_ANIM_CUSTOM_ENABLED
            )
        )
    }

    fun baseSpec(id: String): LyricAnimSpec =
        LyricAnimationPresets.getById(id)
            ?: userList.firstOrNull { it.id == id }
            ?: LyricAnimationPresets.Default

    var editor by remember {
        val draft = LyricAnimSpecCodec.decode(prefs.getString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, null))
        mutableStateOf(draft ?: baseSpec(animId))
    }

    val msgApplied = stringResource(R.string.toast_anim_applied)
    val msgNameTaken = stringResource(id = R.string.toast_anim_name_taken)
    val msgLimit = stringResource(R.string.toast_anim_limit, LyricAnimSpecCodec.MAX_USER_ANIMATIONS)
    val msgCopied = stringResource(R.string.toast_anim_copied)
    val msgImportEmpty = stringResource(R.string.toast_anim_import_empty)
    val defaultNameFormat = stringResource(R.string.format_anim_default_name)

    fun toast(message: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Custom(2000L)
            )
        }
    }

    fun persistList(list: List<LyricAnimSpec>) {
        userList = list
        PrefsBridge.putString(RootConstants.KEY_HOOK_ANIM_USER_LIST, LyricAnimSpecCodec.encodeList(list))
    }

    fun applyDraft(spec: LyricAnimSpec) {
        PrefsBridge.putString(RootConstants.KEY_HOOK_ANIM_CUSTOM_DRAFT, LyricAnimSpecCodec.encode(spec.clamped()))
    }

    fun selectAnimation(id: String) {
        animId = id
        PrefsBridge.putString(RootConstants.KEY_HOOK_ANIM_ID, id)
        val isUser = userList.any { it.id == id }
        customEnabled = isUser
        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, isUser)
        if (isUser) {
            editor = baseSpec(id)
            applyDraft(editor)
        }
    }
    fun selectCustom() {
        customEnabled = true
        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, true)
        applyDraft(editor)
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("lyric_animation", text))
        toast(msgCopied)
    }

    val selectedUser = userList.firstOrNull { it.id == animId }
    var showCustomSheet by remember { mutableStateOf(false) }
    var showSheetName by remember { mutableStateOf(false) }
    var showUnsaved by remember { mutableStateOf(false) }
    var showOkDialog by remember { mutableStateOf(false) }
    var showCustomMenu by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf(false) }
    var sheetEditId by remember { mutableStateOf<String?>(null) }
    var deleteEntry by remember { mutableStateOf<LyricAnimSpec?>(null) }
    var sheetDraft by remember { mutableStateOf(editor) }
    var sheetName by remember { mutableStateOf("") }
    var sheetInitial by remember { mutableStateOf(editor) }
    var sheetInitialName by remember { mutableStateOf("") }
    val sheetDirty = sheetDraft != sheetInitial || sheetName != sheetInitialName

    fun openCustomSheet() {
        sheetDraft = LyricAnimationPresets.getById(animId) ?: LyricAnimationPresets.Default
        sheetName = String.format(defaultNameFormat, userList.size + 1)
        sheetEditId = null
        sheetInitial = sheetDraft
        sheetInitialName = sheetName
        showCustomSheet = true
    }
    fun openEditSheet(entry: LyricAnimSpec) {
        sheetDraft = entry
        sheetName = entry.name
        sheetInitial = entry
        sheetInitialName = entry.name
        sheetEditId = entry.id
        showCustomSheet = true
    }
    fun saveSheet(): Boolean {
        val name = LyricAnimSpecCodec.sanitizeName(sheetName, sheetInitialName)
        if (userList.any { it.name == name && it.id != sheetEditId }) { toast(msgNameTaken); return false }
        val editId = sheetEditId
        val saved = if (editId != null) {
            sheetDraft.clamped().copy(id = editId, name = name).also { updated ->
                persistList(userList.map { if (it.id == editId) updated else it })
            }
        } else {
            if (userList.size >= LyricAnimSpecCodec.MAX_USER_ANIMATIONS) { toast(msgLimit); return false }
            sheetDraft.clamped().copy(id = LyricAnimSpecCodec.newUserId(), name = name).also { created ->
                persistList(userList + created)
            }
        }
        animId = saved.id
        PrefsBridge.putString(RootConstants.KEY_HOOK_ANIM_ID, saved.id)
        customEnabled = false
        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, false)
        sheetDraft = saved; sheetName = saved.name; sheetInitial = saved; sheetInitialName = saved.name
        editor = saved
        applyDraft(saved)
        return true
    }
    fun applySheet() {
        customEnabled = true
        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_CUSTOM_ENABLED, true)
        editor = sheetDraft
        applyDraft(sheetDraft)
        toast(msgApplied)
    }
    fun closeSheet() {
        if (sheetDirty) showUnsaved = true else showCustomSheet = false
    }

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val highlight = rememberSearchHighlightController(
        route = Route.LyricAnimation,
        listState = lazyListState,
        itemIndexForSetting = { id ->
            when (id) {
                "anim_enable" -> 0
                "anim_speed", "anim_style" -> 1
                else -> null
            }
        }
    )
    Scaffold(
        topBar = {
            BlurredBar(backdrop, blurActive) {
                AdaptiveTopAppBar(
                    color = barColor,
                    title = stringResource(id = R.string.title_lyric_anim),
                    scrollBehavior = topAppBarScrollBehavior,
                    isContentScrolled = lazyListState.canScrollBackward,
                    navigationIcon = {
                        AdaptiveIconButton(onClick = { navigator.pop() }) {
                            Icon(
                                imageVector = adaptiveBackIcon(),
                                contentDescription = stringResource(id = R.string.back)
                            )
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(state = snackbarHostState) }
    ) { innerPadding ->
        val contentPadding = pageContentPadding(innerPadding, extraBottom = 0.dp)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            ProvideSearchHighlight(highlight) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .pageScrollModifiers(true, true, topAppBarScrollBehavior),
                contentPadding = contentPadding,
            ) {
                item(key = "anim_controls") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp)
                            .fillMaxWidth()
                    ) {
                        Column {
                            SwitchPreference(
                                modifier = Modifier.searchHighlightTarget("anim_enable"),
                                title = stringResource(id = R.string.title_enable),
                                checked = animEnable,
                                onCheckedChange = { enabled ->
                                    animEnable = enabled
                                    PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, enabled)
                                }
                            )
                        }
                    }
                }
                item(key = "anim_style") {
                    val animSpeedOptions = RootConstants.HOOK_ANIM_SPEED_RATES.map { rate -> stringResource(id = R.string.format_anim_speed, RootConstants.hookAnimSpeedLabel(rate)) }
                    val presetIds = LyricAnimationPresets.ids
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp)
                            .fillMaxWidth()
                    ) {
                        Column {
                            AdaptiveOverlayDropdownPreference(
                                modifier = Modifier.searchHighlightTarget("anim_speed"),
                                title = stringResource(id = R.string.title_anim_speed),
                                items = animSpeedOptions,
                                selectedIndex = RootConstants.HOOK_ANIM_SPEED_RATES.indexOf(animSpeedRate),
                                onSelectedIndexChange = { index ->
                                    RootConstants.HOOK_ANIM_SPEED_RATES.getOrNull(index)?.let { value ->
                                        animSpeedRate = value
                                        PrefsBridge.putInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, value)
                                    }
                                }
                            )
                            AdaptiveOverlayDropdownPreference(
                                modifier = Modifier.searchHighlightTarget("anim_style"),
                                title = stringResource(id = R.string.title_anim_style),
                                items = presetIds.map { presetLabel(it) } + if (geekUi) listOf(stringResource(id = R.string.option_anim_custom)) else emptyList(),
                                selectedIndex = if (geekUi && (customEnabled || userList.any { it.id == animId })) presetIds.size else presetIds.indexOf(animId).coerceAtLeast(0),
                                onSelectedIndexChange = { index ->
                                    if (index == presetIds.size) selectCustom()
                                    else presetIds.getOrNull(index)?.let { selectAnimation(it) }
                                }
                            )
                        }
                    }
                }
                if (geekUi) {
                    item(key = "custom_title") {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            SmallTitle(
                                text = stringResource(id = R.string.title_anim_custom),
                            )
                            Text(
                                text = stringResource(id = if (editingList) R.string.cancel else R.string.action_edit),
                                color = MiuixTheme.colorScheme.primary,
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 28.dp)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { editingList = !editingList }
                            )
                        }
                    }
                    if (userList.isNotEmpty()) item(key = "custom_list") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 10.dp)
                                .fillMaxWidth()
                        ) {
                            Column {
                                userList.forEach { entry ->
                                    BasicComponent(
                                        modifier = Modifier.height(56.dp),
                                        title = entry.name,
                                        onClick = { if (!editingList) selectAnimation(entry.id) },
                                        endActions = {
                                          Box(modifier = Modifier.width(82.dp).height(22.dp), contentAlignment = Alignment.CenterEnd) {
                                            if (editingList) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Box(
                                                        modifier = Modifier.size(22.dp).background(Color(0xFFFFC107), CircleShape)
                                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { openEditSheet(entry) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(imageVector = MiuixIcons.Symbol.Edit.toImageVector(), contentDescription = stringResource(id = R.string.action_edit), tint = Color.White, modifier = Modifier.size(16.dp))
                                                    }
                                                    Box(
                                                        modifier = Modifier.size(22.dp).background(Color(0xFFF44336), CircleShape)
                                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { deleteEntry = entry },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(imageVector = MiuixIcons.Symbol.Delete.toImageVector(), contentDescription = stringResource(id = R.string.action_delete), tint = Color.White, modifier = Modifier.size(16.dp))
                                                    }
                                                    Box(
                                                        modifier = Modifier.size(22.dp).background(Color(0xFF2196F3), CircleShape)
                                                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                                    type = "text/plain"
                                                                    putExtra(Intent.EXTRA_TEXT, LyricAnimSpecCodec.encodeExport(listOf(entry)))
                                                                }
                                                                context.startActivity(Intent.createChooser(shareIntent, null))
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(imageVector = MiuixIcons.Symbol.Share.toImageVector(), contentDescription = stringResource(id = R.string.action_share), tint = Color.White, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            } else {
                                                RadioButton(selected = animId == entry.id, onClick = null)
                                            }
                                          }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    item(key = "custom_button") {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)
                        ) {
                            BasicComponent(
                                title = stringResource(id = R.string.action_add_custom_anim),
                                titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.primary),
                                onClick = { showCustomMenu = true }
                            )
                        }
                    }
                }
            }
            }
        }
    }


    val sheetScrollState = rememberScrollState()
    BackHandler(enabled = showCustomSheet && sheetDirty) { showUnsaved = true }
    val sheetPagerState = rememberPagerState(pageCount = { 2 })
    val sheetNavPagerState = rememberNavPagerState(sheetPagerState)
    AdaptiveBottomSheet(
        show = showCustomSheet,
        scrollOffset = { sheetScrollState.value.toFloat() },
        insideMargin = DpSize(0.dp, 0.dp),
        defaultWindowInsetsPadding = false,
        allowDismiss = !sheetDirty,
        title = stringResource(id = R.string.title_anim_custom),
        onDismissRequest = { closeSheet() },
        startAction = {
            AdaptiveBottomSheetIconButton(
                symbol = MiuixIcons.Symbol.Close,
                contentDescription = stringResource(id = R.string.cancel),
                onClick = { closeSheet() },
                modifier = Modifier.padding(start = 12.dp)
            )
        },
        endAction = {
            AdaptiveBottomSheetIconButton(
                symbol = MiuixIcons.Symbol.Ok,
                contentDescription = stringResource(id = R.string.confirm),
                onClick = { if (sheetDirty) showOkDialog = true else showCustomSheet = false },
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(sheetScrollState)
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                colors = adaptiveBottomSheetCardColors()
            ) {
                ArrowPreference(
                    title = stringResource(id = R.string.title_anim_name),
                    endActions = {
                        Text(
                            text = sheetName,
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    },
                    onClick = { showSheetName = true }
                )
            }
            AdaptiveTabRow(
                tabs = listOf(
                    stringResource(id = R.string.title_anim_phase_out),
                    stringResource(id = R.string.title_anim_phase_in)
                ),
                selectedTabIndex = sheetNavPagerState.selectedIndex,
                onTabSelected = { sheetNavPagerState.animateToPage(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
            HorizontalPager(
                state = sheetPagerState,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = adaptiveBottomSheetCardColors()
                ) {
                    if (page == 0) {
                        AnimPhaseEditor(sheetDraft.out) { sheetDraft = sheetDraft.copy(out = it) }
                    } else {
                        AnimPhaseEditor(sheetDraft.into) { sheetDraft = sheetDraft.copy(into = it) }
                    }
                }
            }
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_save),
                onClick = { if (saveSheet()) showCustomSheet = false },
                enabled = sheetDirty,
                role = AdaptiveDialogButtonRole.Primary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
        }
    }
    TextInputDialog(
        show = showSheetName,
        title = stringResource(id = R.string.title_anim_name),
        label = "",
        initialValue = sheetName,
        onDismiss = { showSheetName = false },
        onConfirm = { sheetName = it }
    )
    AdaptiveDialog(
        show = showUnsaved,
        title = stringResource(id = R.string.dialog_anim_unsaved_title),
        summary = stringResource(id = R.string.dialog_anim_unsaved_summary),
        onDismissRequest = { showUnsaved = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(
                    id = if (sheetEditId != null) R.string.action_save_changes else R.string.action_save_as_new_anim
                ),
                onClick = {
                    if (saveSheet()) {
                        showUnsaved = false
                        showCustomSheet = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_apply_params_only),
                onClick = { applySheet(); showUnsaved = false; showCustomSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_discard_changes),
                onClick = { showUnsaved = false; showCustomSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }


    AdaptiveDialog(
        show = deleteEntry != null,
        title = stringResource(id = R.string.dialog_anim_delete_title),
        summary = stringResource(id = R.string.dialog_anim_delete_summary, deleteEntry?.name.orEmpty()),
        onDismissRequest = { deleteEntry = null }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                text = stringResource(id = R.string.cancel),
                onClick = { deleteEntry = null },
                modifier = Modifier.weight(1f)
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_delete),
                contentColor = MiuixTheme.colorScheme.error,
                onClick = {
                    deleteEntry?.let { entry ->
                        val nextList = userList.filter { it.id != entry.id }
                        persistList(nextList)
                        if (nextList.isEmpty()) editingList = false
                        if (animId == entry.id) selectAnimation(LyricAnimationPresets.Default.id)
                    }
                    deleteEntry = null
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
    AdaptiveDialog(
        show = showOkDialog,
        title = stringResource(id = R.string.dialog_anim_unsaved_title),
        onDismissRequest = { showOkDialog = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(id = if (sheetEditId != null) R.string.action_save_changes else R.string.action_save_as_new_anim),
                onClick = { if (saveSheet()) { showOkDialog = false; showCustomSheet = false } },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_apply_params_only),
                onClick = { applySheet(); showOkDialog = false; showCustomSheet = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    AdaptiveDialog(
        show = showCustomMenu,
        title = stringResource(id = R.string.title_anim_custom),
        onDismissRequest = { showCustomMenu = false }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_import_anim_clipboard),
                onClick = {
                    showCustomMenu = false
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
                    val imported = LyricAnimSpecCodec.decodeImport(text)
                    if (imported.isEmpty()) toast(msgImportEmpty) else {
                        val room = LyricAnimSpecCodec.MAX_USER_ANIMATIONS - userList.size
                        val takenNames = userList.mapTo(mutableSetOf()) { it.name }
                        val accepted = imported.take(room.coerceAtLeast(0)).map { spec ->
                            val uniqueName = generateUniqueAnimName(spec.name, takenNames)
                            takenNames += uniqueName
                            spec.copy(name = uniqueName)
                        }
                        if (accepted.isEmpty()) toast(msgLimit) else {
                            persistList(userList + accepted)
                            toast(context.getString(if (accepted.size < imported.size) R.string.toast_anim_import_partial else R.string.toast_anim_import_ok, accepted.size))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                text = stringResource(id = R.string.action_export_anim_clipboard),
                onClick = {
                    showCustomMenu = false
                    if (userList.isEmpty()) toast(msgImportEmpty) else copyToClipboard(LyricAnimSpecCodec.encodeExport(userList))
                },
                modifier = Modifier.fillMaxWidth()
            )
            AdaptiveDialogButton(
                role = AdaptiveDialogButtonRole.Primary,
                text = stringResource(id = R.string.action_add_custom_anim),
                onClick = { showCustomMenu = false; openCustomSheet() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun generateUniqueAnimName(baseName: String, takenNames: Set<String>): String {
    val cleanBase = LyricAnimSpecCodec.sanitizeName(baseName, baseName)
    if (cleanBase !in takenNames) return cleanBase
    var index = 2
    while (true) {
        val suffix = " ($index)"
        val maxBaseLen = (LyricAnimSpecCodec.MAX_NAME_LENGTH - suffix.length).coerceAtLeast(1)
        val candidate = cleanBase.take(maxBaseLen) + suffix
        if (candidate !in takenNames) return candidate
        index++
    }
}

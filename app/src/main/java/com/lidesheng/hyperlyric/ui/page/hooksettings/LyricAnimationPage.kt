package com.lidesheng.hyperlyric.ui.page.hooksettings

import com.lidesheng.hyperlyric.ui.utils.pageContentPadding
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.PrefsBridge
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.UIConstants
import com.lidesheng.hyperlyric.lyric.view.yoyo.YoYoPresets
import com.lidesheng.hyperlyric.ui.navigation.LocalNavigator
import com.lidesheng.hyperlyric.ui.utils.BlurredBar
import com.lidesheng.hyperlyric.ui.utils.pageScrollModifiers
import com.lidesheng.hyperlyric.ui.utils.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import com.lidesheng.hyperlyric.ui.utils.AdaptiveIconButton
import com.lidesheng.hyperlyric.ui.utils.adaptiveBackIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import com.lidesheng.hyperlyric.ui.utils.AdaptiveTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.lidesheng.hyperlyric.ui.utils.AdaptiveOverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val animLabelResMap = mapOf(
    "default" to R.string.option_anim_default,
    "fade_out_fade_in" to R.string.option_anim_fade,
    "fade_out_up_fade_in_up" to R.string.option_anim_fade_up,
    "fade_out_down_fade_in_down" to R.string.option_anim_fade_down,
    "fade_out_left_fade_in_right" to R.string.option_anim_fade_left_right,
    "fade_out_left_fade_in_up" to R.string.option_anim_fade_left_up,
    "fade_out_left_zoom_in" to R.string.option_anim_fade_left_zoom,
    "fade_out_left_landing" to R.string.option_anim_fade_left_landing,
    "fade_out_right_fade_in_left" to R.string.option_anim_fade_right_left,
    "fade_out_right_fade_in_up" to R.string.option_anim_fade_right_up,
    "fade_out_right_zoom_in" to R.string.option_anim_fade_right_zoom,
    "fade_out_right_landing" to R.string.option_anim_fade_right_landing_focus,
    "fade_out_left_zoom_in_right" to R.string.option_anim_fade_left_zoom_right,
    "fade_out_right_zoom_in_left" to R.string.option_anim_fade_right_zoom_left,
    "slide_out_left_slide_in_right" to R.string.option_anim_slide_left_right,
    "slide_out_left_fade_in_up" to R.string.option_anim_slide_left_up,
    "slide_out_left_zoom_in" to R.string.option_anim_slide_left_zoom,
    "slide_out_left_landing" to R.string.option_anim_slide_left_landing,
    "slide_out_right_slide_in_left" to R.string.option_anim_slide_right_left,
    "slide_out_right_fade_in_up" to R.string.option_anim_slide_right_up,
    "slide_out_right_zoom_in" to R.string.option_anim_slide_right_zoom,
    "slide_out_right_landing" to R.string.option_anim_slide_right_landing,
    "flip_out_x_flip_in_x" to R.string.option_anim_flip_x,
    "flip_out_y_flip_in_y" to R.string.option_anim_flip_y,
    "rotate_out_rotate_in" to R.string.option_anim_rotate,
    "zoom_out_zoom_in" to R.string.option_anim_zoom,
)

@Composable
fun LyricAnimationPage() {
    LocalContext.current
    val navigator = LocalNavigator.current

    val backdrop = rememberBlurBackdrop()
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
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
        }
    ) { innerPadding ->
        val top = innerPadding.calculateTopPadding()
        val bottom = innerPadding.calculateBottomPadding()
        val contentPadding = pageContentPadding(innerPadding, extraBottom = 0.dp)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.pageScrollModifiers(true, true, topAppBarScrollBehavior),
                contentPadding = contentPadding,
            ) {
                animationPageSections()
            }
        }
    }
}

private fun LazyListScope.animationPageSections() {
    item(key = "anim_controls") {
        val context = LocalContext.current
        val prefs =
            remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }

        var animEnable by remember {
            mutableStateOf(
                prefs.getBoolean(
                    RootConstants.KEY_HOOK_ANIM_ENABLE,
                    RootConstants.DEFAULT_HOOK_ANIM_ENABLE
                )
            )
        }
        var animSpeedRate by remember {
            mutableIntStateOf(
                RootConstants.normalizeHookAnimSpeedRate(
                    prefs.getInt(
                        RootConstants.KEY_HOOK_ANIM_SPEED_RATE,
                        RootConstants.DEFAULT_HOOK_ANIM_SPEED_RATE
                    )
                )
            )
        }
        val animSpeedOptions = RootConstants.HOOK_ANIM_SPEED_RATES.map { rate ->
            stringResource(
                id = R.string.format_anim_speed,
                RootConstants.hookAnimSpeedLabel(rate)
            )
        }

        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                SwitchPreference(
                    title = stringResource(id = R.string.title_enable),
                    checked = animEnable,
                    onCheckedChange = { enabled ->
                        animEnable = enabled
                        prefs.edit {
                            putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, enabled)
                        }
                        PrefsBridge.putBoolean(RootConstants.KEY_HOOK_ANIM_ENABLE, enabled)
                    }
                )
                AdaptiveOverlayDropdownPreference(
                    title = stringResource(id = R.string.title_anim_speed),
                    items = animSpeedOptions,
                    selectedIndex = RootConstants.HOOK_ANIM_SPEED_RATES.indexOf(animSpeedRate),
                    onSelectedIndexChange = { index ->
                        RootConstants.HOOK_ANIM_SPEED_RATES.getOrNull(index)?.let { value ->
                            animSpeedRate = value
                            prefs.edit {
                                putInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, value)
                            }
                            PrefsBridge.putInt(RootConstants.KEY_HOOK_ANIM_SPEED_RATE, value)
                        }
                    }
                )
            }
        }
    }
    item(key = "animation_options") {
        val context = LocalContext.current
        val prefs =
            remember { context.getSharedPreferences(UIConstants.PREF_NAME, Context.MODE_PRIVATE) }

        var animId by remember {
            mutableStateOf(
                prefs.getString(
                    RootConstants.KEY_HOOK_ANIM_ID,
                    RootConstants.DEFAULT_HOOK_ANIM_ID
                ) ?: RootConstants.DEFAULT_HOOK_ANIM_ID
            )
        }

        val saveAnimId = remember {
            { value: String ->
                prefs.edit {
                    putString(RootConstants.KEY_HOOK_ANIM_ID, value)
                }
                PrefsBridge.putString(RootConstants.KEY_HOOK_ANIM_ID, value)
            }
        }

        Card(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
        ) {
            Column {
                YoYoPresets.registry.keys.forEach { key ->
                    val labelRes = animLabelResMap[key]
                    val label = if (labelRes != null) stringResource(id = labelRes) else key
                    RadioButtonPreference(
                        title = label,
                        selected = animId == key,
                        onClick = {
                            animId = key
                            saveAnimId(key)
                        },
                        radioButtonLocation = RadioButtonLocation.End
                    )
                }
            }
        }
    }
}


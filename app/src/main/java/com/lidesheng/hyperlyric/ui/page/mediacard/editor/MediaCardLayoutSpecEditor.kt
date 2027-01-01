// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.media.layout.elementPosition
import com.lidesheng.hyperlyric.common.media.layout.elementSize
import com.lidesheng.hyperlyric.common.media.layout.isTextElement
import com.lidesheng.hyperlyric.common.media.layout.supportsTintColor
import com.lidesheng.hyperlyric.common.media.layout.elementAlpha
import com.lidesheng.hyperlyric.common.media.layout.setElementAlpha
import com.lidesheng.hyperlyric.common.media.layout.textSpecOf
import com.lidesheng.hyperlyric.common.media.layout.withTextSpec
import com.lidesheng.hyperlyric.common.media.layout.elementTintColor
import com.lidesheng.hyperlyric.common.media.layout.setElementTintColor
import com.lidesheng.hyperlyric.common.media.layout.setElementSize
import com.lidesheng.hyperlyric.common.media.layout.scaleElementProportionally
import com.lidesheng.hyperlyric.common.media.layout.MediaBoxSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaButtonSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.layout.MediaLayoutElement
import com.lidesheng.hyperlyric.common.media.layout.MediaTextAlign
import com.lidesheng.hyperlyric.common.media.layout.MediaTextSpec
import com.lidesheng.hyperlyric.ui.component.AdaptiveOverlayDropdownPreference
import com.lidesheng.hyperlyric.ui.component.AdaptiveTabRow
import com.lidesheng.hyperlyric.ui.component.adaptiveFloatingSurface
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialog
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveDialogButton
import com.lidesheng.hyperlyric.ui.component.dialog.AdaptiveTextField
import com.lidesheng.hyperlyric.ui.component.dialog.DecimalInputTransformation
import com.lidesheng.hyperlyric.ui.component.dialog.DialogActionButtons
import com.lidesheng.hyperlyric.ui.component.dialog.FloatInputDialog
import com.lidesheng.hyperlyric.ui.component.dialog.HexColorInputTransformation
import com.lidesheng.hyperlyric.ui.component.dialog.dialogContentToButtonSpacing
import com.lidesheng.hyperlyric.ui.component.dialog.formatHexArgb
import com.lidesheng.hyperlyric.ui.component.dialog.parseHexColor
import com.lidesheng.hyperlyric.ui.component.dialog.rememberDialogInputFocusModifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.HsvAlphaSlider
import top.yukonga.miuix.kmp.basic.HsvHueSlider
import top.yukonga.miuix.kmp.basic.HsvSaturationSlider
import top.yukonga.miuix.kmp.basic.HsvValueSlider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.color.api.toHsv
import top.yukonga.miuix.kmp.color.space.Hsv
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.NextSmall
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal fun formatSpecNumber(value: Float): String =
    String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.').ifEmpty { "0" }

private val ALIGN_ORDER = listOf(
    MediaTextAlign.START,
    MediaTextAlign.CENTER,
    MediaTextAlign.END,
)

internal enum class TactilePadTarget {
    POSITION,
    SIZE,
    COLOR,
    CUSTOMIZE,
}

internal class SpecFloatInputRequest(
    val title: String,
    val summary: String,
    val value: Float,
    val min: Float,
    val max: Float,
    val unit: String,
    val apply: (Float) -> Unit,
)

internal class SpecPairInputRequest(
    val title: String,
    val labelFirst: String,
    val labelSecond: String,
    val first: Float,
    val second: Float,
    val minFirst: Float,
    val maxFirst: Float,
    val minSecond: Float,
    val maxSecond: Float,
    val apply: (Float, Float) -> Unit,
)

internal class SpecHexColorInputRequest(
    val title: String,
    val initialColor: Int?,
    val includeAlpha: Boolean,
    val apply: (Int?) -> Unit,
)


@Composable
internal fun mediaLayoutElementFullTitle(element: MediaLayoutElement): String = stringResource(
    when (element) {
        MediaLayoutElement.CANVAS -> R.string.section_media_spec_canvas
        MediaLayoutElement.ALBUM_ART -> R.string.section_media_spec_cover
        MediaLayoutElement.TITLE -> R.string.section_media_spec_title
        MediaLayoutElement.ARTIST -> R.string.section_media_spec_artist
        MediaLayoutElement.PROGRESS_BAR -> R.string.section_media_spec_progress
        MediaLayoutElement.ELAPSED_TIME -> R.string.section_media_spec_elapsed_time
        MediaLayoutElement.TOTAL_TIME -> R.string.section_media_spec_total_time
        MediaLayoutElement.ACTION_0 -> R.string.section_media_spec_action0
        MediaLayoutElement.ACTION_1 -> R.string.section_media_spec_action1
        MediaLayoutElement.ACTION_2 -> R.string.section_media_spec_action2
        MediaLayoutElement.ACTION_3 -> R.string.section_media_spec_action3
        MediaLayoutElement.ACTION_4 -> R.string.section_media_spec_action4
        MediaLayoutElement.SEAMLESS -> R.string.label_media_device_switch
        MediaLayoutElement.APP_NAME -> R.string.section_media_spec_app_name
        MediaLayoutElement.APP_ICON -> R.string.section_media_spec_app_icon
        MediaLayoutElement.MUSIC_WAVE -> R.string.section_media_spec_music_wave
    }
)

@Composable
private fun alignLabel(align: MediaTextAlign): String = stringResource(
    when (align) {
        MediaTextAlign.START -> R.string.option_media_spec_align_start
        MediaTextAlign.CENTER -> R.string.option_media_spec_align_center
        MediaTextAlign.END -> R.string.option_media_spec_align_end
    }
)

private val DOCK_EXPANDED_CONTENT_HEIGHT = 280.dp

/**
 * 一体式底部悬浮工具栏与展开属性面板：
 * - 收起态：高 48dp 的圆角悬浮工具栏；
 * - 展开态：面板从底栏上方以固定高度向上长高（无标题栏、无关闭按钮、无顶部横条与下拉手势），原底栏固定在最底部位置不变；
 * - 顶部无额外留白，内容滚动时贴合顶部圆角自然裁切遮挡；
 * - 拦截空白处点击避免穿透至底层画布。
 */
@Composable
internal fun FloatingEditorDock(
    expanded: Boolean,
    elements: List<MediaLayoutElement>,
    spec: MediaCardLayoutSpec,
    target: TactilePadTarget,
    isCircleCover: Boolean = false,
    initialPreviewDarkBg: Boolean = true,
    onPreviewDarkBgChange: (Boolean?) -> Unit = {},
    onRequestImportFont: (MediaLayoutElement) -> Unit = {},
    onSpecChange: (MediaCardLayoutSpec) -> Unit,
    onSpecPreviewChange: (MediaCardLayoutSpec) -> Unit,
    onSpecCommit: () -> Unit,
    onDeltaPos: (dx: Float, dy: Float) -> Unit,
    onSnapPos: () -> Unit,
    onCenterH: () -> Unit,
    onCenterV: () -> Unit,
    onStatusClick: () -> Unit,
    onRequestFloatInput: (SpecFloatInputRequest) -> Unit,
    onRequestHexColorInput: (SpecHexColorInputRequest) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    bottomBar: @Composable () -> Unit,
) {
    val primaryElement = elements.firstOrNull()
    val isExpanded = expanded && primaryElement != null

    LaunchedEffect(isExpanded, target) {
        if (!isExpanded || target != TactilePadTarget.COLOR) {
            onPreviewDarkBgChange(null)
        }
    }
    DisposableEffect(Unit) {
        onDispose { onPreviewDarkBgChange(null) }
    }

    // 退出动画期间保留最后一次有效选区，防止缩回动画帧闪烁成空白
    var retainedElements by remember { mutableStateOf(elements) }
    var retainedTarget by remember { mutableStateOf(target) }
    if (isExpanded) {
        retainedElements = elements
        retainedTarget = target
    }
    val renderElements = if (isExpanded) elements else retainedElements
    val renderPrimary = renderElements.firstOrNull()
    val renderTarget = if (isExpanded) target else retainedTarget
    val isMulti = renderElements.size > 1
    val baseTitle = when {
        renderPrimary == null -> ""
        isMulti -> stringResource(R.string.format_media_multi_selected, renderElements.size)
        else -> mediaLayoutElementFullTitle(renderPrimary)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .adaptiveFloatingSurface(
                cornerRadius = 24.dp,
                backdrop = backdrop,
                shadowElevation = 8.dp,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(
                expandFrom = Alignment.Bottom,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) + fadeIn(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
            ),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Bottom,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) + fadeOut(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
            ),
        ) {
            if (renderPrimary != null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(DOCK_EXPANDED_CONTENT_HEIGHT)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .clipToBounds(),
                        contentAlignment = Alignment.Center,
                    ) {
                    val pos = spec.elementPosition(renderPrimary) ?: (0f to 0f)
                    when (renderTarget) {
                        TactilePadTarget.POSITION -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TinyCenterButton(horizontal = true, onClick = onCenterH)

                                CircularDPadControl(
                                    isMulti = isMulti,
                                    selectedCount = renderElements.size,
                                    posX = pos.first,
                                    posY = pos.second,
                                    onDelta = onDeltaPos,
                                    onSnap = onSnapPos,
                                    onCenterClick = onStatusClick,
                                )

                                TinyCenterButton(horizontal = false, onClick = onCenterV)
                            }
                        }

                        TactilePadTarget.SIZE -> {
                            SizeInspectorContent(
                                elements = renderElements,
                                primaryElement = renderPrimary,
                                spec = spec,
                                onSpecChange = onSpecChange,
                                onSpecPreviewChange = onSpecPreviewChange,
                                onSpecCommit = onSpecCommit,
                                onRequestFloatInput = onRequestFloatInput,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        TactilePadTarget.COLOR -> {
                            ColorInspectorContent(
                                elements = renderElements,
                                primaryElement = renderPrimary,
                                spec = spec,
                                headerTitle = baseTitle,
                                initialPreviewDarkBg = initialPreviewDarkBg,
                                onPreviewDarkBgChange = onPreviewDarkBgChange,
                                onSpecChange = onSpecChange,
                                onSpecPreviewChange = onSpecPreviewChange,
                                onSpecCommit = onSpecCommit,
                                onRequestFloatInput = onRequestFloatInput,
                                onRequestHexColorInput = onRequestHexColorInput,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        TactilePadTarget.CUSTOMIZE -> {
                            CustomizeInspectorContent(
                                elements = renderElements,
                                primaryElement = renderPrimary,
                                spec = spec,
                                isCircleCover = isCircleCover,
                                onRequestImportFont = onRequestImportFont,
                                onSpecChange = onSpecChange,
                                onSpecPreviewChange = onSpecPreviewChange,
                                onSpecCommit = onSpecCommit,
                                onRequestFloatInput = onRequestFloatInput,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    )
                }
            }
        }

        // 原底栏固定在悬浮容器最底部，展开/收起/切换面板时位置保持稳定
        bottomBar()
    }
}

/**
 * 「尺寸」面板：集中排布通用的宽度、高度以及内部内容缩放；
 * 滑块松手提交一次撤销，点击右侧数值可弹窗精确输入。
 */
@Composable
private fun SizeInspectorContent(
    elements: List<MediaLayoutElement>,
    primaryElement: MediaLayoutElement,
    spec: MediaCardLayoutSpec,
    onSpecChange: (MediaCardLayoutSpec) -> Unit,
    onSpecPreviewChange: (MediaCardLayoutSpec) -> Unit,
    onSpecCommit: () -> Unit,
    onRequestFloatInput: (SpecFloatInputRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMulti = elements.size > 1
    val primaryTextSpec = spec.textSpecOf(primaryElement)
    val isText = primaryTextSpec != null
    val sz = spec.elementSize(primaryElement) ?: (40f to 40f)
    val wMin = if (isText) MediaTextSpec.Limits.WIDTH_MIN else MediaBoxSpec.Limits.SIZE_MIN
    val wMax = if (isText) MediaTextSpec.Limits.WIDTH_MAX else MediaBoxSpec.Limits.WIDTH_MAX
    val hMin = if (isText) 0f else MediaBoxSpec.Limits.SIZE_MIN
    val hMax = if (isText) MediaTextSpec.Limits.HEIGHT_MAX else MediaBoxSpec.Limits.HEIGHT_MAX
    val elementTitle = if (isMulti) {
        stringResource(R.string.format_media_multi_selected, elements.size)
    } else {
        mediaLayoutElementFullTitle(primaryElement)
    }
    val widthLabel = stringResource(R.string.label_media_pad_size_w)
    val heightLabel = stringResource(R.string.label_media_pad_size_h)
    val autoLabel = stringResource(R.string.label_media_size_auto)
    val buttonSpec: MediaButtonSpec? = if (isMulti) {
        null
    } else {
        when (primaryElement) {
            MediaLayoutElement.ACTION_0 -> spec.action0
            MediaLayoutElement.ACTION_1 -> spec.action1
            MediaLayoutElement.ACTION_2 -> spec.action2
            MediaLayoutElement.ACTION_3 -> spec.action3
            MediaLayoutElement.ACTION_4 -> spec.action4
            MediaLayoutElement.SEAMLESS -> spec.seamless
            else -> null
        }
    }
    var lockRatio by remember(primaryElement, isMulti) { mutableStateOf(false) }

    fun applySingleWidthScaled(baseSpec: MediaCardLayoutSpec, el: MediaLayoutElement, nextW: Float): MediaCardLayoutSpec {
        val elText = baseSpec.textSpecOf(el)
        val elSz = baseSpec.elementSize(el) ?: return baseSpec
        return if (lockRatio) {
            if (elText != null) {
                val baseW = elText.width.coerceAtLeast(1f)
                val ratio = nextW / baseW
                val nextH = if (elText.height > 0f) {
                    (elText.height * ratio).coerceIn(MediaTextSpec.Limits.HEIGHT_MIN, MediaTextSpec.Limits.HEIGHT_MAX)
                } else {
                    0f
                }
                val nextFont = (elText.fontSize * ratio).coerceIn(MediaTextSpec.Limits.FONT_MIN, MediaTextSpec.Limits.FONT_MAX)
                baseSpec.withTextSpec(el, elText.copy(width = nextW, height = nextH, fontSize = nextFont))
            } else {
                val ratio = elSz.second / elSz.first.coerceAtLeast(1f)
                val delta = if (elSz.first >= elSz.second) {
                    nextW - elSz.first
                } else {
                    (nextW * ratio) - elSz.second
                }
                baseSpec.scaleElementProportionally(el, delta)
            }
        } else {
            if (elText != null) {
                baseSpec.withTextSpec(el, elText.copy(width = nextW))
            } else {
                baseSpec.setElementSize(el, nextW, elSz.second)
            }
        }
    }

    fun applySingleHeightScaled(baseSpec: MediaCardLayoutSpec, el: MediaLayoutElement, nextH: Float): MediaCardLayoutSpec {
        val elText = baseSpec.textSpecOf(el)
        val elSz = baseSpec.elementSize(el) ?: return baseSpec
        return if (elText != null) {
            val cleanH = if (nextH < MediaTextSpec.Limits.HEIGHT_MIN) 0f else nextH
            if (lockRatio && cleanH > 0f) {
                val baseH = elText.effectiveHeight().coerceAtLeast(1f)
                val ratio = cleanH / baseH
                val nextW = (elText.width * ratio).coerceIn(MediaTextSpec.Limits.WIDTH_MIN, MediaTextSpec.Limits.WIDTH_MAX)
                baseSpec.withTextSpec(el, elText.copy(width = nextW, height = cleanH))
            } else {
                baseSpec.withTextSpec(el, elText.copy(height = cleanH))
            }
        } else if (lockRatio) {
            val ratio = elSz.first / elSz.second.coerceAtLeast(1f)
            val delta = if (elSz.second >= elSz.first) {
                nextH - elSz.second
            } else {
                (nextH * ratio) - elSz.first
            }
            baseSpec.scaleElementProportionally(el, delta)
        } else {
            baseSpec.setElementSize(el, elSz.first, nextH)
        }
    }

    fun applyWidthScaled(nextW: Float, preview: Boolean) {
        val targets = if (isMulti) elements else listOf(primaryElement)
        var updated = spec
        targets.forEach { el -> updated = applySingleWidthScaled(updated, el, nextW) }
        if (preview) onSpecPreviewChange(updated) else onSpecChange(updated)
    }

    fun applyHeightScaled(nextH: Float, preview: Boolean) {
        val targets = if (isMulti) elements else listOf(primaryElement)
        var updated = spec
        targets.forEach { el -> updated = applySingleHeightScaled(updated, el, nextH) }
        if (preview) onSpecPreviewChange(updated) else onSpecChange(updated)
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState()),
    ) {
        SwitchPreference(
            title = stringResource(R.string.label_media_size_lock_ratio),
            checked = lockRatio,
            onCheckedChange = { lockRatio = it },
        )
        MiuixLabeledSliderRow(
                    label = widthLabel,
                    valueText = "${formatSpecNumber(sz.first)}u",
                    value = sz.first.coerceIn(wMin, wMax),
                    valueRange = wMin..wMax,
                    onValueChange = { nextW ->
                        val snapped = (nextW * 2f).roundToInt() / 2f
                        applyWidthScaled(snapped, preview = true)
                    },
                    onValueChangeFinished = onSpecCommit,
                    onValueClick = {
                        onRequestFloatInput(
                            SpecFloatInputRequest(
                                title = "$elementTitle · $widthLabel",
                                summary = "",
                                value = sz.first,
                                min = wMin,
                                max = wMax,
                                unit = "u",
                                apply = { nextW -> applyWidthScaled(nextW, preview = false) },
                            )
                        )
                    },
                )
                val rawHeight = if (primaryTextSpec != null) primaryTextSpec.height else sz.second
                val heightText = if (isText && rawHeight <= 0f) autoLabel else "${formatSpecNumber(rawHeight)}u"
                MiuixLabeledSliderRow(
                    label = heightLabel,
                    valueText = heightText,
                    value = rawHeight.coerceIn(hMin, hMax),
                    valueRange = hMin..hMax,
                    onValueChange = { nextH ->
                        val snapped = if (isText && nextH < MediaTextSpec.Limits.HEIGHT_MIN) {
                            0f
                        } else {
                            (nextH * 2f).roundToInt() / 2f
                        }
                        applyHeightScaled(snapped, preview = true)
                    },
                    onValueChangeFinished = onSpecCommit,
                    onValueClick = {
                        onRequestFloatInput(
                            SpecFloatInputRequest(
                                title = "$elementTitle · $heightLabel",
                                summary = if (isText) "0 = $autoLabel" else "",
                                value = rawHeight,
                                min = hMin,
                                max = hMax,
                                unit = "u",
                                apply = { nextH -> applyHeightScaled(nextH, preview = false) },
                            )
                        )
                    },
                )
                if (!isMulti) when (primaryElement) {
                    MediaLayoutElement.ALBUM_ART -> {
                        val contentLabel = stringResource(R.string.label_media_pad_size_content)
                        MiuixLabeledSliderRow(
                            label = contentLabel,
                            valueText = "${formatSpecNumber(spec.albumArt.contentScale)}×",
                            value = spec.albumArt.contentScale.coerceIn(
                                MediaBoxSpec.Limits.CONTENT_SCALE_MIN,
                                MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                            ),
                            valueRange = MediaBoxSpec.Limits.CONTENT_SCALE_MIN..MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                            onValueChange = { nextCs ->
                                val snapped = (nextCs * 20f).roundToInt() / 20f
                                onSpecPreviewChange(spec.copy(albumArt = spec.albumArt.copy(contentScale = snapped).clamped()))
                            },
                            onValueChangeFinished = onSpecCommit,
                            onValueClick = {
                                onRequestFloatInput(
                                    SpecFloatInputRequest(
                                        title = "$elementTitle · $contentLabel",
                                        summary = "",
                                        value = spec.albumArt.contentScale,
                                        min = MediaBoxSpec.Limits.CONTENT_SCALE_MIN,
                                        max = MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                                        unit = "×",
                                        apply = { nextCs ->
                                            onSpecChange(spec.copy(albumArt = spec.albumArt.copy(contentScale = nextCs).clamped()))
                                        },
                                    )
                                )
                            },
                        )
                    }

                    MediaLayoutElement.PROGRESS_BAR -> {
                        val trackWLabel = stringResource(R.string.label_media_pad_size_track_width)
                        val trackHLabel = stringResource(R.string.label_media_pad_size_track_height)
                        val autoLabel = stringResource(R.string.label_media_size_auto)
                        val canAdjustTrackW = spec.progressBar.width > MediaBoxSpec.Limits.TRACK_WIDTH_MIN + 0.5f
                        val maxTrackW = spec.progressBar.width.coerceAtLeast(MediaBoxSpec.Limits.TRACK_WIDTH_MIN + 1f)
                        val curTrackW = if (canAdjustTrackW) spec.progressBar.trackWidth.coerceIn(0f, maxTrackW) else 0f
                        val curTrackH = spec.progressBar.effectiveTrackHeight()
                        MiuixLabeledSliderRow(
                            label = trackWLabel,
                            valueText = if (curTrackW <= 0f) autoLabel else "${formatSpecNumber(curTrackW)}u",
                            value = if (curTrackW <= 0f) maxTrackW else curTrackW,
                            valueRange = MediaBoxSpec.Limits.TRACK_WIDTH_MIN..maxTrackW,
                            enabled = canAdjustTrackW,
                            onValueChange = { nextW ->
                                val snapped = (nextW * 2f).roundToInt() / 2f
                                val resolved = if (abs(snapped - maxTrackW) < 0.6f) 0f else snapped
                                onSpecPreviewChange(spec.copy(progressBar = spec.progressBar.copy(trackWidth = resolved).clamped()))
                            },
                            onValueChangeFinished = onSpecCommit,
                            onValueClick = {
                                onRequestFloatInput(
                                    SpecFloatInputRequest(
                                        title = "$elementTitle · $trackWLabel",
                                        summary = "",
                                        value = if (curTrackW <= 0f) maxTrackW else curTrackW,
                                        min = 0f,
                                        max = maxTrackW,
                                        unit = "u",
                                        apply = { nextW ->
                                            val resolved = if (nextW <= 0f || nextW >= maxTrackW - 0.5f) 0f else nextW
                                            onSpecChange(spec.copy(progressBar = spec.progressBar.copy(trackWidth = resolved).clamped()))
                                        },
                                    )
                                )
                            },
                        )
                        MiuixLabeledSliderRow(
                            label = trackHLabel,
                            valueText = "${formatSpecNumber(curTrackH)}u",
                            value = curTrackH.coerceIn(
                                MediaBoxSpec.Limits.TRACK_HEIGHT_MIN,
                                MediaBoxSpec.Limits.TRACK_HEIGHT_MAX,
                            ),
                            valueRange = MediaBoxSpec.Limits.TRACK_HEIGHT_MIN..MediaBoxSpec.Limits.TRACK_HEIGHT_MAX,
                            onValueChange = { nextH ->
                                val snapped = (nextH * 2f).roundToInt() / 2f
                                onSpecPreviewChange(spec.copy(progressBar = spec.progressBar.copy(trackHeight = snapped).clamped()))
                            },
                            onValueChangeFinished = onSpecCommit,
                            onValueClick = {
                                onRequestFloatInput(
                                    SpecFloatInputRequest(
                                        title = "$elementTitle · $trackHLabel",
                                        summary = "",
                                        value = curTrackH,
                                        min = MediaBoxSpec.Limits.TRACK_HEIGHT_MIN,
                                        max = MediaBoxSpec.Limits.TRACK_HEIGHT_MAX,
                                        unit = "u",
                                        apply = { nextH ->
                                            onSpecChange(spec.copy(progressBar = spec.progressBar.copy(trackHeight = nextH).clamped()))
                                        },
                                    )
                                )
                            },
                        )
                    }

                    MediaLayoutElement.APP_ICON,
                    MediaLayoutElement.MUSIC_WAVE -> {
                        val boxSpec = if (primaryElement == MediaLayoutElement.APP_ICON) spec.appIcon else spec.musicWave
                        val contentLabel = stringResource(R.string.label_media_pad_size_content)
                        fun updateBoxScale(scale: Float): MediaCardLayoutSpec {
                            val updated = boxSpec.copy(contentScale = scale).clamped()
                            return if (primaryElement == MediaLayoutElement.APP_ICON) {
                                spec.copy(appIcon = updated)
                            } else {
                                spec.copy(musicWave = updated)
                            }
                        }
                        MiuixLabeledSliderRow(
                            label = contentLabel,
                            valueText = "${formatSpecNumber(boxSpec.contentScale)}×",
                            value = boxSpec.contentScale.coerceIn(
                                MediaBoxSpec.Limits.CONTENT_SCALE_MIN,
                                MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                            ),
                            valueRange = MediaBoxSpec.Limits.CONTENT_SCALE_MIN..MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                            onValueChange = { nextCs ->
                                val snapped = (nextCs * 20f).roundToInt() / 20f
                                onSpecPreviewChange(updateBoxScale(snapped))
                            },
                            onValueChangeFinished = onSpecCommit,
                            onValueClick = {
                                onRequestFloatInput(
                                    SpecFloatInputRequest(
                                        title = "$elementTitle · $contentLabel",
                                        summary = "",
                                        value = boxSpec.contentScale,
                                        min = MediaBoxSpec.Limits.CONTENT_SCALE_MIN,
                                        max = MediaBoxSpec.Limits.CONTENT_SCALE_MAX,
                                        unit = "×",
                                        apply = { nextCs -> onSpecChange(updateBoxScale(nextCs)) },
                                    )
                                )
                            },
                        )
                    }

                    else -> if (buttonSpec != null) {
                        val iconLabel = stringResource(R.string.label_media_pad_size_icon)
                        fun updateButtonScale(scale: Float): MediaCardLayoutSpec {
                            val updated = buttonSpec.copy(iconScale = scale).clamped()
                            return when (primaryElement) {
                                MediaLayoutElement.ACTION_0 -> spec.copy(action0 = updated)
                                MediaLayoutElement.ACTION_1 -> spec.copy(action1 = updated)
                                MediaLayoutElement.ACTION_2 -> spec.copy(action2 = updated)
                                MediaLayoutElement.ACTION_3 -> spec.copy(action3 = updated)
                                MediaLayoutElement.ACTION_4 -> spec.copy(action4 = updated)
                                else -> spec.copy(seamless = updated)
                            }
                        }
                        MiuixLabeledSliderRow(
                            label = iconLabel,
                            valueText = "${formatSpecNumber(buttonSpec.iconScale)}×",
                            value = buttonSpec.iconScale.coerceIn(
                                MediaButtonSpec.Limits.SCALE_MIN,
                                MediaButtonSpec.Limits.SCALE_MAX,
                            ),
                            valueRange = MediaButtonSpec.Limits.SCALE_MIN..MediaButtonSpec.Limits.SCALE_MAX,
                            onValueChange = { nextScale ->
                                val snapped = (nextScale * 20f).roundToInt() / 20f
                                onSpecPreviewChange(updateButtonScale(snapped))
                            },
                            onValueChangeFinished = onSpecCommit,
                            onValueClick = {
                                onRequestFloatInput(
                                    SpecFloatInputRequest(
                                        title = "$elementTitle · $iconLabel",
                                        summary = "",
                                        value = buttonSpec.iconScale,
                                        min = MediaButtonSpec.Limits.SCALE_MIN,
                                        max = MediaButtonSpec.Limits.SCALE_MAX,
                                        unit = "×",
                                        apply = { nextScale -> onSpecChange(updateButtonScale(nextScale)) },
                                    )
                                )
                            },
                        )
                    }
                }
    }
}

/**
 * 「颜色」面板（方案 A）：
 * - 顶部不透明度直接复用 Miuix [HsvAlphaSlider]：
 *   - 普通组件 / 进度条前景：控制组件整体 `alpha`（不与 tintColor 重复叠乘）；
 *   - 进度条「轨道色」标签页：控制轨道色自身的 ARGB alpha 通道；
 * - 下方仅保留 [HsvHueSlider] / [HsvSaturationSlider] / [HsvValueSlider] 三条色相/饱和度/明度滑条；
 * - 所有滑条松手后合并为一次撤销；点击百分比或 Hex 胶囊可弹窗精确输入数值。
 */
@Composable
private fun ColorInspectorContent(
    elements: List<MediaLayoutElement>,
    primaryElement: MediaLayoutElement,
    spec: MediaCardLayoutSpec,
    headerTitle: String,
    initialPreviewDarkBg: Boolean,
    onPreviewDarkBgChange: (Boolean?) -> Unit,
    onSpecChange: (MediaCardLayoutSpec) -> Unit,
    onSpecPreviewChange: (MediaCardLayoutSpec) -> Unit,
    onSpecCommit: () -> Unit,
    onRequestFloatInput: (SpecFloatInputRequest) -> Unit,
    onRequestHexColorInput: (SpecHexColorInputRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMulti = elements.size > 1
    val colorTargets = remember(elements, spec) { elements.filter { spec.supportsTintColor(it) } }
    val canEditColor = colorTargets.isNotEmpty()
    val colorAnchor = colorTargets.firstOrNull() ?: primaryElement
    val isProgressBar = !isMulti && primaryElement == MediaLayoutElement.PROGRESS_BAR
    var colorTab by remember(primaryElement, isMulti) { mutableIntStateOf(0) }
    val editingTrackColor = isProgressBar && colorTab == 1
    // 0 = 深色背景，1 = 浅色背景
    var bgThemeTab by remember(initialPreviewDarkBg) {
        mutableIntStateOf(if (initialPreviewDarkBg) 0 else 1)
    }
    val editingDarkBg = bgThemeTab == 0

    LaunchedEffect(canEditColor, editingDarkBg) {
        onPreviewDarkBgChange(if (canEditColor) editingDarkBg else null)
    }

    val opacityLabel = stringResource(R.string.label_media_layer_opacity)
    val colorLabel = stringResource(R.string.label_media_style_color)
    val trackColorLabel = stringResource(R.string.label_media_style_track_color)
    val darkBgLabel = stringResource(R.string.label_media_color_dark_bg)
    val lightBgLabel = stringResource(R.string.label_media_color_light_bg)
    val activeColorLabel = if (editingTrackColor) trackColorLabel else colorLabel
    val followLabel = stringResource(R.string.label_media_style_color_follow)

    val elementAlpha = if (isMulti) {
        (elements.map { spec.elementAlpha(it) }.average().toFloat()).coerceIn(0f, 1f)
    } else {
        spec.elementAlpha(primaryElement)
    }
    val currentColorInt = if (editingTrackColor) {
        if (editingDarkBg) spec.progressBar.secondaryColor else spec.progressBar.lightSecondaryColor
    } else if (canEditColor) {
        spec.elementTintColor(colorAnchor, forDarkBg = editingDarkBg)
    } else {
        null
    }
    val displayAlpha = if (editingTrackColor) {
        currentColorInt?.let { Color(it).alpha } ?: 1f
    } else {
        elementAlpha
    }

    val defaultPickerColor = if (editingDarkBg) Color.White else Color.Black
    val baseRgbColor = (currentColorInt?.let(::Color) ?: defaultPickerColor).copy(alpha = 1f)
    val initialHsv = remember(colorAnchor, editingTrackColor, editingDarkBg, isMulti) { baseRgbColor.toHsv() }
    var hue by remember(colorAnchor, editingTrackColor, editingDarkBg, isMulti) { mutableFloatStateOf(initialHsv.h) }
    var sat by remember(colorAnchor, editingTrackColor, editingDarkBg, isMulti) { mutableFloatStateOf(initialHsv.s / 100f) }
    var value by remember(colorAnchor, editingTrackColor, editingDarkBg, isMulti) { mutableFloatStateOf(initialHsv.v / 100f) }
    var lastSyncedRgb by remember(colorAnchor, editingTrackColor, editingDarkBg, isMulti) {
        mutableIntStateOf(baseRgbColor.toArgb())
    }
    val externalRgbInt = baseRgbColor.toArgb()
    LaunchedEffect(externalRgbInt, colorAnchor, editingTrackColor, editingDarkBg, isMulti) {
        val currentHsvRgb = Hsv(hue, sat * 100f, value * 100f).toColor(1f).toArgb()
        if (externalRgbInt != lastSyncedRgb && externalRgbInt != currentHsvRgb) {
            lastSyncedRgb = externalRgbInt
            val nextHsv = Color(externalRgbInt).toHsv()
            hue = nextHsv.h
            sat = nextHsv.s / 100f
            value = nextHsv.v / 100f
        }
    }

    val latestOnSpecCommit by rememberUpdatedState(onSpecCommit)

    fun applyColor(nextColorInt: Int?, preview: Boolean) {
        if (!editingTrackColor && !canEditColor) return
        val normalized = if (nextColorInt == null) {
            null
        } else if (editingTrackColor) {
            nextColorInt
        } else {
            // 普通组件颜色固定不透明，透明度统一由顶部不透明度（elementAlpha）控制，避免双重叠乘
            (nextColorInt and 0x00FFFFFF) or 0xFF000000.toInt()
        }
        if (normalized != null) {
            lastSyncedRgb = (normalized and 0x00FFFFFF) or 0xFF000000.toInt()
        }
        val nextSpec = if (editingTrackColor) {
            spec.copy(
                progressBar = if (editingDarkBg) {
                    spec.progressBar.copy(secondaryColor = normalized)
                } else {
                    spec.progressBar.copy(lightSecondaryColor = normalized)
                }
            )
        } else {
            var next = spec
            colorTargets.forEach { el ->
                next = next.setElementTintColor(el, normalized, forDarkBg = editingDarkBg)
            }
            next
        }
        if (preview) onSpecPreviewChange(nextSpec) else onSpecChange(nextSpec)
    }

    fun applyAlpha(nextAlpha: Float, preview: Boolean) {
        val clamped = nextAlpha.coerceIn(0f, 1f)
        if (editingTrackColor) {
            val rgbColor = Hsv(hue, sat * 100f, value * 100f).toColor(clamped)
            applyColor(rgbColor.toArgb(), preview = preview)
        } else {
            var next = spec
            elements.forEach { el -> next = next.setElementAlpha(el, clamped) }
            if (preview) onSpecPreviewChange(next) else onSpecChange(next)
        }
    }

    fun applyHsv(nextHue: Float, nextSat: Float, nextVal: Float) {
        hue = nextHue
        sat = nextSat
        value = nextVal
        val alpha = if (editingTrackColor) displayAlpha else 1f
        val nextArgb = Hsv(nextHue, nextSat * 100f, nextVal * 100f).toColor(alpha).toArgb()
        applyColor(nextArgb, preview = true)
    }

    val hexText = if (currentColorInt != null) {
        if (editingTrackColor) {
            formatHexArgb(Color(currentColorInt), Color(currentColorInt).alpha)
        } else {
            String.format(Locale.US, "#%06X", currentColorInt and 0x00FFFFFF)
        }
    } else {
        followLabel
    }

    val commitOnReleaseModifier = Modifier.pointerInput(Unit) {
        // 非消费监听抬手事件：确保拖动任意 Hsv 滑条松手后合并为一次撤销记录
        awaitEachGesture {
            awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial,
            )
            try {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    if (ev.changes.none { it.pressed }) break
                }
            } finally {
                latestOnSpecCommit()
            }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState()),
    ) {
        if (canEditColor) {
            AdaptiveTabRow(
                tabs = listOf(darkBgLabel, lightBgLabel),
                selectedTabIndex = bgThemeTab,
                onTabSelected = { bgThemeTab = it },
                colors = TabRowDefaults.tabRowColors(
                    backgroundColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                    selectedBackgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 4.dp),
            )
        }
        if (isProgressBar) {
            AdaptiveTabRow(
                tabs = listOf(colorLabel, trackColorLabel),
                selectedTabIndex = colorTab,
                onTabSelected = { colorTab = it },
                colors = TabRowDefaults.tabRowColors(
                    backgroundColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                    selectedBackgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp, bottom = 4.dp),
            )
        }

        // 不透明度：直接复用 Miuix HsvAlphaSlider（唯一的不透明度控件）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BasicComponentDefaults.InsideMargin),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = opacityLabel,
                            style = MiuixTheme.textStyles.headline1,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .clickable {
                                    onRequestFloatInput(
                                        SpecFloatInputRequest(
                                            title = "$headerTitle · $opacityLabel",
                                            summary = "",
                                            value = (displayAlpha * 100f).roundToInt().toFloat(),
                                            min = 0f,
                                            max = 100f,
                                            unit = "%",
                                            apply = { pct -> applyAlpha(pct / 100f, preview = false) },
                                        )
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${(displayAlpha * 100f).roundToInt()}%",
                                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(commitOnReleaseModifier),
                    ) {
                        HsvAlphaSlider(
                            currentHue = hue,
                            currentSaturation = sat,
                            currentValue = value,
                            currentAlpha = displayAlpha,
                            onAlphaChanged = { nextAlpha -> applyAlpha(nextAlpha, preview = true) },
                        )
                    }
                }

                // 当前颜色值行（封面禁止调整颜色，仅保留不透明度）
                if (canEditColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(BasicComponentDefaults.InsideMargin),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = activeColorLabel,
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onBackground,
                        maxLines = 1,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (currentColorInt != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                    .clickable { applyColor(null, preview = false) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = followLabel,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    maxLines = 1,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .clickable {
                                    onRequestHexColorInput(
                                        SpecHexColorInputRequest(
                                            title = "$headerTitle · $activeColorLabel",
                                            initialColor = currentColorInt,
                                            includeAlpha = editingTrackColor,
                                            apply = { c -> applyColor(c, preview = false) },
                                        )
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        currentColorInt?.let(::Color)
                                            ?: MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f)
                                    )
                                    .border(1.dp, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.22f), CircleShape),
                            )
                            Text(
                                text = hexText,
                                style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

        if (canEditColor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .then(commitOnReleaseModifier),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HsvHueSlider(
                    currentHue = hue,
                    onHueChanged = { newHueNormalized ->
                        applyHsv(newHueNormalized * 360f, sat, value)
                    },
                )
                HsvSaturationSlider(
                    currentHue = hue,
                    currentSaturation = sat,
                    onSaturationChanged = { newSat ->
                        applyHsv(hue, newSat, value)
                    },
                )
                HsvValueSlider(
                    currentHue = hue,
                    currentSaturation = sat,
                    currentValue = value,
                    onValueChanged = { newVal ->
                        applyHsv(hue, sat, newVal)
                    },
                )
            }
        }
    }
}

/**
 * 「自定义」面板：采用 Miuix 下拉组件分组排布文字样式与封面圆角/等比正方形。
 */
@Composable
private fun CustomizeInspectorContent(
    elements: List<MediaLayoutElement>,
    primaryElement: MediaLayoutElement,
    spec: MediaCardLayoutSpec,
    isCircleCover: Boolean = false,
    onRequestImportFont: (MediaLayoutElement) -> Unit = {},
    onSpecChange: (MediaCardLayoutSpec) -> Unit,
    onSpecPreviewChange: (MediaCardLayoutSpec) -> Unit,
    onSpecCommit: () -> Unit,
    onRequestFloatInput: (SpecFloatInputRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMulti = elements.size > 1
    val isText = spec.isTextElement(primaryElement)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState()),
    ) {
        // 1. 封面圆角（单选封面时展示，按当前封面 min(w, h)/2 动态限定有效上限）
        if (!isMulti && primaryElement == MediaLayoutElement.ALBUM_ART) {
            val radiusLabel = stringResource(R.string.label_media_pad_size_radius)
            val radiusSummary = stringResource(R.string.desc_media_spec_corner_radius)
            val coverTitle = mediaLayoutElementFullTitle(primaryElement)
            val dynamicMaxRadius = (minOf(spec.albumArt.width, spec.albumArt.height) * 0.5f)
                .coerceIn(1f, MediaCardLayoutSpec.Limits.COVER_RADIUS_MAX)
            val clampedDisplayRadius = spec.coverCornerRadius.coerceIn(
                MediaCardLayoutSpec.Limits.COVER_RADIUS_MIN,
                dynamicMaxRadius,
            )
            MiuixLabeledSliderRow(
                label = radiusLabel,
                valueText = "${formatSpecNumber(clampedDisplayRadius)}u",
                value = clampedDisplayRadius,
                valueRange = MediaCardLayoutSpec.Limits.COVER_RADIUS_MIN..dynamicMaxRadius,
                enabled = !isCircleCover,
                onValueChange = { nextR ->
                    val snapped = (nextR * 2f).roundToInt() / 2f
                    onSpecPreviewChange(spec.copy(coverCornerRadius = snapped.coerceAtMost(dynamicMaxRadius)).clamped())
                },
                onValueChangeFinished = onSpecCommit,
                onValueClick = {
                    onRequestFloatInput(
                        SpecFloatInputRequest(
                            title = "$coverTitle · $radiusLabel",
                            summary = radiusSummary,
                            value = clampedDisplayRadius,
                            min = MediaCardLayoutSpec.Limits.COVER_RADIUS_MIN,
                            max = dynamicMaxRadius,
                            unit = "u",
                            apply = { nextR ->
                                onSpecChange(spec.copy(coverCornerRadius = nextR.coerceAtMost(dynamicMaxRadius)).clamped())
                            },
                        )
                    )
                },
            )
        }

        // 2. 文字样式组（全部采用下拉组件：对齐方式、字重、字体、滚动方式）
        if (!isMulti && isText) {
            val textSpec = when (primaryElement) {
                MediaLayoutElement.TITLE -> spec.title
                MediaLayoutElement.ARTIST -> spec.artist
                MediaLayoutElement.ELAPSED_TIME -> spec.elapsedTime
                MediaLayoutElement.TOTAL_TIME -> spec.totalTime
                else -> spec.appName
            }
            fun updateText(next: MediaTextSpec) {
                onSpecChange(
                    when (primaryElement) {
                        MediaLayoutElement.TITLE -> spec.copy(title = next)
                        MediaLayoutElement.ARTIST -> spec.copy(artist = next)
                        MediaLayoutElement.ELAPSED_TIME -> spec.copy(elapsedTime = next)
                        MediaLayoutElement.TOTAL_TIME -> spec.copy(totalTime = next)
                        else -> spec.copy(appName = next)
                    }
                )
            }
            val elementTitle = mediaLayoutElementFullTitle(primaryElement)
            val defaultLabel = stringResource(R.string.option_media_style_default)
            val fontSizeLabel = stringResource(R.string.label_media_spec_font_size)
            val fontWeightLabel = stringResource(R.string.label_media_style_weight)
            val alignItems = ALIGN_ORDER.map { alignLabel(it) }
            val currentWeightText = if (textSpec.fontWeight <= 0) defaultLabel else textSpec.fontWeight.toString()
            val currentFontName = CustomFontStore.displayNameOf(textSpec.fontFamily)
                .ifBlank { defaultLabel }
            val marqueeOptions = listOf<Boolean?>(null, true, false)
            val marqueeItems = listOf(
                defaultLabel,
                stringResource(R.string.label_media_style_marquee_on),
                stringResource(R.string.label_media_style_marquee_off),
            )

            ArrowPreference(
                title = fontSizeLabel,
                endActions = {
                    Text(
                        text = formatSpecNumber(textSpec.fontSize),
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        maxLines = 1,
                    )
                },
                onClick = {
                    onRequestFloatInput(
                        SpecFloatInputRequest(
                            title = "$elementTitle · $fontSizeLabel",
                            summary = "",
                            value = textSpec.fontSize,
                            min = MediaTextSpec.Limits.FONT_MIN,
                            max = MediaTextSpec.Limits.FONT_MAX,
                            unit = "",
                            apply = { nextFont ->
                                updateText(textSpec.copy(fontSize = nextFont).clamped())
                            },
                        )
                    )
                },
            )
            AdaptiveOverlayDropdownPreference(
                title = stringResource(R.string.label_media_spec_align),
                items = alignItems,
                selectedIndex = ALIGN_ORDER.indexOf(textSpec.align).coerceAtLeast(0),
                onSelectedIndexChange = { idx ->
                    ALIGN_ORDER.getOrNull(idx)?.let { updateText(textSpec.copy(align = it)) }
                },
            )
            ArrowPreference(
                title = fontWeightLabel,
                endActions = {
                    Text(
                        text = currentWeightText,
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        maxLines = 1,
                    )
                },
                onClick = {
                    onRequestFloatInput(
                        SpecFloatInputRequest(
                            title = "$elementTitle · $fontWeightLabel",
                            summary = "0 = $defaultLabel",
                            value = textSpec.fontWeight.toFloat(),
                            min = 0f,
                            max = 900f,
                            unit = "",
                            apply = { nextWeight ->
                                val normalized = if (nextWeight < 100f) 0 else nextWeight.roundToInt().coerceIn(100, 900)
                                updateText(textSpec.copy(fontWeight = normalized).clamped())
                            },
                        )
                    )
                },
            )
            ArrowPreference(
                title = stringResource(R.string.label_media_style_font),
                endActions = {
                    Text(
                        text = currentFontName,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        maxLines = 1,
                    )
                },
                onClick = { onRequestImportFont(primaryElement) },
            )
            AdaptiveOverlayDropdownPreference(
                title = stringResource(R.string.label_media_style_marquee),
                items = marqueeItems,
                selectedIndex = marqueeOptions.indexOf(textSpec.marquee).coerceAtLeast(0),
                onSelectedIndexChange = { idx ->
                    if (idx in marqueeOptions.indices) {
                        updateText(textSpec.copy(marquee = marqueeOptions[idx]))
                    }
                },
            )
        }

        // 3. 等比正方形快捷项（仅封面/应用图标/波形单选）
        if (!isMulti && (primaryElement == MediaLayoutElement.ALBUM_ART ||
                primaryElement == MediaLayoutElement.APP_ICON ||
                primaryElement == MediaLayoutElement.MUSIC_WAVE)
        ) {
            BasicComponent(
                title = stringResource(R.string.action_media_spec_make_square),
                onClick = {
                    onSpecChange(
                        when (primaryElement) {
                            MediaLayoutElement.ALBUM_ART ->
                                spec.copy(albumArt = spec.albumArt.copy(height = spec.albumArt.width).clamped())
                            MediaLayoutElement.APP_ICON ->
                                spec.copy(appIcon = spec.appIcon.copy(height = spec.appIcon.width).clamped())
                            else ->
                                spec.copy(musicWave = spec.musicWave.copy(height = spec.musicWave.width).clamped())
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun MiuixLabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueClick: (() -> Unit)? = null,
) {
    val padding = BasicComponentDefaults.InsideMargin
    val contentAlpha = if (enabled) 1f else 0.45f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onBackground.copy(alpha = contentAlpha),
                maxLines = 1,
            )
            if (onValueClick != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f * contentAlpha))
                        .clickable(enabled = enabled, onClick = onValueClick)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = valueText,
                        style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                        color = MiuixTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = valueText,
                    style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = contentAlpha),
                    maxLines = 1,
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TinyCenterButton(
    horizontal: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val tint = MiuixTheme.colorScheme.onSurfaceVariantActions
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        CenterAlignGlyph(horizontal = horizontal, color = tint, modifier = Modifier.size(15.dp))
    }
}

/**
 * 大圆套小圆方向盘（无引导分割线，无自由滑动区）：
 * - 外圈为上下左右四个方向区（大圆与小圆之间放置方向箭头，按压呈现柔和扇形阴影）；
 * - 轻点震动（TextHandleMove）移动 1u，长按连发（220ms 起跳，每 32ms 连发 1u），松手吸附 0.5u；
 * - 中心小圆分两行显示 X / Y 数值，单选时点击弹出精准数值输入 Dialog。
 */
@Composable
private fun CircularDPadControl(
    isMulti: Boolean,
    selectedCount: Int,
    posX: Float,
    posY: Float,
    onDelta: (Float, Float) -> Unit,
    onSnap: () -> Unit,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latestOnDelta by rememberUpdatedState(onDelta)
    val latestOnSnap by rememberUpdatedState(onSnap)
    // 0=无, 1=上, 2=下, 3=左, 4=右
    var pressedDir by remember { mutableIntStateOf(0) }

    val outerSize = 192.dp
    val innerSize = 80.dp
    val outerRadiusPx = with(density) { (outerSize / 2f).toPx() }
    val innerRadiusPx = with(density) { (innerSize / 2f).toPx() }

    val outerColor = MiuixTheme.colorScheme.surfaceContainerHigh
    val innerColor = MiuixTheme.colorScheme.surfaceContainer
    val pressColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    val arrowColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    val numericStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")

    Box(
        modifier = modifier
            .size(outerSize)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(innerRadiusPx, outerRadiusPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val dx0 = down.position.x - cx
                        val dy0 = down.position.y - cy
                        val dist = hypot(dx0, dy0)
                        // 落在中心小圆内部：交由小圆 clickable 处理弹窗
                        if (dist <= innerRadiusPx) return@awaitEachGesture
                        down.consume()

                        val (dir, stepX, stepY) = if (abs(dx0) > abs(dy0)) {
                            if (dx0 < 0f) Triple(3, -1f, 0f) else Triple(4, 1f, 0f)
                        } else {
                            if (dy0 < 0f) Triple(1, 0f, -1f) else Triple(2, 0f, 1f)
                        }

                        pressedDir = dir
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnDelta(stepX, stepY)
                        val repeatJob = scope.launch {
                            delay(220L)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            while (true) {
                                latestOnDelta(stepX, stepY)
                                delay(32L)
                            }
                        }
                        try {
                            while (true) {
                                val ev = awaitPointerEvent(PointerEventPass.Initial)
                                ev.changes.forEach { it.consume() }
                                if (ev.changes.none { it.pressed }) break
                            }
                        } finally {
                            repeatJob.cancel()
                            pressedDir = 0
                            latestOnSnap()
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.5f

            drawCircle(color = outerColor, radius = r, center = Offset(cx, cy))

            if (pressedDir != 0) {
                val startAngle = when (pressedDir) {
                    1 -> -135f
                    2 -> 45f
                    3 -> 135f
                    else -> -45f
                }
                drawArc(
                    color = pressColor,
                    startAngle = startAngle,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                )
            }
        }

        val ringOffset = (outerSize + innerSize) / 4f
        val arrowIcon = MiuixIcons.Symbol.NextSmall.toImageVector()
        val arrowSize = 22.dp

        Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowColor,
            modifier = Modifier
                .size(arrowSize)
                .graphicsLayer {
                    translationX = with(density) { ringOffset.toPx() }
                    rotationZ = 0f
                },
        )
        Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowColor,
            modifier = Modifier
                .size(arrowSize)
                .graphicsLayer {
                    translationY = with(density) { ringOffset.toPx() }
                    rotationZ = 90f
                },
        )
        Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowColor,
            modifier = Modifier
                .size(arrowSize)
                .graphicsLayer {
                    translationX = with(density) { -ringOffset.toPx() }
                    rotationZ = 180f
                },
        )
        Icon(
            imageVector = arrowIcon,
            contentDescription = null,
            tint = arrowColor,
            modifier = Modifier
                .size(arrowSize)
                .graphicsLayer {
                    translationY = with(density) { -ringOffset.toPx() }
                    rotationZ = -90f
                },
        )

        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(CircleShape)
                .background(innerColor)
                .clickable(enabled = !isMulti, onClick = onCenterClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (isMulti) {
                    Text(
                        text = stringResource(R.string.format_media_multi_selected, selectedCount),
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = "X ${formatSpecNumber(posX)}",
                        style = numericStyle,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "Y ${formatSpecNumber(posY)}",
                        style = numericStyle,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterAlignGlyph(
    horizontal: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = size.minDimension * 0.36f
        if (horizontal) {
            drawLine(color, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(cx - r * 0.9f, cy - r * 0.32f), Offset(cx + r * 0.9f, cy - r * 0.32f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(cx - r * 0.55f, cy + r * 0.32f), Offset(cx + r * 0.55f, cy + r * 0.32f), strokeWidth = stroke, cap = StrokeCap.Round)
        } else {
            drawLine(color, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(cx - r * 0.32f, cy - r * 0.9f), Offset(cx - r * 0.32f, cy + r * 0.9f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(cx + r * 0.32f, cy - r * 0.55f), Offset(cx + r * 0.32f, cy + r * 0.55f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

@Composable
internal fun SpecFloatInputDialogHost(
    request: SpecFloatInputRequest?,
    onDismiss: () -> Unit,
) {
    FloatInputDialog(
        show = request != null,
        title = request?.title.orEmpty(),
        label = "${formatSpecNumber(request?.min ?: 0f)} - ${formatSpecNumber(request?.max ?: 0f)} ${request?.unit.orEmpty()}".trim(),
        summary = request?.summary?.takeIf { it.isNotEmpty() },
        initialValue = request?.value ?: 0f,
        min = request?.min ?: 0f,
        max = request?.max ?: 0f,
        onDismiss = onDismiss,
        onConfirm = { request?.apply?.invoke(it) }
    )
}

@Composable
internal fun SpecPairInputDialogHost(
    request: SpecPairInputRequest?,
    onDismiss: () -> Unit,
) {
    val firstState = rememberTextFieldState(formatSpecNumber(request?.first ?: 0f))
    val secondState = rememberTextFieldState(formatSpecNumber(request?.second ?: 0f))
    LaunchedEffect(request) {
        if (request != null) {
            firstState.setTextAndPlaceCursorAtEnd(formatSpecNumber(request.first))
            secondState.setTextAndPlaceCursorAtEnd(formatSpecNumber(request.second))
        }
    }
    AdaptiveDialog(
        title = request?.title.orEmpty(),
        show = request != null,
        onDismissRequest = onDismiss,
    ) {
        val focusModifier = rememberDialogInputFocusModifier()
        val req = request
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = firstState,
                label = "${req?.labelFirst.orEmpty()} (${formatSpecNumber(req?.minFirst ?: -120f)} - ${formatSpecNumber(req?.maxFirst ?: 480f)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = focusModifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            AdaptiveTextField(
                state = secondState,
                label = "${req?.labelSecond.orEmpty()} (${formatSpecNumber(req?.minSecond ?: -120f)} - ${formatSpecNumber(req?.maxSecond ?: 480f)})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = DecimalInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing())
            )
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val a = firstState.text.toString().toFloatOrNull()
                    val b = secondState.text.toString().toFloatOrNull()
                    if (a != null && b != null && req != null) {
                        req.apply(a.coerceIn(req.minFirst, req.maxFirst), b.coerceIn(req.minSecond, req.maxSecond))
                        onDismiss()
                    }
                }
            )
        }
    }
}

@Composable
internal fun SpecHexColorInputDialogHost(
    request: SpecHexColorInputRequest?,
    onDismiss: () -> Unit,
) {
    val initialColor = request?.initialColor?.let(::Color) ?: Color.White
    val initialText = if (request?.includeAlpha == true) {
        formatHexArgb(initialColor, initialColor.alpha)
    } else {
        String.format(Locale.US, "#%06X", initialColor.toArgb() and 0x00FFFFFF)
    }
    val hexState = rememberTextFieldState(initialText)
    LaunchedEffect(request) {
        if (request != null) {
            val c = request.initialColor?.let(::Color) ?: Color.White
            val text = if (request.includeAlpha) {
                formatHexArgb(c, c.alpha)
            } else {
                String.format(Locale.US, "#%06X", c.toArgb() and 0x00FFFFFF)
            }
            hexState.setTextAndPlaceCursorAtEnd(text)
        }
    }

    AdaptiveDialog(
        title = request?.title.orEmpty(),
        show = request != null,
        onDismissRequest = onDismiss,
    ) {
        val req = request
        val focusModifier = rememberDialogInputFocusModifier()
        Column(modifier = Modifier.fillMaxWidth()) {
            AdaptiveTextField(
                state = hexState,
                label = stringResource(id = R.string.label_hex_color),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                inputTransformation = HexColorInputTransformation,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = focusModifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            )
            AdaptiveDialogButton(
                text = stringResource(R.string.label_media_style_color_follow),
                onClick = {
                    req?.apply?.invoke(null)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = dialogContentToButtonSpacing()),
            )
            DialogActionButtons(
                onDismiss = onDismiss,
                onConfirm = {
                    val parsed = parseHexColor(hexState.text.toString())
                    if (parsed != null && req != null) {
                        val alpha = if (req.includeAlpha) parsed.opacity ?: 1f else 1f
                        req.apply(parsed.rgb.copy(alpha = alpha).toArgb())
                        onDismiss()
                    }
                },
            )
        }
    }
}

// Copyright 2026, HyperLyric contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package com.lidesheng.hyperlyric.ui.page.mediacard.preview

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.drawable.AnimatedVectorDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.ColorUtils
import com.lidesheng.hyperlyric.R
import com.lidesheng.hyperlyric.common.CustomFontStore
import com.lidesheng.hyperlyric.common.RootConstants
import com.lidesheng.hyperlyric.common.media.background.MediaBackgroundBitmapRenderer
import com.lidesheng.hyperlyric.common.media.layout.isCenterAligned
import com.lidesheng.hyperlyric.common.media.layout.MediaCardHost
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutEngine
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPlan
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutPresets
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutRequest
import com.lidesheng.hyperlyric.common.media.layout.MediaCardLayoutSpec
import com.lidesheng.hyperlyric.common.media.background.MediaCardTonePolicy
import com.lidesheng.hyperlyric.common.media.asset.MediaCustomAssetStore
import com.lidesheng.hyperlyric.common.media.layout.MediaLayoutElement
import com.lidesheng.hyperlyric.common.media.layout.MediaSeamlessRole
import com.lidesheng.hyperlyric.common.media.layout.MediaSlotFrame
import com.lidesheng.hyperlyric.common.media.progress.ThumbStyle
import com.lidesheng.hyperlyric.ui.utils.LocalBlurEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import kotlin.math.sin

@Composable
fun MediaPreviewCard(
    showShadow: Boolean = true,
    coverStyle: Int = 0, // 0: default, 1: circle, 2: rotating circle, 3: hidden
    hideCoverSource: Boolean = false,
    hideDeviceSwitch: Boolean = false,
    hideCustomActions: Boolean = false,
    disableCoverFlip: Boolean = false,
    actionOrder: Int = 0,
    actionAlignLeft: Boolean = false,
    layoutStyle: Int = RootConstants.NOTIFICATION_MEDIA_LAYOUT_STYLE_SYSTEM,
    customLayoutSpec: MediaCardLayoutSpec? = null,
    isIslandPreview: Boolean = false,
    canvasMode: Boolean = false,
    showLayoutBounds: Boolean = false,
    showLayoutGrid: Boolean = false,
    selectedElement: MediaLayoutElement? = null,
    selectedElements: Set<MediaLayoutElement> = emptySet(),
    onSelectElement: ((MediaLayoutElement) -> Unit)? = null,
    onLongSelectElement: ((MediaLayoutElement) -> Unit)? = null,
    onDragElementStart: ((MediaLayoutElement) -> Unit)? = null,
    onDragElement: ((MediaLayoutElement, Float, Float) -> Unit)? = null,
    onDragElementEnd: ((MediaLayoutElement) -> Unit)? = null,
    onResizeElementStart: ((MediaLayoutElement) -> Unit)? = null,
    onResizeElement: ((MediaLayoutElement, Float, Float) -> Unit)? = null,
    onResizeElementEnd: ((MediaLayoutElement) -> Unit)? = null,
    cardTheme: Int = 0,
    previewColorBgIsDarkOverride: Boolean? = null,
    backgroundStyle: Int = 0,
    backgroundBlur: Int = 10,
    backgroundColorAnimation: Boolean = true,
    backgroundAutoInvert: Boolean = false,
    softCoverTone: Int = 1,
    ambientFlowMode: Int = 0,
    removeAmbientFlowOnPause: Boolean = false,
    waveProgress: Boolean = false,
    progressHeadGlow: Boolean = false,
    verticalProgressThumb: Boolean = false,
    hideProgressThumb: Boolean = false,
    backdrop: Backdrop? = null,
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val isSoftCoverDark = MediaCardTonePolicy.isSoftCoverDark(softCoverTone, isSystemDark)
    val isCardDark = when (cardTheme) {
        RootConstants.MEDIA_CARD_THEME_ALWAYS_LIGHT -> false
        RootConstants.MEDIA_CARD_THEME_ALWAYS_DARK -> true
        else -> isSystemDark
    }

    val albumRotation = remember { Animatable(0f) }
    val endlessRotation = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    var isPlaying by remember { mutableStateOf(false) }
    var currentTrackIndex by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(INITIAL_PREVIEW_POSITION_MS) }
    var prevClickCount by remember { mutableIntStateOf(0) }
    var nextClickCount by remember { mutableIntStateOf(0) }
    var lastPrevClickTime by remember { mutableLongStateOf(0L) }
    var lastPlayClickTime by remember { mutableLongStateOf(0L) }
    var lastNextClickTime by remember { mutableLongStateOf(0L) }

    val tracks = previewMediaTracks
    val currentTrack = tracks[currentTrackIndex]

    val imageTrackIndex =
        ((Math.round(albumRotation.value / 180f) % tracks.size) + tracks.size) % tracks.size
    val imageTrack = tracks[imageTrackIndex]

    val coverBitmaps = remember(context) {
        tracks.map { track ->
            PreviewBackgroundBitmapEngine.decodeCoverBitmap(context, track.coverRes)
        }
    }
    val currentCoverBitmap = coverBitmaps[currentTrackIndex]
    val currentBrightness = remember(currentTrackIndex, currentCoverBitmap) {
        currentCoverBitmap?.let(MediaBackgroundBitmapRenderer::calculateBrightness) ?: 128f
    }

    LaunchedEffect(isPlaying, coverStyle) {
        if (coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE) {
            if (isPlaying) {
                endlessRotation.animateTo(
                    targetValue = endlessRotation.value + 360f * 1000,
                    animationSpec = tween(durationMillis = 10_000 * 1000, easing = LinearEasing)
                )
            } else {
                endlessRotation.stop()
            }
        } else {
            endlessRotation.snapTo(0f)
        }
    }

    LaunchedEffect(isPlaying, currentTrackIndex) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            delay(500L)
            val nextPos = positionMs + 500
            positionMs = if (nextPos >= currentTrack.durationMs) 0 else nextPos
        }
    }

    val colorConfig = remember(
        currentTrackIndex,
        backgroundStyle,
        isSoftCoverDark,
        isCardDark,
        backgroundAutoInvert,
        currentBrightness
    ) {
        PreviewMediaStyleConfig.getColorConfig(
            trackIndex = currentTrackIndex,
            style = backgroundStyle,
            isDarkTheme = if (backgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_SOFT_COVER) {
                isSoftCoverDark
            } else {
                isCardDark
            },
            autoInvert = backgroundAutoInvert,
            artworkBrightness = currentBrightness,
            bitmap = currentCoverBitmap
        )
    }

    val animateColors = backgroundColorAnimation &&
        backgroundStyle > RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT
    val primaryColor by animateColorAsState(
        targetValue = colorConfig.textPrimary,
        animationSpec = tween(durationMillis = if (animateColors) 360 else 0),
        label = "media_preview_primary_color"
    )
    val secondaryColor by animateColorAsState(
        targetValue = colorConfig.textSecondary,
        animationSpec = tween(durationMillis = if (animateColors) 360 else 0),
        label = "media_preview_secondary_color"
    )

    val onPrevClick: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastPrevClickTime > 450L) {
            lastPrevClickTime = now
            prevClickCount++
            currentTrackIndex = if (currentTrackIndex > 0) currentTrackIndex - 1 else tracks.size - 1
            positionMs = INITIAL_PREVIEW_POSITION_MS
            coroutineScope.launch {
                if (disableCoverFlip) {
                    albumRotation.snapTo(albumRotation.value - 180f)
                } else {
                    albumRotation.animateTo(
                        targetValue = albumRotation.targetValue - 180f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 158f)
                    )
                }
            }
        }
    }

    val onPlayPauseClick: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastPlayClickTime > 300L) {
            lastPlayClickTime = now
            isPlaying = !isPlaying
        }
    }

    val onNextClick: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastNextClickTime > 450L) {
            lastNextClickTime = now
            nextClickCount++
            currentTrackIndex = (currentTrackIndex + 1) % tracks.size
            positionMs = INITIAL_PREVIEW_POSITION_MS
            coroutineScope.launch {
                if (disableCoverFlip) {
                    albumRotation.snapTo(albumRotation.value + 180f)
                } else {
                    albumRotation.animateTo(
                        targetValue = albumRotation.targetValue + 180f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 158f)
                    )
                }
            }
        }
    }

    val thumbStyle = when {
        hideProgressThumb -> ThumbStyle.Hidden
        verticalProgressThumb -> ThumbStyle.VerticalBar
        else -> ThumbStyle.Circle
    }

    val renderState = MediaCardRenderState(
        track = currentTrack,
        imageTrack = imageTrack,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        isPlaying = isPlaying,
        positionMs = positionMs,
        onSeek = { positionMs = it },
        albumRotation = albumRotation.value,
        endlessRotation = endlessRotation.value,
        prevClickCount = prevClickCount,
        nextClickCount = nextClickCount,
        onPrevClick = onPrevClick,
        onPlayPauseClick = onPlayPauseClick,
        onNextClick = onNextClick,
        showShadow = showShadow,
        coverStyle = coverStyle,
        hideCoverSource = hideCoverSource,
        waveProgress = waveProgress,
        progressHeadGlow = progressHeadGlow,
        thumbStyle = thumbStyle
    )

    val host = if (isIslandPreview) {
        MediaCardHost.ISLAND_EXPANDED
    } else {
        MediaCardHost.NOTIFICATION
    }
    val activeSpec = customLayoutSpec ?: MediaCardLayoutPresets.forStyle(layoutStyle, host)
    val basePreviewHeight = if (isIslandPreview) ISLAND_PREVIEW_CARD_HEIGHT else PREVIEW_CARD_HEIGHT
    val cardHeight = (basePreviewHeight.value * (activeSpec.cardHeight / host.defaultCardHeight)).dp
    val previewMaxHeight = 220.dp
    val previewScale = if (!canvasMode && cardHeight > previewMaxHeight) {
        (previewMaxHeight.value / cardHeight.value).coerceIn(0.45f, 1.0f)
    } else {
        1.0f
    }

    val config = LocalConfiguration.current
    val fixedCardWidth = remember(config.screenWidthDp, config.screenHeightDp, isIslandPreview) {
        resolveMediaPreviewCardWidth(
            screenWidthDp = config.screenWidthDp,
            screenHeightDp = config.screenHeightDp,
            isIsland = isIslandPreview,
        )
    }

    val cardCornerRadius = (24f * previewScale).dp
    val useGlassDefaultBg = !canvasMode &&
        backgroundStyle == RootConstants.NOTIFICATION_MEDIA_BACKGROUND_STYLE_DEFAULT &&
        backdrop != null &&
        LocalBlurEnabled.current &&
        isRuntimeShaderSupported()

    val cardContent: @Composable () -> Unit = {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height((cardHeight.value * previewScale).dp)
                .then(if (useGlassDefaultBg) Modifier.clip(RoundedCornerShape(cardCornerRadius)) else Modifier)
        ) {
            MediaPreviewBackgroundLayer(
                trackIndex = currentTrackIndex,
                coverBitmap = currentCoverBitmap,
                colorConfig = colorConfig,
                backgroundStyle = backgroundStyle,
                backgroundBlur = backgroundBlur,
                backgroundAutoInvert = backgroundAutoInvert,
                backgroundColorAnimation = backgroundColorAnimation,
                isCardDark = isCardDark,
                isSoftCoverDark = isSoftCoverDark,
                ambientFlowMode = ambientFlowMode,
                removeAmbientFlowOnPause = removeAmbientFlowOnPause,
                playing = isPlaying,
                useGlassBackdrop = useGlassDefaultBg,
                modifier = Modifier.matchParentSize()
            )

            val density = LocalDensity.current
            val widthPx = constraints.maxWidth.coerceAtLeast(1)
            val heightPx = constraints.maxHeight.coerceAtLeast(1)
            val plan = remember(
                host,
                widthPx,
                heightPx,
                activeSpec,
                customLayoutSpec != null,
                coverStyle,
                hideCoverSource,
                hideDeviceSwitch,
                hideCustomActions,
                actionAlignLeft,
                actionOrder,
                density.fontScale
            ) {
                MediaCardLayoutEngine.solve(
                    MediaCardLayoutRequest(
                        host = host,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        spec = activeSpec,
                        isCustomSpec = customLayoutSpec != null,
                        coverHidden = coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_HIDDEN,
                        hideDeviceSwitch = hideDeviceSwitch,
                        hideCustomActions = hideCustomActions,
                        actionAlignLeft = actionAlignLeft,
                        actionOrder = actionOrder,
                        fontScale = density.fontScale,
                        isRtl = false,
                    )
                )
            }

            val effectiveBgIsDark = previewColorBgIsDarkOverride
                ?: (ColorUtils.calculateLuminance(colorConfig.textPrimary.toArgb()) > 0.45)

            SolvedMediaCardLayout(
                state = renderState,
                activeSpec = activeSpec,
                plan = plan,
                backgroundIsDark = effectiveBgIsDark,
                canvasMode = canvasMode,
                showLayoutBounds = showLayoutBounds,
                showLayoutGrid = showLayoutGrid,
                selectedElement = selectedElement,
                selectedElements = selectedElements,
                onSelectElement = onSelectElement,
                onLongSelectElement = onLongSelectElement,
                onDragElementStart = onDragElementStart,
                onDragElement = onDragElement,
                onDragElementEnd = onDragElementEnd,
                onResizeElementStart = onResizeElementStart,
                onResizeElement = onResizeElement,
                onResizeElementEnd = onResizeElementEnd,
            )
        }
    }

    Box(
        modifier = if (canvasMode) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (useGlassDefaultBg) {
            val glassShape = remember(cardCornerRadius) { GlassShape(cardCornerRadius) }
            val glassFill = GlassTopAppBarDefaults.buttonFill()
            val glassMaterial = GlassTopAppBarDefaults.buttonMaterial()
            val glassStroke = GlassTopAppBarDefaults.buttonStroke()
            Box(
                modifier = Modifier
                    .width((fixedCardWidth.value * previewScale).dp)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = glassShape,
                        material = glassMaterial,
                        stroke = glassStroke,
                        shadow = GlassShadows.Regular,
                        shading = false,
                        fallback = Modifier.background(glassFill),
                    ),
            ) {
                cardContent()
            }
        } else {
            Card(
                modifier = Modifier.width((fixedCardWidth.value * previewScale).dp),
                colors = CardDefaults.defaultColors(color = Color.Transparent),
                cornerRadius = cardCornerRadius
            ) {
                cardContent()
            }
        }
    }
}

@Composable
private fun SolvedMediaCardLayout(
    state: MediaCardRenderState,
    activeSpec: MediaCardLayoutSpec,
    plan: MediaCardLayoutPlan,
    backgroundIsDark: Boolean,
    canvasMode: Boolean,
    showLayoutBounds: Boolean,
    showLayoutGrid: Boolean,
    selectedElement: MediaLayoutElement?,
    selectedElements: Set<MediaLayoutElement>,
    onSelectElement: ((MediaLayoutElement) -> Unit)?,
    onLongSelectElement: ((MediaLayoutElement) -> Unit)?,
    onDragElementStart: ((MediaLayoutElement) -> Unit)?,
    onDragElement: ((MediaLayoutElement, Float, Float) -> Unit)?,
    onDragElementEnd: ((MediaLayoutElement) -> Unit)?,
    onResizeElementStart: ((MediaLayoutElement) -> Unit)?,
    onResizeElement: ((MediaLayoutElement, Float, Float) -> Unit)?,
    onResizeElementEnd: ((MediaLayoutElement) -> Unit)?,
) {
    val density = LocalDensity.current
    val context = LocalContext.current

    fun Modifier.placeSlot(frame: MediaSlotFrame): Modifier {
        val xDp = with(density) { frame.rect.left.toDp() }
        val yDp = with(density) { frame.rect.top.toDp() }
        val wDp = with(density) { frame.rect.width().coerceAtLeast(1f).toDp() }
        val hDp = with(density) { frame.rect.height().coerceAtLeast(1f).toDp() }
        return this
            .offset(x = xDp, y = yDp)
            .size(width = wDp, height = hDp)
            .alpha(frame.alpha.coerceIn(0f, 1f))
    }

    fun pxToSp(px: Float?, fallback: TextUnit): TextUnit =
        if (px != null && px > 1f) with(density) { px.toSp() } else fallback

    val fontFamilyCache = remember(context) { HashMap<String, FontFamily?>() }
    fun resolveFontFamily(name: String): FontFamily? {
        if (name.isBlank()) return null
        if (fontFamilyCache.containsKey(name)) return fontFamilyCache[name]
        val resolved = CustomFontStore.loadTypefaceLocal(context, name)?.let { FontFamily(it) }
            ?: when (name.lowercase()) {
                "sans-serif" -> FontFamily.SansSerif
                "serif" -> FontFamily.Serif
                "monospace" -> FontFamily.Monospace
                "cursive" -> FontFamily.Cursive
                else -> null
            }
        fontFamilyCache[name] = resolved
        return resolved
    }

    fun resolveFontWeight(weight: Int, fallback: FontWeight): FontWeight =
        if (weight in 100..900) FontWeight(weight) else fallback

    fun Modifier.applyMarquee(marquee: Boolean?): Modifier =
        if (marquee == true) this.basicMarquee() else this

    Box(modifier = Modifier.fillMaxSize()) {
        if (plan.albumArt.visible) {
            val coverW = with(density) { plan.albumArt.rect.width().coerceAtLeast(1f).toDp() }
            val coverH = with(density) { plan.albumArt.rect.height().coerceAtLeast(1f).toDp() }
            val cornerDp = with(density) { plan.coverCornerRadiusPx.coerceAtLeast(0f).toDp() }
            val sourceSizeDp = with(density) { plan.coverSourceSizePx.coerceAtLeast(6f).toDp() }
            val sourceMarginDp = with(density) { plan.coverSourceMarginPx.coerceAtLeast(1f).toDp() }
            Box(modifier = Modifier.placeSlot(plan.albumArt)) {
                PreviewAlbumArt(
                    state = state,
                    width = coverW,
                    height = coverH,
                    cornerRadius = cornerDp,
                    sourceSize = sourceSizeDp,
                    sourceMargin = sourceMarginDp,
                    contentScaleFactor = plan.albumArt.contentScale,
                )
            }
        }

        if (plan.miuiAppName.visible) {
            Box(
                modifier = Modifier.placeSlot(plan.miuiAppName),
                contentAlignment = gravityToAlignment(plan.miuiAppName.gravity),
            ) {
                Text(
                    text = state.track.appName,
                    fontSize = pxToSp(plan.miuiAppName.textSizePx, 10.sp),
                    fontWeight = resolveFontWeight(plan.miuiAppName.fontWeight, FontWeight.Normal),
                    fontFamily = resolveFontFamily(plan.miuiAppName.fontFamily),
                    color = plan.miuiAppName.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.applyMarquee(plan.miuiAppName.marquee),
                )
            }
        }

        if (plan.pixelAppIcon.visible) {
            val iconSize = with(density) {
                (minOf(plan.pixelAppIcon.rect.width(), plan.pixelAppIcon.rect.height()) * plan.pixelAppIcon.contentScale)
                    .coerceAtLeast(1f)
                    .toDp()
            }
            val customAppIconBmp = remember(plan.pixelAppIcon.customAssetId) {
                MediaCustomAssetStore.loadBitmapFromContext(context, plan.pixelAppIcon.customAssetId)
            }
            Box(
                modifier = Modifier.placeSlot(plan.pixelAppIcon),
                contentAlignment = Alignment.Center,
            ) {
                AppIconBadge(
                    size = iconSize,
                    customBitmap = customAppIconBmp,
                    tintColor = plan.pixelAppIcon.resolvedTintColor(backgroundIsDark)?.let(::Color),
                )
            }
        }

        if (plan.musicWave.visible) {
            val customWaveBmp = remember(plan.musicWave.customAssetId) {
                MediaCustomAssetStore.loadBitmapFromContext(context, plan.musicWave.customAssetId)
            }
            val waveTint = plan.musicWave.resolvedTintColor(backgroundIsDark)
            Box(
                modifier = Modifier.placeSlot(plan.musicWave),
                contentAlignment = Alignment.Center,
            ) {
                if (customWaveBmp != null) {
                    Image(
                        bitmap = customWaveBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = waveTint?.let { ColorFilter.tint(Color(it)) },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = plan.musicWave.contentScale,
                                scaleY = plan.musicWave.contentScale,
                            )
                    )
                } else {
                    PreviewMusicWaveIcon(
                        color = waveTint?.let(::Color) ?: state.primaryColor.copy(alpha = 0.65f),
                        playing = state.isPlaying,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = plan.musicWave.contentScale,
                                scaleY = plan.musicWave.contentScale,
                            ),
                    )
                }
            }
        }

        if (plan.title.visible) {
            Box(
                modifier = Modifier.placeSlot(plan.title),
                contentAlignment = gravityToAlignment(plan.title.gravity),
            ) {
                TitleText(
                    text = state.track.title,
                    color = plan.title.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.primaryColor,
                    fontSize = pxToSp(plan.title.textSizePx, 18.sp),
                    fontWeight = resolveFontWeight(plan.title.fontWeight, FontWeight.SemiBold),
                    fontFamily = resolveFontFamily(plan.title.fontFamily),
                    modifier = Modifier.applyMarquee(plan.title.marquee),
                )
            }
        }
        if (plan.artist.visible) {
            Box(
                modifier = Modifier.placeSlot(plan.artist),
                contentAlignment = gravityToAlignment(plan.artist.gravity),
            ) {
                ArtistText(
                    text = state.track.artist,
                    color = plan.artist.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.secondaryColor,
                    fontSize = pxToSp(plan.artist.textSizePx, 12.sp),
                    fontWeight = resolveFontWeight(plan.artist.fontWeight, FontWeight.Normal),
                    fontFamily = resolveFontFamily(plan.artist.fontFamily),
                    modifier = Modifier.applyMarquee(plan.artist.marquee),
                )
            }
        }

        if (plan.seamless.visible) {
            val seamlessSize = with(density) {
                minOf(plan.seamless.rect.width(), plan.seamless.rect.height())
                    .coerceAtLeast(1f)
                    .toDp()
            }
            val customSeamlessBmp = remember(plan.seamless.customAssetId) {
                MediaCustomAssetStore.loadBitmapFromContext(context, plan.seamless.customAssetId)
            }
            val seamlessTint = plan.seamless.resolvedTintColor(backgroundIsDark)?.let(::Color)
            Box(
                modifier = Modifier.placeSlot(plan.seamless),
                contentAlignment = if (plan.seamlessRole == MediaSeamlessRole.APP_IDENTITY) {
                    Alignment.CenterStart
                } else {
                    Alignment.Center
                },
            ) {
                when (plan.seamlessRole) {
                    MediaSeamlessRole.APP_ICON -> AppIconBadge(
                        size = seamlessSize,
                        customBitmap = customSeamlessBmp,
                        tintColor = seamlessTint,
                    )

                    MediaSeamlessRole.APP_IDENTITY -> {
                        val iconDp = with(density) { plan.oneUiIdentityIconSizePx.coerceAtLeast(8f).toDp() }
                        val gapDp = with(density) { plan.oneUiIdentityGapPx.coerceAtLeast(2f).toDp() }
                        val labelSp = pxToSp(plan.oneUiIdentityTextSizePx, 12.sp)
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconBadge(
                                size = iconDp,
                                customBitmap = customSeamlessBmp,
                                tintColor = seamlessTint,
                            )
                            Spacer(modifier = Modifier.width(gapDp))
                            Text(
                                text = state.track.appName,
                                fontSize = labelSp,
                                color = seamlessTint ?: state.primaryColor.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    MediaSeamlessRole.DEVICE_SWITCH -> {
                        val scale = plan.seamless.iconScale ?: 1.0f
                        SeamlessButton(
                            tint = seamlessTint ?: state.primaryColor,
                            size = (seamlessSize.value * scale.coerceIn(0.3f, 2.5f)).dp,
                            customBitmap = customSeamlessBmp,
                            explicitTintColor = seamlessTint,
                        )
                    }

                    MediaSeamlessRole.NONE -> Unit
                }
            }
        }

        if (plan.progressBar.visible) {
            val customThumbBmp = remember(plan.progressBar.customAssetId) {
                MediaCustomAssetStore.loadBitmapFromContext(context, plan.progressBar.customAssetId)
            }
            Box(
                modifier = Modifier.placeSlot(plan.progressBar),
                contentAlignment = Alignment.Center,
            ) {
                MediaPreviewProgressBar(
                    wave = state.waveProgress,
                    progressHeadGlow = state.progressHeadGlow,
                    thumbStyle = state.thumbStyle,
                    primaryColor = plan.progressBar.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.primaryColor,
                    secondaryColor = state.secondaryColor,
                    playing = state.isPlaying,
                    durationMs = state.track.durationMs,
                    positionMs = state.positionMs,
                    onSeek = state.onSeek,
                    trackHeightPx = plan.progressTrackHeightPx,
                    thumbScale = plan.progressThumbScale,
                    customTrackColor = plan.progressBar.resolvedSecondaryColor(backgroundIsDark)?.let(::Color),
                    customThumbBitmap = customThumbBmp,
                    interactive = !canvasMode,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (plan.elapsedTime.visible) {
            Box(
                modifier = Modifier.placeSlot(plan.elapsedTime),
                contentAlignment = gravityToAlignment(plan.elapsedTime.gravity),
            ) {
                Text(
                    text = state.elapsedText,
                    fontSize = pxToSp(plan.elapsedTime.textSizePx, 12.sp),
                    fontWeight = resolveFontWeight(plan.elapsedTime.fontWeight, FontWeight.Normal),
                    fontFamily = resolveFontFamily(plan.elapsedTime.fontFamily),
                    color = plan.elapsedTime.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.secondaryColor,
                    maxLines = 1,
                    modifier = Modifier.applyMarquee(plan.elapsedTime.marquee),
                )
            }
        }
        if (plan.totalTime.visible) {
            Box(
                modifier = Modifier.placeSlot(plan.totalTime),
                contentAlignment = gravityToAlignment(plan.totalTime.gravity),
            ) {
                Text(
                    text = state.track.durationText,
                    fontSize = pxToSp(plan.totalTime.textSizePx, 12.sp),
                    fontWeight = resolveFontWeight(plan.totalTime.fontWeight, FontWeight.Normal),
                    fontFamily = resolveFontFamily(plan.totalTime.fontFamily),
                    color = plan.totalTime.resolvedTintColor(backgroundIsDark)?.let(::Color) ?: state.secondaryColor,
                    maxLines = 1,
                    modifier = Modifier.applyMarquee(plan.totalTime.marquee),
                )
            }
        }

        val slotTypes = listOf(
            PreviewActionSlot.CUSTOM_FAV,
            PreviewActionSlot.PREV,
            PreviewActionSlot.PLAY_PAUSE,
            PreviewActionSlot.NEXT,
            if (plan.action4AsDeviceSwitch) PreviewActionSlot.COLOROS_SEAMLESS else PreviewActionSlot.CUSTOM_LYRIC,
        )
        plan.actions.forEachIndexed { index, frame ->
            if (frame.visible) {
                val wDp = with(density) { frame.rect.width().coerceAtLeast(1f).toDp() }
                val hDp = with(density) { frame.rect.height().coerceAtLeast(1f).toDp() }
                val iconScale = frame.iconScale ?: 1.0f
                val iconDp = with(density) {
                    (40f * plan.unitPx * iconScale)
                        .coerceAtMost(minOf(frame.rect.width(), frame.rect.height()) * 0.92f)
                        .coerceAtLeast(8f)
                        .toDp()
                }
                val activeAssetId = if (index == 2 && state.isPlaying && frame.secondaryAssetId != null) {
                    frame.secondaryAssetId
                } else {
                    frame.customAssetId
                }
                val customActionBmp = remember(activeAssetId) {
                    MediaCustomAssetStore.loadBitmapFromContext(context, activeAssetId)
                }
                Box(
                    modifier = Modifier
                        .placeSlot(frame)
                        .alpha(if (frame.visible) 1f else 0f)
                ) {
                    ActionButtonSlot(
                        slot = slotTypes[index],
                        state = state,
                        width = wDp,
                        height = hDp,
                        iconSize = iconDp,
                        customTintColor = frame.resolvedTintColor(backgroundIsDark)?.let(::Color),
                        customBitmap = customActionBmp,
                    )
                }
            }
        }

        if (showLayoutBounds || showLayoutGrid || onSelectElement != null) {
            PreviewLayoutBoundsOverlay(
                activeSpec = activeSpec,
                plan = plan,
                canvasMode = canvasMode,
                showAllBounds = showLayoutBounds,
                showGrid = showLayoutGrid,
                selectedElement = selectedElement,
                selectedElements = selectedElements,
                onSelectElement = onSelectElement,
                onLongSelectElement = onLongSelectElement,
                onDragElementStart = onDragElementStart,
                onDragElement = onDragElement,
                onDragElementEnd = onDragElementEnd,
                onResizeElementStart = onResizeElementStart,
                onResizeElement = onResizeElement,
                onResizeElementEnd = onResizeElementEnd,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun slotFrameOf(plan: MediaCardLayoutPlan, element: MediaLayoutElement): MediaSlotFrame? = when (element) {
    MediaLayoutElement.CANVAS -> null
    MediaLayoutElement.ALBUM_ART -> plan.albumArt
    MediaLayoutElement.TITLE -> plan.title
    MediaLayoutElement.ARTIST -> plan.artist
    MediaLayoutElement.SEAMLESS -> plan.seamless
    MediaLayoutElement.PROGRESS_BAR -> plan.progressBar
    MediaLayoutElement.ELAPSED_TIME -> plan.elapsedTime
    MediaLayoutElement.TOTAL_TIME -> plan.totalTime
    MediaLayoutElement.APP_NAME -> plan.miuiAppName
    MediaLayoutElement.APP_ICON -> plan.pixelAppIcon
    MediaLayoutElement.MUSIC_WAVE -> plan.musicWave
    MediaLayoutElement.ACTION_0 -> plan.actions.getOrNull(0)
    MediaLayoutElement.ACTION_1 -> plan.actions.getOrNull(1)
    MediaLayoutElement.ACTION_2 -> plan.actions.getOrNull(2)
    MediaLayoutElement.ACTION_3 -> plan.actions.getOrNull(3)
    MediaLayoutElement.ACTION_4 -> plan.actions.getOrNull(4)
}

private fun hitTestElement(
    offset: Offset,
    plan: MediaCardLayoutPlan,
    touchSlopPx: Float,
    preferElement: MediaLayoutElement? = null,
): MediaLayoutElement {
    val candidates = buildList {
        fun addIfVisible(element: MediaLayoutElement, frame: MediaSlotFrame) {
            if (!frame.visible || frame.visibility != View.VISIBLE) return
            val r = frame.rect
            if (r.width() <= 1f || r.height() <= 1f) return
            if (
                offset.x >= r.left - touchSlopPx &&
                offset.x <= r.right + touchSlopPx &&
                offset.y >= r.top - touchSlopPx &&
                offset.y <= r.bottom + touchSlopPx
            ) {
                add(element to (r.width() * r.height()))
            }
        }
        addIfVisible(MediaLayoutElement.ALBUM_ART, plan.albumArt)
        addIfVisible(MediaLayoutElement.TITLE, plan.title)
        addIfVisible(MediaLayoutElement.ARTIST, plan.artist)
        addIfVisible(MediaLayoutElement.SEAMLESS, plan.seamless)
        addIfVisible(MediaLayoutElement.PROGRESS_BAR, plan.progressBar)
        addIfVisible(MediaLayoutElement.ELAPSED_TIME, plan.elapsedTime)
        addIfVisible(MediaLayoutElement.TOTAL_TIME, plan.totalTime)
        addIfVisible(MediaLayoutElement.APP_NAME, plan.miuiAppName)
        addIfVisible(MediaLayoutElement.APP_ICON, plan.pixelAppIcon)
        addIfVisible(MediaLayoutElement.MUSIC_WAVE, plan.musicWave)
        val actionElements = listOf(
            MediaLayoutElement.ACTION_0,
            MediaLayoutElement.ACTION_1,
            MediaLayoutElement.ACTION_2,
            MediaLayoutElement.ACTION_3,
            MediaLayoutElement.ACTION_4,
        )
        plan.actions.forEachIndexed { idx, frame ->
            addIfVisible(actionElements[idx], frame)
        }
    }
    if (candidates.isEmpty()) return MediaLayoutElement.CANVAS
    if (preferElement != null && preferElement != MediaLayoutElement.CANVAS) {
        if (candidates.any { it.first == preferElement }) return preferElement
    }
    return candidates.minBy { it.second }.first
}

@Composable
private fun PreviewLayoutBoundsOverlay(
    activeSpec: MediaCardLayoutSpec,
    plan: MediaCardLayoutPlan,
    canvasMode: Boolean,
    showAllBounds: Boolean,
    showGrid: Boolean,
    selectedElement: MediaLayoutElement?,
    selectedElements: Set<MediaLayoutElement>,
    onSelectElement: ((MediaLayoutElement) -> Unit)?,
    onLongSelectElement: ((MediaLayoutElement) -> Unit)?,
    onDragElementStart: ((MediaLayoutElement) -> Unit)?,
    onDragElement: ((MediaLayoutElement, Float, Float) -> Unit)?,
    onDragElementEnd: ((MediaLayoutElement) -> Unit)?,
    onResizeElementStart: ((MediaLayoutElement) -> Unit)?,
    onResizeElement: ((MediaLayoutElement, Float, Float) -> Unit)?,
    onResizeElementEnd: ((MediaLayoutElement) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val touchSlopPx = with(density) { 4.dp.toPx() }
    val handleHitRadiusPx = with(density) { 18.dp.toPx() }
    val latestPlan by rememberUpdatedState(plan)
    val latestCanvasMode by rememberUpdatedState(canvasMode)
    val latestShowAllBounds by rememberUpdatedState(showAllBounds)
    val latestSelected by rememberUpdatedState(selectedElement)
    val latestSelectedSet by rememberUpdatedState(selectedElements)
    val latestOnSelect by rememberUpdatedState(onSelectElement)
    val latestOnLongSelect by rememberUpdatedState(onLongSelectElement)
    val latestOnDragStart by rememberUpdatedState(onDragElementStart)
    val latestOnDrag by rememberUpdatedState(onDragElement)
    val latestOnDragEnd by rememberUpdatedState(onDragElementEnd)
    val latestOnResizeStart by rememberUpdatedState(onResizeElementStart)
    val latestOnResize by rememberUpdatedState(onResizeElement)
    val latestOnResizeEnd by rememberUpdatedState(onResizeElementEnd)
    var draggingElement by remember { mutableStateOf<MediaLayoutElement?>(null) }
    var resizingElement by remember { mutableStateOf<MediaLayoutElement?>(null) }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            isFakeBoldText = true
        }
    }
    val badgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    val interactiveModifier = if (onSelectElement != null) {
        modifier.pointerInput(touchSlopPx, handleHitRadiusPx) {
            awaitEachGesture {
                val down = awaitFirstDown(
                    requireUnconsumed = false,
                    pass = PointerEventPass.Initial,
                )
                val startPos = down.position
                val pointerId = down.id
                val currentSel = latestSelected
                val inCanvasMode = latestCanvasMode

                // 1. 缩放手柄命中检测（多选状态下不显示也不响应角标缩放）
                val selectedFrame = currentSel?.let { slotFrameOf(latestPlan, it) }
                val isMultiSelected = latestSelectedSet.size > 1
                if (
                    !isMultiSelected &&
                    (inCanvasMode || latestShowAllBounds) &&
                    currentSel != null &&
                    currentSel != MediaLayoutElement.CANVAS &&
                    selectedFrame != null &&
                    selectedFrame.visible &&
                    selectedFrame.visibility == View.VISIBLE &&
                    latestOnResize != null
                ) {
                    val handleCenter = Offset(selectedFrame.rect.right, selectedFrame.rect.bottom)
                    if ((startPos - handleCenter).getDistance() <= handleHitRadiusPx) {
                        down.consume()
                        resizingElement = currentSel
                        latestOnResizeStart?.invoke(currentSel)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) break
                                event.changes.forEach { it.consume() }
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    val unit = latestPlan.unitPx.coerceAtLeast(0.5f)
                                    latestOnResize?.invoke(currentSel, delta.x / unit, delta.y / unit)
                                }
                            }
                        } finally {
                            resizingElement = null
                            latestOnResizeEnd?.invoke(currentSel)
                        }
                        return@awaitEachGesture
                    }
                }

                // 在非画布模式下先消费 down；画布模式下等待判定是否为双指缩放，不提前锁死多指手势
                if (!inCanvasMode) {
                    down.consume()
                }

                val longPressTimeout = viewConfiguration.longPressTimeoutMillis.coerceAtMost(320L)
                val touchSlop = viewConfiguration.touchSlop
                val allowDirectDrag = inCanvasMode && latestOnDrag != null
                val allowLongPressDrag = !inCanvasMode && latestShowAllBounds && latestOnDrag != null
                val allowLongPressMultiSelect =
                    (inCanvasMode || !latestShowAllBounds) &&
                        latestOnLongSelect != null &&
                        latestSelectedSet.isNotEmpty()
                val listenLongPress = allowLongPressDrag || allowLongPressMultiSelect

                var longPressed = false
                var movedBeyondSlop = false
                var released = false
                var multiTouchDetected = false
                var firstMoveDelta = Offset.Zero
                var firstMoveChange: androidx.compose.ui.input.pointer.PointerInputChange? = null

                val deadline = System.currentTimeMillis() + longPressTimeout
                while (!released && !longPressed && !movedBeyondSlop && !multiTouchDetected) {
                    val remaining = if (listenLongPress) deadline - System.currentTimeMillis() else 60_000L
                    if (listenLongPress && remaining <= 0L) {
                        longPressed = true
                        break
                    }
                    val event = if (listenLongPress) {
                        withTimeoutOrNull(remaining) {
                            awaitPointerEvent(PointerEventPass.Initial)
                        }
                    } else {
                        awaitPointerEvent(PointerEventPass.Initial)
                    }
                    if (event == null) {
                        longPressed = true
                        break
                    }
                    if (event.changes.count { it.pressed } >= 2) {
                        multiTouchDetected = true
                        break
                    }
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        released = true
                        if (inCanvasMode) change.consume()
                        break
                    }
                    val dist = (change.position - startPos).getDistance()
                    if (dist > touchSlop) {
                        movedBeyondSlop = true
                        firstMoveDelta = change.position - startPos
                        firstMoveChange = change
                        break
                    }
                    if (!inCanvasMode) {
                        event.changes.forEach { it.consume() }
                    }
                }

                // 双指按下：立即让渡给外层 Procreate 画布进行双指缩放和平移
                if (multiTouchDetected) {
                    return@awaitEachGesture
                }

                if (released && !movedBeyondSlop) {
                    val hit = hitTestElement(startPos, latestPlan, touchSlopPx)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnSelect?.invoke(hit)
                    return@awaitEachGesture
                }

                // 画布拖动：仅当按下的组件已被选中时才允许拖动（未选中组件或空白处拖动交由外层画布平移）
                if (movedBeyondSlop && allowDirectDrag) {
                    val hit = hitTestElement(
                        offset = startPos,
                        plan = latestPlan,
                        touchSlopPx = touchSlopPx,
                        preferElement = latestSelected,
                    )
                    val isAlreadySelected = hit != MediaLayoutElement.CANVAS &&
                        (hit in latestSelectedSet || hit == latestSelected)
                    if (isAlreadySelected) {
                        firstMoveChange?.consume()
                        draggingElement = hit
                        latestOnDragStart?.invoke(hit)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val unit0 = latestPlan.unitPx.coerceAtLeast(0.5f)
                        if (firstMoveDelta != Offset.Zero) {
                            latestOnDrag?.invoke(hit, firstMoveDelta.x / unit0, firstMoveDelta.y / unit0)
                        }
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) break
                                event.changes.forEach { it.consume() }
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    val unit = latestPlan.unitPx.coerceAtLeast(0.5f)
                                    latestOnDrag?.invoke(hit, delta.x / unit, delta.y / unit)
                                }
                            }
                        } finally {
                            draggingElement = null
                            latestOnDragEnd?.invoke(hit)
                        }
                        return@awaitEachGesture
                    } else {
                        // 未命中已选中组件：不消费，交由外层画布自由平移
                        return@awaitEachGesture
                    }
                }

                if (longPressed && allowLongPressMultiSelect) {
                    val hit = hitTestElement(startPos, latestPlan, touchSlopPx)
                    if (hit != MediaLayoutElement.CANVAS && hit !in latestSelectedSet) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnLongSelect?.invoke(hit)
                    }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) break
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                    return@awaitEachGesture
                }

                if (longPressed && allowLongPressDrag) {
                    val hit = hitTestElement(
                        offset = startPos,
                        plan = latestPlan,
                        touchSlopPx = touchSlopPx,
                        preferElement = latestSelected,
                    )
                    if (hit != MediaLayoutElement.CANVAS) {
                        draggingElement = hit
                        latestOnDragStart?.invoke(hit)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnSelect?.invoke(hit)
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) break
                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    val unit = latestPlan.unitPx.coerceAtLeast(0.5f)
                                    latestOnDrag?.invoke(hit, delta.x / unit, delta.y / unit)
                                }
                            }
                        } finally {
                            draggingElement = null
                            latestOnDragEnd?.invoke(hit)
                        }
                        return@awaitEachGesture
                    }
                }

                if (!released && !inCanvasMode) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
        }
    } else {
        modifier
    }

    val highlightedSet = remember(resizingElement, draggingElement, selectedElement, selectedElements) {
        when {
            resizingElement != null -> setOf(resizingElement!!)
            draggingElement != null && draggingElement !in selectedElements -> setOf(draggingElement!!)
            selectedElements.isNotEmpty() -> selectedElements
            selectedElement != null -> setOf(selectedElement)
            else -> emptySet()
        }
    }
    val isMultiSelectActive = selectedElements.size > 1
    val primaryHighlight = if (isMultiSelectActive) {
        null
    } else {
        resizingElement ?: draggingElement ?: selectedElement
    }
    val (snapCenterX, snapCenterY) = if (draggingElement != null) {
        activeSpec.isCenterAligned(draggingElement!!)
    } else {
        false to false
    }

    Canvas(modifier = interactiveModifier) {
        val strokePx = 1.dp.toPx()
        val handleRadiusPx = 3.5.dp.toPx()
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
        val gridLineColor = Color(0x30FFFFFF)
        val gridShadowColor = Color(0x18000000)
        val guideColor = Color(0x78FFFFFF)
        val guideShadow = Color(0x40000000)

        // 卡片内部网格与静态横竖中心线统一归属「显示网格」功能
        val cx = size.width / 2f
        val cy = size.height / 2f
        if (showGrid) {
            val stepPx = (20f * plan.unitPx).coerceAtLeast(10.dp.toPx())
            val gridStroke = 0.6.dp.toPx()
            var offset = stepPx
            while (offset < cx) {
                drawLine(gridShadowColor, Offset(cx - offset, 0f), Offset(cx - offset, size.height), gridStroke * 1.4f)
                drawLine(gridLineColor, Offset(cx - offset, 0f), Offset(cx - offset, size.height), gridStroke)
                drawLine(gridShadowColor, Offset(cx + offset, 0f), Offset(cx + offset, size.height), gridStroke * 1.4f)
                drawLine(gridLineColor, Offset(cx + offset, 0f), Offset(cx + offset, size.height), gridStroke)
                offset += stepPx
            }
            offset = stepPx
            while (offset < cy) {
                drawLine(gridShadowColor, Offset(0f, cy - offset), Offset(size.width, cy - offset), gridStroke * 1.4f)
                drawLine(gridLineColor, Offset(0f, cy - offset), Offset(size.width, cy - offset), gridStroke)
                drawLine(gridShadowColor, Offset(0f, cy + offset), Offset(size.width, cy + offset), gridStroke * 1.4f)
                drawLine(gridLineColor, Offset(0f, cy + offset), Offset(size.width, cy + offset), gridStroke)
                offset += stepPx
            }
        }

        // 静态中心虚线仅随「显示网格」显示；拖动对齐中心时仍自动亮起动态青色对齐线
        if (showGrid || (canvasMode && snapCenterX)) {
            drawLine(
                color = if (snapCenterX) Color(0xCC29B6F6) else guideShadow,
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = strokePx * 1.4f,
                pathEffect = if (snapCenterX) null else dashEffect
            )
            drawLine(
                color = if (snapCenterX) Color(0xFF80D8FF) else guideColor,
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = strokePx,
                pathEffect = if (snapCenterX) null else dashEffect
            )
        }
        if (showGrid || (canvasMode && snapCenterY)) {
            drawLine(
                color = if (snapCenterY) Color(0xCC29B6F6) else guideShadow,
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = strokePx * 1.4f,
                pathEffect = if (snapCenterY) null else dashEffect
            )
            drawLine(
                color = if (snapCenterY) Color(0xFF80D8FF) else guideColor,
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = strokePx,
                pathEffect = if (snapCenterY) null else dashEffect
            )
        }

        labelPaint.textSize = 8.sp.toPx()
        val padH = 2.5.dp.toPx()
        val padV = 1.dp.toPx()
        val badgeRadius = 2.dp.toPx()
        val fontMetrics = labelPaint.fontMetrics
        val textHeight = fontMetrics.descent - fontMetrics.ascent

        val hasSelectedComponent = highlightedSet.any { it != MediaLayoutElement.CANVAS }
        val neutralGray = Color(0xFF9E9E9E)

        fun brighten(c: Color): Color = Color(
            red = (c.red + (1f - c.red) * 0.35f).coerceIn(0f, 1f),
            green = (c.green + (1f - c.green) * 0.35f).coerceIn(0f, 1f),
            blue = (c.blue + (1f - c.blue) * 0.35f).coerceIn(0f, 1f),
            alpha = 1f,
        )

        fun drawSlotBox(
            element: MediaLayoutElement,
            frame: MediaSlotFrame,
            label: String,
            color: Color,
            drawSelectedPass: Boolean,
        ) {
            if (!frame.visible || frame.visibility == View.GONE) return
            val isSelected = element in highlightedSet
            if (isSelected != drawSelectedPass) return
            if (!showAllBounds && !isSelected) return
            val r = frame.rect
            val w = r.width()
            val h = r.height()
            if (w <= 1f || h <= 1f) return

            val topLeft = Offset(r.left, r.top)
            val boxSize = Size(w, h)

            if (!showAllBounds) {
                // 未开启边界预览时：画布模式用高可见度亮蓝细框 + 右下角缩放手柄；非画布模式维持中性灰细框
                val boxColor = if (canvasMode) Color(0xFF40C4FF) else neutralGray
                drawRect(
                    color = boxColor.copy(alpha = 0.90f),
                    topLeft = topLeft,
                    size = boxSize,
                    style = Stroke(width = strokePx)
                )
                if (canvasMode && element == primaryHighlight && onResizeElement != null) {
                    val handlePt = Offset(r.right, r.bottom)
                    drawCircle(color = Color.White, radius = handleRadiusPx * 1.15f, center = handlePt)
                    drawCircle(
                        color = boxColor,
                        radius = handleRadiusPx * 1.15f,
                        center = handlePt,
                        style = Stroke(width = strokePx * 1.2f)
                    )
                }
                return
            }

            // 开启边界预览时：选中不变粗（保持同 1dp 细线），仅提高明度与亮度
            val drawColor = if (isSelected) brighten(color) else color
            val fillAlpha = when {
                isSelected -> 0.22f
                hasSelectedComponent -> 0.05f
                else -> 0.11f
            }
            val borderAlpha = when {
                isSelected -> 1.0f
                hasSelectedComponent -> 0.38f
                else -> 0.78f
            }

            drawRect(color = drawColor.copy(alpha = fillAlpha), topLeft = topLeft, size = boxSize)
            drawRect(
                color = drawColor.copy(alpha = borderAlpha),
                topLeft = topLeft,
                size = boxSize,
                style = Stroke(width = strokePx)
            )

            if (element == primaryHighlight && onResizeElement != null) {
                val handlePt = Offset(r.right, r.bottom)
                drawCircle(color = Color.White, radius = handleRadiusPx, center = handlePt)
                drawCircle(
                    color = drawColor,
                    radius = handleRadiusPx,
                    center = handlePt,
                    style = Stroke(width = strokePx)
                )
            }

            drawIntoCanvas { canvas ->
                val textW = labelPaint.measureText(label)
                val badgeW = textW + padH * 2f
                val badgeH = textHeight + padV * 2f
                val bx = r.left.coerceIn(0f, (size.width - badgeW).coerceAtLeast(0f))
                val by = r.top.coerceIn(0f, (size.height - badgeH).coerceAtLeast(0f))
                badgePaint.color = drawColor.copy(alpha = if (isSelected) 0.98f else if (hasSelectedComponent) 0.45f else 0.82f).toArgb()
                canvas.nativeCanvas.drawRoundRect(
                    bx,
                    by,
                    bx + badgeW,
                    by + badgeH,
                    badgeRadius,
                    badgeRadius,
                    badgePaint
                )
                canvas.nativeCanvas.drawText(
                    label,
                    bx + padH,
                    by + padV - fontMetrics.ascent,
                    labelPaint
                )
            }
        }

        val seamlessLabel = when (plan.seamlessRole) {
            MediaSeamlessRole.APP_ICON,
            MediaSeamlessRole.APP_IDENTITY -> "App"
            else -> "Device"
        }
        val actionElements = listOf(
            MediaLayoutElement.ACTION_0,
            MediaLayoutElement.ACTION_1,
            MediaLayoutElement.ACTION_2,
            MediaLayoutElement.ACTION_3,
            MediaLayoutElement.ACTION_4,
        )

        listOf(false, true).forEach { selectedPass ->
            drawSlotBox(MediaLayoutElement.ALBUM_ART, plan.albumArt, "Cover", Color(0xFF29B6F6), selectedPass)
            drawSlotBox(MediaLayoutElement.TITLE, plan.title, "Title", Color(0xFF66BB6A), selectedPass)
            drawSlotBox(MediaLayoutElement.ARTIST, plan.artist, "Artist", Color(0xFF26A69A), selectedPass)
            drawSlotBox(MediaLayoutElement.SEAMLESS, plan.seamless, seamlessLabel, Color(0xFFFFA726), selectedPass)
            drawSlotBox(MediaLayoutElement.PROGRESS_BAR, plan.progressBar, "Seek", Color(0xFFAB47BC), selectedPass)
            drawSlotBox(MediaLayoutElement.ELAPSED_TIME, plan.elapsedTime, "T0", Color(0xFFEC407A), selectedPass)
            drawSlotBox(MediaLayoutElement.TOTAL_TIME, plan.totalTime, "T1", Color(0xFFEC407A), selectedPass)
            drawSlotBox(MediaLayoutElement.APP_NAME, plan.miuiAppName, "App", Color(0xFF26C6DA), selectedPass)
            drawSlotBox(MediaLayoutElement.APP_ICON, plan.pixelAppIcon, "App", Color(0xFF26C6DA), selectedPass)
            drawSlotBox(MediaLayoutElement.MUSIC_WAVE, plan.musicWave, "Wave", Color(0xFF26C6DA), selectedPass)
            plan.actions.forEachIndexed { idx, frame ->
                val isPlay = idx == 2
                drawSlotBox(
                    element = actionElements[idx],
                    frame = frame,
                    label = if (isPlay) "Play" else "A$idx",
                    color = if (isPlay) Color(0xFFFF7043) else Color(0xFFFBC02D),
                    drawSelectedPass = selectedPass,
                )
            }
        }
    }
}

internal fun resolveMediaPreviewCardWidth(
    screenWidthDp: Int,
    screenHeightDp: Int,
    isIsland: Boolean,
): Dp {
    val isLandscape = screenWidthDp > screenHeightDp
    val widthDp = if (isLandscape) {
        val ratio = if (isIsland) 0.52f else 0.56f
        val maxW = if (isIsland) 420f else 460f
        minOf(maxW, screenWidthDp * ratio).coerceAtLeast(320f)
    } else {
        minOf(360f, screenWidthDp - 24f).coerceAtLeast(240f)
    }
    return widthDp.dp
}

private fun gravityToAlignment(gravity: Int?): Alignment {
    val horizontal = (gravity ?: Gravity.CENTER) and Gravity.HORIZONTAL_GRAVITY_MASK
    return when (horizontal) {
        Gravity.START, Gravity.LEFT -> Alignment.CenterStart
        Gravity.END, Gravity.RIGHT -> Alignment.CenterEnd
        else -> Alignment.Center
    }
}

@Composable
private fun PreviewMusicWaveIcon(
    color: Color,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = if (playing) {
        val transition = rememberInfiniteTransition(label = "preview_music_wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_phase",
        ).value
    } else {
        0f
    }
    val baseFractions = listOf(0.45f, 0.85f, 0.60f, 0.38f)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        baseFractions.forEachIndexed { idx, base ->
            val frac = if (playing) {
                (0.28f + 0.68f * ((sin(phase + idx * 1.4f) + 1f) * 0.5f)).coerceIn(0.22f, 0.96f)
            } else {
                base * 0.55f
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(fraction = frac)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

private data class MediaCardRenderState(
    val track: MediaPreviewTrack,
    val imageTrack: MediaPreviewTrack,
    val primaryColor: Color,
    val secondaryColor: Color,
    val isPlaying: Boolean,
    val positionMs: Int,
    val onSeek: (Int) -> Unit,
    val albumRotation: Float,
    val endlessRotation: Float,
    val prevClickCount: Int,
    val nextClickCount: Int,
    val onPrevClick: () -> Unit,
    val onPlayPauseClick: () -> Unit,
    val onNextClick: () -> Unit,
    val showShadow: Boolean,
    val coverStyle: Int,
    val hideCoverSource: Boolean,
    val waveProgress: Boolean,
    val progressHeadGlow: Boolean,
    val thumbStyle: ThumbStyle
) {
    val elapsedText: String
        get() = PreviewMediaStyleConfig.formatTimeMs(positionMs)
}

@Composable
private fun PreviewAlbumArt(
    state: MediaCardRenderState,
    width: Dp,
    height: Dp,
    cornerRadius: Dp = 10.dp,
    sourceSize: Dp = 14.dp,
    sourceMargin: Dp = 4.dp,
    contentScaleFactor: Float = 1f,
) {
    val isCircle = state.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_CIRCLE ||
        state.coverStyle == RootConstants.NOTIFICATION_MEDIA_COVER_STYLE_ROTATING_CIRCLE
    val safeCorner = cornerRadius.coerceAtMost(minOf(width, height) * 0.5f)
    val albumCoverWithIconShape = remember(sourceSize, sourceMargin) {
        object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density
            ): Outline {
                val path = Path()
                path.addOval(Rect(0f, 0f, size.width, size.height))
                val padding = with(density) { sourceMargin.toPx() }
                val iconSize = with(density) { sourceSize.toPx() }
                val iconCorner = with(density) { (sourceSize * 0.28f).toPx() }
                val iconRect = Rect(
                    left = size.width - padding - iconSize,
                    top = size.height - padding - iconSize,
                    right = size.width - padding,
                    bottom = size.height - padding
                )
                path.addRoundRect(
                    RoundRect(iconRect, CornerRadius(iconCorner, iconCorner))
                )
                return Outline.Generic(path)
            }
        }
    }

    val clipShape = if (isCircle) CircleShape else RoundedCornerShape(safeCorner)
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .albumArtFlip(
                rotationYValue = state.albumRotation,
                shape = if (isCircle) {
                    if (state.hideCoverSource) CircleShape else albumCoverWithIconShape
                } else {
                    RoundedCornerShape(safeCorner)
                },
                shadowElevation = if (state.showShadow) 8.dp else 0.dp
            )
    ) {
        val imgModifier = Modifier
            .fillMaxSize()
            .clip(clipShape)
            .graphicsLayer(
                rotationZ = state.endlessRotation,
                scaleX = contentScaleFactor.coerceIn(0.25f, 2.5f),
                scaleY = contentScaleFactor.coerceIn(0.25f, 2.5f),
            )
        Image(
            painter = painterResource(state.imageTrack.coverRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = imgModifier,
        )

        if (!state.hideCoverSource) {
            Image(
                painter = painterResource(R.drawable.media_app_icon),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = sourceMargin, bottom = sourceMargin)
                    .size(sourceSize)
                    .clip(RoundedCornerShape((sourceSize * 0.28f).coerceAtLeast(2.dp)))
            )
        }
    }
}

@Composable
private fun AppIconBadge(
    size: Dp,
    customBitmap: Bitmap? = null,
    tintColor: Color? = null,
) {
    if (customBitmap != null && !customBitmap.isRecycled) {
        Image(
            bitmap = customBitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = tintColor?.let { ColorFilter.tint(it) },
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
        )
    } else {
        Image(
            painter = painterResource(R.drawable.media_app_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = tintColor?.let { ColorFilter.tint(it) },
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun TitleText(
    text: String,
    color: Color,
    fontSize: TextUnit = 18.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    fontFamily: FontFamily? = null,
    modifier: Modifier = Modifier
) {
    Text(
        modifier = modifier,
        text = text,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun ArtistText(
    text: String,
    color: Color,
    fontSize: TextUnit = 12.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    fontFamily: FontFamily? = null,
    modifier: Modifier = Modifier
) {
    Text(
        modifier = modifier,
        text = text,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SeamlessButton(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    customBitmap: Bitmap? = null,
    explicitTintColor: Color? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        if (customBitmap != null && !customBitmap.isRecycled) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = explicitTintColor?.let { ColorFilter.tint(it) },
                modifier = Modifier.size(size)
            )
        } else {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_media_seamless),
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = tint
            )
        }
    }
}

private enum class PreviewActionSlot {
    CUSTOM_FAV,
    PREV,
    PLAY_PAUSE,
    NEXT,
    CUSTOM_LYRIC,
    COLOROS_SEAMLESS
}

@Composable
private fun ActionButtonSlot(
    slot: PreviewActionSlot,
    state: MediaCardRenderState,
    width: Dp,
    height: Dp,
    iconSize: Dp,
    customTintColor: Color? = null,
    customBitmap: Bitmap? = null,
) {
    val resolvedTint = customTintColor ?: state.primaryColor
    if (customBitmap != null && !customBitmap.isRecycled) {
        val clickAction = when (slot) {
            PreviewActionSlot.PREV -> state.onPrevClick
            PreviewActionSlot.PLAY_PAUSE -> state.onPlayPauseClick
            PreviewActionSlot.NEXT -> state.onNextClick
            else -> ({})
        }
        Box(
            modifier = Modifier
                .size(width, height)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = clickAction
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = customTintColor?.let { ColorFilter.tint(it) },
                modifier = Modifier.size(iconSize)
            )
        }
        return
    }

    when (slot) {
        PreviewActionSlot.CUSTOM_FAV -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_media_fav),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = resolvedTint
                )
            }
        }

        PreviewActionSlot.CUSTOM_LYRIC -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_media_lyric),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = resolvedTint
                )
            }
        }

        PreviewActionSlot.COLOROS_SEAMLESS -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_media_seamless),
                    contentDescription = null,
                    modifier = Modifier.size((iconSize.value * 0.78f).dp),
                    tint = resolvedTint
                )
            }
        }

        PreviewActionSlot.PREV -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state.onPrevClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { context ->
                        ImageView(context).apply {
                            setImageResource(R.drawable.ic_media_prev)
                        }
                    },
                    update = { view ->
                        view.setColorFilter(resolvedTint.toArgb())
                        val lastAnim = view.tag as? Int ?: 0
                        if (state.prevClickCount > lastAnim) {
                            view.tag = state.prevClickCount
                            (view.drawable as? AnimatedVectorDrawable)?.apply {
                                stop()
                                start()
                            }
                        }
                    },
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        PreviewActionSlot.PLAY_PAUSE -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state.onPlayPauseClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { context ->
                        ImageView(context).apply {
                            tag = state.isPlaying
                            setImageResource(
                                if (state.isPlaying) R.drawable.ic_media_play else R.drawable.ic_media_pause
                            )
                        }
                    },
                    update = { view ->
                        view.setColorFilter(resolvedTint.toArgb())
                        val lastAnim = view.tag as? Boolean
                        if (lastAnim != state.isPlaying) {
                            view.tag = state.isPlaying
                            view.setImageResource(
                                if (state.isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
                            )
                            if (lastAnim != null) {
                                (view.drawable as? AnimatedVectorDrawable)?.start()
                            }
                        }
                    },
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        PreviewActionSlot.NEXT -> {
            Box(
                modifier = Modifier
                    .size(width, height)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state.onNextClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { context ->
                        ImageView(context).apply {
                            setImageResource(R.drawable.ic_media_next)
                        }
                    },
                    update = { view ->
                        view.setColorFilter(resolvedTint.toArgb())
                        val lastAnim = view.tag as? Int ?: 0
                        if (state.nextClickCount > lastAnim) {
                            view.tag = state.nextClickCount
                            (view.drawable as? AnimatedVectorDrawable)?.apply {
                                stop()
                                start()
                            }
                        }
                    },
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

private val PREVIEW_CARD_HEIGHT = 175.dp
private val ISLAND_PREVIEW_CARD_HEIGHT = 168.dp
private const val INITIAL_PREVIEW_POSITION_MS = 75_000

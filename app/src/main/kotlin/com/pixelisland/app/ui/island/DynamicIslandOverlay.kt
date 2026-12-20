package com.pixelisland.app.ui.island

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.data.resolvePrimaryAndSecondary
import com.pixelisland.app.model.ActivePillKind
import com.pixelisland.app.model.BluetoothDeviceKind
import com.pixelisland.app.model.CallState
import com.pixelisland.app.model.IslandAction
import com.pixelisland.app.model.IslandPresentationMode
import com.pixelisland.app.model.IslandSettings
import com.pixelisland.app.model.IslandUiState
import com.pixelisland.app.model.MediaState
import com.pixelisland.app.model.NotificationAlert
import com.pixelisland.app.model.SystemEventState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val IslandBlack = Color(0xFF000000)
private val CallAnswerGreen = Color(0xFF2E9E52)
private val CallHangupRed = Color(0xFFE53935)
private const val AUTO_COLLAPSE_DELAY_MS = 2_500L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicIslandOverlay(
    modifier: Modifier = Modifier,
    isInAppPreview: Boolean = false,
    isDarkTheme: Boolean = isSystemInDarkTheme()
) {
    val state by IslandStateRepository.uiState.collectAsState()
    val settings by IslandStateRepository.settings.collectAsState()
    val resolved = resolvePrimaryAndSecondary(state, settings)

    val isVisible = resolved.primary != ActivePillKind.NONE && state.mode != IslandPresentationMode.HIDDEN
    val isExpanded = isVisible && state.mode == IslandPresentationMode.EXPANDED

    // Retain last active snapshot while retracting into the camera punch-hole for a seamless exit animation.
    var lastKind by remember { mutableStateOf(ActivePillKind.NONE) }
    var lastCall by remember { mutableStateOf<CallState?>(null) }
    var lastSystemEvent by remember { mutableStateOf<SystemEventState?>(null) }
    var lastMedia by remember { mutableStateOf<MediaState?>(null) }
    var lastNotification by remember { mutableStateOf<NotificationAlert?>(null) }

    LaunchedEffect(isVisible, resolved.primary, state.call, state.systemEvent, state.media, state.notification) {
        if (isVisible) {
            lastKind = resolved.primary
            state.call?.let { lastCall = it }
            state.systemEvent?.let { lastSystemEvent = it }
            state.media?.let { lastMedia = it }
            state.notification?.let { lastNotification = it }
        }
    }

    val displayKind = if (isVisible) resolved.primary else lastKind
    val displayCall = if (isVisible) state.call else lastCall
    val displaySystemEvent = if (isVisible) state.systemEvent else lastSystemEvent
    val displayMedia = if (isVisible) state.media else lastMedia
    val displayNotification = if (isVisible) state.notification else lastNotification

    var isDraggingMediaSlider by remember { mutableStateOf(false) }

    // Auto-collapse expanded card after 2.5s of inactivity (except while an incoming call is ringing or scrubbing).
    LaunchedEffect(isExpanded, state.lastInteractionNonce, isDraggingMediaSlider, resolved.primary, state.call?.isIncoming) {
        if (isExpanded && !isDraggingMediaSlider) {
            val isRingingIncomingCall = resolved.primary == ActivePillKind.CALL && state.call?.isIncoming == true
            if (!isRingingIncomingCall) {
                delay(AUTO_COLLAPSE_DELAY_MS)
                IslandStateRepository.collapse()
            }
        }
    }

    // Mirror the unified transient TTL inside the in-app preview mode so previews behave identically.
    if (isInAppPreview) {
        LaunchedEffect(
            resolved.primary,
            state.mode,
            state.systemEvent?.timestamp,
            state.notification?.key,
            state.transientWasExpanded
        ) {
            if (state.mode != IslandPresentationMode.COMPACT) return@LaunchedEffect
            when (resolved.primary) {
                ActivePillKind.SYSTEM_EVENT -> {
                    val ts = state.systemEvent?.timestamp ?: return@LaunchedEffect
                    delay(if (state.transientWasExpanded) 1_000L else 3_500L)
                    IslandStateRepository.clearSystemEvent(timestamp = ts)
                }
                ActivePillKind.NOTIFICATION -> {
                    val key = state.notification?.key ?: return@LaunchedEffect
                    delay(if (state.transientWasExpanded) 1_000L else settings.notificationDurationSec * 1_000L)
                    IslandStateRepository.clearNotification(key = key)
                }
                else -> Unit
            }
        }
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val colorScheme = MaterialTheme.colorScheme

    // Pure-black minimized pill always uses the bright dark-mode Material You primary of the user's Pixel theme.
    val compactAccent = remember(context, colorScheme.primary, state.themeRevision) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context).primary
            } else {
                colorScheme.primary
            }
        } catch (_: Exception) {
            colorScheme.primary
        }
    }

    val compactTertiary = remember(context, colorScheme.tertiary, state.themeRevision) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context).tertiary
            } else {
                colorScheme.tertiary
            }
        } catch (_: Exception) {
            colorScheme.tertiary
        }
    }

    val expandedAccent = when (displayKind) {
        ActivePillKind.CALL -> if (displayCall?.isVideoCall == true) colorScheme.tertiary else colorScheme.primary
        else -> colorScheme.primary
    }

    val expandedOnAccent = when (displayKind) {
        ActivePillKind.CALL -> if (displayCall?.isVideoCall == true) colorScheme.onTertiary else colorScheme.onPrimary
        else -> colorScheme.onPrimary
    }

    val expandedOnSurface = colorScheme.onSurface
    val expandedOnSurfaceVariant = colorScheme.onSurfaceVariant
    val trackInactiveColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.20f)
    } else {
        colorScheme.onSurface.copy(alpha = 0.16f)
    }
    val controlContainerColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.14f)
    } else {
        colorScheme.onSurface.copy(alpha = 0.08f)
    }

    val opacity = settings.islandOpacity.coerceIn(0.65f, 0.98f)

    // Continuous morph progress driving the liquid camera-stemmed shape & Material You color bloom.
    val expandProgress by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = if (isExpanded) {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "expandProgress"
    )

    val expandedStop0 = if (isDarkTheme) {
        colorScheme.primaryContainer.copy(alpha = (opacity * 0.88f).coerceIn(0.48f, 0.94f))
    } else {
        colorScheme.primaryContainer.copy(alpha = (opacity * 0.95f).coerceIn(0.55f, 0.96f))
    }
    val expandedStop1 = if (isDarkTheme) {
        Color(0xFF06080D).copy(alpha = (opacity + 0.08f).coerceIn(0.72f, 0.98f))
    } else {
        colorScheme.surfaceContainerLowest.copy(alpha = (opacity + 0.06f).coerceIn(0.68f, 0.98f))
    }
    val expandedStop2 = if (isDarkTheme) {
        colorScheme.secondaryContainer.copy(alpha = (opacity * 0.84f).coerceIn(0.45f, 0.92f))
    } else {
        colorScheme.tertiaryContainer.copy(alpha = (opacity * 0.90f).coerceIn(0.55f, 0.94f))
    }

    val morphColorT = expandProgress.coerceIn(0f, 1f)
    val surfaceBrush = Brush.linearGradient(
        colors = listOf(
            lerp(IslandBlack, expandedStop0, morphColorT),
            lerp(IslandBlack, expandedStop1, morphColorT),
            lerp(IslandBlack, expandedStop2, morphColorT)
        )
    )

    val cameraHoleDp = remember(state.cutout, density, isInAppPreview) {
        if (isInAppPreview) {
            28.dp
        } else if (state.cutout.detected && state.cutout.widthPx > 0) {
            with(density) { state.cutout.widthPx.toDp() }.coerceIn(24.dp, 36.dp)
        } else {
            28.dp
        }
    }

    val cameraGapDp = remember(cameraHoleDp, isInAppPreview) {
        if (isInAppPreview) 28.dp else (cameraHoleDp + 8.dp)
    }

    // Neck drop pushes the expanded card body neatly BELOW the Pixel status bar clock & icons.
    val neckDropDp = if (isInAppPreview) 34.dp else 40.dp
    val neckWidthDp = if (isInAppPreview) 44.dp else (cameraHoleDp + 18.dp).coerceIn(44.dp, 54.dp)

    val targetHeight: Dp = when {
        !isVisible -> cameraHoleDp
        isExpanded -> when (displayKind) {
            ActivePillKind.MEDIA -> neckDropDp + 156.dp
            ActivePillKind.CALL -> neckDropDp + 144.dp
            ActivePillKind.NOTIFICATION -> neckDropDp + 132.dp
            ActivePillKind.SYSTEM_EVENT -> neckDropDp + 112.dp
            ActivePillKind.NONE -> cameraHoleDp
        }
        else -> settings.pillHeightDp.dp
    }

    val targetWidth: Dp = when {
        !isVisible -> cameraHoleDp
        isExpanded -> 352.dp
        else -> when (displayKind) {
            ActivePillKind.CALL -> 178.dp + cameraGapDp
            ActivePillKind.SYSTEM_EVENT -> 150.dp + cameraGapDp
            ActivePillKind.MEDIA -> 114.dp + cameraGapDp
            ActivePillKind.NOTIFICATION -> 182.dp + cameraGapDp
            ActivePillKind.NONE -> cameraHoleDp
        }
    }

    val targetCorner: Dp = when {
        !isVisible -> cameraHoleDp / 2f
        isExpanded -> 34.dp
        else -> settings.cornerRadiusDp.dp
    }

    val sizeAnimSpec = when {
        !isVisible -> spring<Dp>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
        isExpanded -> spring<Dp>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
        else -> spring<Dp>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = sizeAnimSpec,
        label = "islandWidth"
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = sizeAnimSpec,
        label = "islandHeight"
    )
    val animatedCorner by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "islandCorner"
    )

    val shellAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = if (isVisible) {
            tween(durationMillis = 70)
        } else {
            tween(durationMillis = 120, delayMillis = 180)
        },
        label = "shellAlpha"
    )

    val contentAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = if (isVisible) {
            tween(durationMillis = 180, delayMillis = 70)
        } else {
            tween(durationMillis = 90)
        },
        label = "contentAlpha"
    )

    if (!isVisible && shellAlpha <= 0.01f && !isInAppPreview) {
        return
    }

    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    fun triggerHaptic() {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val pillShape = LiquidIslandShape(
            expandProgress = expandProgress,
            neckWidthDp = neckWidthDp,
            neckHeightDp = neckDropDp,
            filletDp = 20.dp,
            bodyCornerDp = animatedCorner
        )
        val expandedBorder = if (isDarkTheme) {
            colorScheme.primary.copy(alpha = 0.36f)
        } else {
            colorScheme.primary.copy(alpha = 0.28f)
        }
        val borderColor = if (isVisible || expandProgress > 0.01f) {
            lerp(compactAccent.copy(alpha = 0.30f), expandedBorder, morphColorT)
        } else {
            Color.Transparent
        }

        Box(
            modifier = Modifier
                .width(animatedWidth)
                .height(animatedHeight)
                .graphicsLayer { alpha = shellAlpha }
                .clip(pillShape)
                .background(surfaceBrush)
                .border(
                    width = 1.dp,
                    color = borderColor,
                    shape = pillShape
                )
                .then(
                    if (isVisible) {
                        Modifier
                            .pointerInput(isExpanded) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragAccumX = 0f
                                        dragAccumY = 0f
                                    },
                                    onDragEnd = {
                                        if (dragAccumY < -56f || abs(dragAccumX) > 96f) {
                                            triggerHaptic()
                                            if (isExpanded) {
                                                IslandStateRepository.collapse()
                                            } else {
                                                IslandStateRepository.dismissCurrent()
                                            }
                                        }
                                        dragAccumX = 0f
                                        dragAccumY = 0f
                                    },
                                    onDragCancel = {
                                        dragAccumX = 0f
                                        dragAccumY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumX += dragAmount.x
                                        dragAccumY += dragAmount.y
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = {
                                    triggerHaptic()
                                    IslandStateRepository.toggleExpanded()
                                },
                                onLongClick = {
                                    triggerHaptic()
                                    IslandStateRepository.collapse()
                                    openPrimarySourceApp(context, resolved.primary, state)
                                }
                            )
                    } else {
                        Modifier
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(contentAlpha)
            ) {
                AnimatedContent(
                    targetState = Pair(isExpanded, displayKind),
                    transitionSpec = {
                        (fadeIn(tween(200, delayMillis = 40)) + scaleIn(initialScale = 0.94f, animationSpec = tween(200))) togetherWith
                            (fadeOut(tween(110)) + scaleOut(targetScale = 0.95f, animationSpec = tween(110)))
                    },
                    label = "islandContent"
                ) { (expanded, kind) ->
                    if (!expanded) {
                        when (kind) {
                            ActivePillKind.CALL -> displayCall?.let {
                                CompactCallContent(
                                    call = it,
                                    accentColor = if (it.isVideoCall) compactTertiary else compactAccent,
                                    cameraGap = cameraGapDp,
                                    animateWaves = isVisible
                                )
                            }
                            ActivePillKind.SYSTEM_EVENT -> displaySystemEvent?.let {
                                CompactSystemEventContent(
                                    event = it,
                                    accentColor = compactAccent,
                                    cameraGap = cameraGapDp
                                )
                            }
                            ActivePillKind.MEDIA -> displayMedia?.let {
                                CompactMediaContent(
                                    media = it,
                                    accentColor = compactAccent,
                                    cameraGap = cameraGapDp,
                                    animateWaves = isVisible
                                )
                            }
                            ActivePillKind.NOTIFICATION -> displayNotification?.let {
                                CompactNotificationContent(
                                    alert = it,
                                    accentColor = compactAccent,
                                    cameraGap = cameraGapDp
                                )
                            }
                            ActivePillKind.NONE -> Unit
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = neckDropDp * morphColorT)
                        ) {
                            when (kind) {
                                ActivePillKind.CALL -> displayCall?.let {
                                    ExpandedCallCard(
                                        call = it,
                                        context = context,
                                        accentColor = expandedAccent,
                                        onAccentColor = expandedOnAccent,
                                        onSurface = expandedOnSurface,
                                        onSurfaceVariant = expandedOnSurfaceVariant,
                                        controlBg = controlContainerColor,
                                        onTriggerHaptic = ::triggerHaptic,
                                        onCollapse = { IslandStateRepository.collapse() }
                                    )
                                }
                                ActivePillKind.SYSTEM_EVENT -> displaySystemEvent?.let {
                                    ExpandedSystemEventCard(
                                        event = it,
                                        accentColor = expandedAccent,
                                        onSurface = expandedOnSurface,
                                        onSurfaceVariant = expandedOnSurfaceVariant,
                                        trackBg = trackInactiveColor,
                                        onCollapse = { IslandStateRepository.collapse() }
                                    )
                                }
                                ActivePillKind.MEDIA -> displayMedia?.let {
                                    ExpandedMediaCard(
                                        media = it,
                                        accentColor = expandedAccent,
                                        onAccentColor = expandedOnAccent,
                                        onSurface = expandedOnSurface,
                                        onSurfaceVariant = expandedOnSurfaceVariant,
                                        trackBg = trackInactiveColor,
                                        onTriggerHaptic = ::triggerHaptic,
                                        onDraggingChange = { isDraggingMediaSlider = it },
                                        onCollapse = { IslandStateRepository.collapse() }
                                    )
                                }
                                ActivePillKind.NOTIFICATION -> displayNotification?.let {
                                    ExpandedNotificationCard(
                                        alert = it,
                                        context = context,
                                        accentColor = expandedAccent,
                                        onAccentColor = expandedOnAccent,
                                        onSurface = expandedOnSurface,
                                        onSurfaceVariant = expandedOnSurfaceVariant,
                                        onTriggerHaptic = ::triggerHaptic,
                                        onCollapse = { IslandStateRepository.collapse() }
                                    )
                                }
                                ActivePillKind.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isVisible && !isExpanded && resolved.secondary != ActivePillKind.NONE,
            enter = fadeIn() + scaleIn(initialScale = 0.5f),
            exit = fadeOut() + scaleOut(targetScale = 0.5f)
        ) {
            SecondaryBubble(
                kind = resolved.secondary,
                state = state,
                settings = settings,
                accentColor = if (resolved.secondary == ActivePillKind.CALL && state.call?.isVideoCall == true) {
                    compactTertiary
                } else {
                    compactAccent
                },
                onClick = {
                    triggerHaptic()
                    IslandStateRepository.setFocusedKind(resolved.secondary, expand = false)
                }
            )
        }
    }
}

@Composable
private fun CompactCallContent(
    call: CallState,
    accentColor: Color,
    cameraGap: Dp,
    animateWaves: Boolean
) {
    val elapsedText = rememberCallElapsedText(call, active = animateWaves)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (call.isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (call.isIncoming) "Entrante" else elapsedText,
                color = accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        Spacer(modifier = Modifier.width(cameraGap))

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            AudioWaveBars(
                isAnimating = animateWaves && !call.isMuted,
                color = accentColor,
                barCount = 4,
                maxHeight = 14.dp
            )
        }
    }
}

@Composable
private fun CompactSystemEventContent(
    event: SystemEventState,
    accentColor: Color,
    cameraGap: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        when (event) {
            is SystemEventState.Charging -> {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.width(cameraGap))

                Text(
                    text = "${event.levelPercent}%",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            is SystemEventState.BluetoothConnected -> {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (event.devicePhoto != null) {
                        Image(
                            bitmap = event.devicePhoto.asImageBitmap(),
                            contentDescription = event.deviceName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = bluetoothIconFor(event.deviceKind),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(cameraGap))

                Text(
                    text = event.batteryPercent?.let { "$it%" } ?: "BT",
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CompactMediaContent(
    media: MediaState,
    accentColor: Color,
    cameraGap: Dp,
    animateWaves: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Real album artwork on the left + Pixel system accent animated waves on the right.
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center
        ) {
            if (media.albumArt != null) {
                Image(
                    bitmap = media.albumArt.asImageBitmap(),
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(cameraGap))

        AudioWaveBars(
            isAnimating = animateWaves && media.isPlaying,
            color = accentColor,
            barCount = 4,
            maxHeight = 14.dp
        )
    }
}

@Composable
private fun CompactNotificationContent(
    alert: NotificationAlert,
    accentColor: Color,
    cameraGap: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            if (alert.icon != null) {
                Image(
                    bitmap = alert.icon.asImageBitmap(),
                    contentDescription = alert.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(cameraGap))

        Text(
            text = alert.title,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SecondaryBubble(
    kind: ActivePillKind,
    state: IslandUiState,
    settings: IslandSettings,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(settings.pillHeightDp.dp)
            .clip(CircleShape)
            .background(IslandBlack)
            .border(1.dp, accentColor.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when (kind) {
            ActivePillKind.MEDIA -> {
                val art = state.media?.albumArt
                if (art != null) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                    )
                } else {
                    AudioWaveBars(
                        isAnimating = state.media?.isPlaying == true,
                        color = accentColor,
                        barCount = 3,
                        maxHeight = 12.dp
                    )
                }
            }
            ActivePillKind.SYSTEM_EVENT -> {
                val sys = state.systemEvent
                if (sys is SystemEventState.BluetoothConnected && sys.devicePhoto != null) {
                    Image(
                        bitmap = sys.devicePhoto.asImageBitmap(),
                        contentDescription = sys.deviceName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                    )
                } else {
                    val icon = when (sys) {
                        is SystemEventState.Charging -> Icons.Rounded.Bolt
                        is SystemEventState.BluetoothConnected -> bluetoothIconFor(sys.deviceKind)
                        null -> Icons.Rounded.Bluetooth
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            ActivePillKind.CALL -> Icon(
                imageVector = if (state.call?.isVideoCall == true) Icons.Rounded.Videocam else Icons.Rounded.Call,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            ActivePillKind.NOTIFICATION -> Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            ActivePillKind.NONE -> Unit
        }
    }
}

@Composable
private fun ExpandedSystemEventCard(
    event: SystemEventState,
    accentColor: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    trackBg: Color,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        when (event) {
            is SystemEventState.Charging -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.chargingLabel,
                            color = onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Batería al ${event.levelPercent}%",
                            color = accentColor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onCollapse, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Contraer",
                            tint = onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                val animatedFill by animateFloatAsState(
                    targetValue = (event.levelPercent / 100f).coerceIn(0.05f, 1f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "chargeFill"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(trackBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFill)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
            is SystemEventState.BluetoothConnected -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (event.devicePhoto != null) {
                            Image(
                                bitmap = event.devicePhoto.asImageBitmap(),
                                contentDescription = event.deviceName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = bluetoothIconFor(event.deviceKind),
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.deviceName,
                            color = onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = event.batteryPercent?.let { "Conectado · Batería $it%" }
                                ?: "Conectado por Bluetooth",
                            color = accentColor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onCollapse, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Contraer",
                            tint = onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                event.batteryPercent?.let { pct ->
                    val animatedFill by animateFloatAsState(
                        targetValue = (pct / 100f).coerceIn(0.05f, 1f),
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "btBatteryFill"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(trackBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFill)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedCallCard(
    call: CallState,
    context: Context,
    accentColor: Color,
    onAccentColor: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    controlBg: Color,
    onTriggerHaptic: () -> Unit,
    onCollapse: () -> Unit
) {
    val elapsedText = rememberCallElapsedText(call, active = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onTriggerHaptic()
                    onCollapse()
                    if (!call.isSimulated) {
                        firePendingIntent(call.contentIntent) ?: openPackage(context, call.packageName)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                if (call.avatar != null) {
                    Image(
                        bitmap = call.avatar.asImageBitmap(),
                        contentDescription = call.callerName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (call.isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = call.callerName,
                    color = onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (call.isIncoming) call.subtitle else "${call.appName} · $elapsedText",
                    color = accentColor,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onCollapse, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Contraer",
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (call.isIncoming && call.answerAction != null) {
                FilledTonalButton(
                    onClick = {
                        onTriggerHaptic()
                        onCollapse()
                        runIslandAction(call.answerAction)
                    },
                    modifier = Modifier.height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CallAnswerGreen,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Contestar", fontWeight = FontWeight.SemiBold)
                }
            } else {
                call.muteAction?.let { mute ->
                    FilledTonalIconButton(
                        onClick = {
                            onTriggerHaptic()
                            IslandStateRepository.notifyExpandedInteraction()
                            runIslandAction(mute)
                        },
                        modifier = Modifier.size(44.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (call.isMuted) onSurface else controlBg,
                            contentColor = if (call.isMuted) onAccentColor else onSurface
                        )
                    ) {
                        Icon(
                            imageVector = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = mute.label
                        )
                    }
                }

                call.speakerAction?.let { speaker ->
                    FilledTonalIconButton(
                        onClick = {
                            onTriggerHaptic()
                            IslandStateRepository.notifyExpandedInteraction()
                            runIslandAction(speaker)
                        },
                        modifier = Modifier.size(44.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (call.isSpeakerOn) accentColor else controlBg,
                            contentColor = if (call.isSpeakerOn) onAccentColor else onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = speaker.label
                        )
                    }
                }
            }

            call.declineOrHangupAction?.let { endAction ->
                FilledTonalButton(
                    onClick = {
                        onTriggerHaptic()
                        runIslandAction(endAction)
                    },
                    modifier = Modifier.height(44.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CallHangupRed,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (call.isIncoming) "Rechazar" else if (call.isVideoCall) "Salir" else "Colgar",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedMediaCard(
    media: MediaState,
    accentColor: Color,
    onAccentColor: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    trackBg: Color,
    onTriggerHaptic: () -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onCollapse: () -> Unit
) {
    val currentPosMs = rememberMediaPositionMs(media)
    var userDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val durationSafe = media.durationMs.coerceAtLeast(1L)
    val progressFraction = if (userDragging) {
        dragFraction
    } else {
        (currentPosMs.toFloat() / durationSafe.toFloat()).coerceIn(0f, 1f)
    }

    // Material 3 Expressive morphing Play/Pause button: squircle when playing, pill circle when paused.
    val playButtonCorner by animateDpAsState(
        targetValue = if (media.isPlaying) 14.dp else 24.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "playButtonCorner"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onTriggerHaptic()
                    IslandStateRepository.mediaOpenApp()
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Real album artwork on the left + Pixel system accent animated waves on the right.
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                if (media.albumArt != null) {
                    Image(
                        bitmap = media.albumArt.asImageBitmap(),
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    color = onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${media.artist} · ${media.appName}",
                    color = onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            AudioWaveBars(
                isAnimating = media.isPlaying,
                color = accentColor,
                barCount = 4,
                maxHeight = 18.dp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            WavyMediaProgressBar(
                progress = progressFraction,
                isPlaying = media.isPlaying,
                accentColor = accentColor,
                inactiveTrackColor = trackBg,
                onSeekChange = { fraction ->
                    if (!userDragging) {
                        userDragging = true
                        onDraggingChange(true)
                    }
                    dragFraction = fraction
                },
                onSeekFinished = { fraction ->
                    userDragging = false
                    onDraggingChange(false)
                    if (media.durationMs > 0L) {
                        IslandStateRepository.mediaSeekTo((fraction * media.durationMs).toLong())
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatMillis(currentPosMs),
                    color = onSurfaceVariant,
                    fontSize = 10.sp
                )
                Text(
                    text = if (media.durationMs > 0L) formatMillis(media.durationMs) else "--:--",
                    color = onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    onTriggerHaptic()
                    IslandStateRepository.mediaSkipPrevious()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }

            FilledTonalIconButton(
                onClick = {
                    onTriggerHaptic()
                    IslandStateRepository.mediaTogglePlayPause()
                },
                modifier = Modifier
                    .width(74.dp)
                    .height(44.dp),
                shape = RoundedCornerShape(playButtonCorner),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                )
            ) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (media.isPlaying) "Pausar" else "Reproducir",
                    modifier = Modifier.size(26.dp)
                )
            }

            IconButton(
                onClick = {
                    onTriggerHaptic()
                    IslandStateRepository.mediaSkipNext()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Siguiente",
                    tint = onSurface,
                    modifier = Modifier.size(28.dp)
                )
            }

            IconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Contraer",
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Signature Pixel Material 3 Expressive squiggly media progress bar.
 * Animates a smooth sinusoidal wave only while actively playing and expanded.
 */
@Composable
private fun WavyMediaProgressBar(
    progress: Float,
    isPlaying: Boolean,
    accentColor: Color,
    inactiveTrackColor: Color,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit
) {
    val amplitudeFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "waveAmplitude"
    )

    val phase = if (isPlaying) {
        val infiniteTransition = rememberInfiniteTransition(label = "wavyTrack")
        val animatedPhase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        animatedPhase
    } else {
        0f
    }

    var latestFraction by remember { mutableFloatStateOf(progress) }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekChange(frac)
                    onSeekFinished(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestFraction = frac
                        onSeekChange(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestFraction = frac
                        onSeekChange(frac)
                    },
                    onDragEnd = { onSeekFinished(latestFraction) },
                    onDragCancel = { onSeekFinished(latestFraction) }
                )
            }
    ) {
        val midY = size.height / 2f
        val thumbX = (progress.coerceIn(0f, 1f)) * size.width
        val trackStroke = 3.2.dp.toPx()

        if (thumbX < size.width) {
            drawLine(
                color = inactiveTrackColor,
                start = Offset(thumbX, midY),
                end = Offset(size.width, midY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )
        }

        if (thumbX > 2f) {
            val waveLengthPx = 22.dp.toPx()
            val maxAmpPx = 3.2.dp.toPx() * amplitudeFactor
            val path = Path()
            val stepPx = 3f
            var x = 0f
            path.moveTo(0f, midY + (sin(phase) * maxAmpPx))
            while (x < thumbX) {
                x = (x + stepPx).coerceAtMost(thumbX)
                val angle = (x / waveLengthPx) * (2f * PI).toFloat() + phase
                path.lineTo(x, midY + (sin(angle) * maxAmpPx))
            }
            drawPath(
                path = path,
                color = accentColor,
                style = Stroke(
                    width = trackStroke,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        val thumbW = 4.dp.toPx()
        val thumbH = 14.dp.toPx()
        drawRoundRect(
            color = accentColor,
            topLeft = Offset((thumbX - thumbW / 2f).coerceIn(0f, size.width - thumbW), midY - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
        )
    }
}

@Composable
private fun ExpandedNotificationCard(
    alert: NotificationAlert,
    context: Context,
    accentColor: Color,
    onAccentColor: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    onTriggerHaptic: () -> Unit,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onTriggerHaptic()
                    IslandStateRepository.collapse()
                    if (!alert.isSimulated) {
                        firePendingIntent(alert.contentIntent) ?: openPackage(context, alert.packageName)
                    }
                    IslandStateRepository.clearNotification(alert.key)
                },
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                if (alert.icon != null) {
                    Image(
                        bitmap = alert.icon.asImageBitmap(),
                        contentDescription = alert.appName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.appName,
                    color = accentColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = alert.title,
                    color = onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (alert.text.isNotBlank()) {
                    Text(
                        text = alert.text,
                        color = onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCollapse, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            alert.actions.take(1).forEach { action ->
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.clickable {
                        onTriggerHaptic()
                        runIslandAction(action)
                        IslandStateRepository.clearNotification(alert.key)
                    }
                ) {
                    Text(
                        text = action.label,
                        color = accentColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            TextButton(
                onClick = {
                    onTriggerHaptic()
                    IslandStateRepository.clearNotification(alert.key)
                }
            ) {
                Text("Descartar", color = onSurfaceVariant)
            }

            FilledTonalButton(
                onClick = {
                    onTriggerHaptic()
                    IslandStateRepository.collapse()
                    if (!alert.isSimulated) {
                        firePendingIntent(alert.contentIntent) ?: openPackage(context, alert.packageName)
                    }
                    IslandStateRepository.clearNotification(alert.key)
                },
                shape = CircleShape,
                modifier = Modifier.height(34.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accentColor,
                    contentColor = onAccentColor
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Abrir", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AudioWaveBars(
    isAnimating: Boolean,
    color: Color,
    barCount: Int,
    maxHeight: Dp
) {
    if (!isAnimating) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(maxHeight)
        ) {
            repeat(barCount) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(maxHeight * 0.28f)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.72f))
                )
            }
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "waveBars")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(maxHeight)
    ) {
        repeat(barCount) { index ->
            val durationMs = 460 + (index * 110)
            val animatedFactor by infiniteTransition.animateFloat(
                initialValue = 0.25f + ((index % 2) * 0.1f),
                targetValue = 0.95f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar$index"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(maxHeight * animatedFactor)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

private fun bluetoothIconFor(kind: BluetoothDeviceKind): ImageVector = when (kind) {
    BluetoothDeviceKind.EARBUDS -> Icons.Rounded.Earbuds
    BluetoothDeviceKind.HEADPHONES -> Icons.Rounded.Headphones
    BluetoothDeviceKind.SPEAKER -> Icons.Rounded.Speaker
    BluetoothDeviceKind.WATCH -> Icons.Rounded.Watch
    BluetoothDeviceKind.CAR -> Icons.Rounded.DirectionsCar
    BluetoothDeviceKind.GAMEPAD -> Icons.Rounded.SportsEsports
    BluetoothDeviceKind.KEYBOARD -> Icons.Rounded.Keyboard
    BluetoothDeviceKind.MOUSE -> Icons.Rounded.Mouse
    BluetoothDeviceKind.COMPUTER -> Icons.Rounded.Laptop
    BluetoothDeviceKind.PHONE -> Icons.Rounded.Smartphone
    BluetoothDeviceKind.ACCESSORY -> Icons.Rounded.Bluetooth
}

@Composable
private fun rememberCallElapsedText(call: CallState, active: Boolean): String {
    var nowMillis by remember(call.key) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.key, call.isIncoming, active) {
        while (active && !call.isIncoming) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val elapsedSec = ((nowMillis - call.startTimeMillis) / 1000L).coerceAtLeast(0L)
    val mins = elapsedSec / 60L
    val secs = elapsedSec % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
private fun rememberMediaPositionMs(media: MediaState): Long {
    var currentPos by remember(media.stableKey, media.positionMs, media.isPlaying) {
        mutableLongStateOf(media.positionMs)
    }
    LaunchedEffect(media.stableKey, media.positionMs, media.lastUpdateElapsedRealtime, media.isPlaying) {
        if (!media.isPlaying) {
            currentPos = media.positionMs
            return@LaunchedEffect
        }
        while (true) {
            val delta = if (media.lastUpdateElapsedRealtime > 0L) {
                (SystemClock.elapsedRealtime() - media.lastUpdateElapsedRealtime).coerceAtLeast(0L)
            } else {
                0L
            }
            val computed = media.positionMs + delta
            currentPos = if (media.durationMs > 0L) computed.coerceAtMost(media.durationMs) else computed
            delay(500L)
        }
    }
    return currentPos
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun runIslandAction(action: IslandAction) {
    if (action.onSimulatedClick != null) {
        action.onSimulatedClick.invoke()
    } else {
        firePendingIntent(action.pendingIntent)
    }
}

private fun firePendingIntent(pendingIntent: PendingIntent?): Unit? {
    if (pendingIntent == null) return null
    return try {
        pendingIntent.send()
        Unit
    } catch (_: Exception) {
        null
    }
}

private fun openPackage(context: Context, packageName: String) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun openPrimarySourceApp(
    context: Context,
    kind: ActivePillKind,
    state: IslandUiState
) {
    when (kind) {
        ActivePillKind.MEDIA -> IslandStateRepository.mediaOpenApp()
        ActivePillKind.CALL -> state.call?.let {
            if (!it.isSimulated) {
                firePendingIntent(it.contentIntent) ?: openPackage(context, it.packageName)
            }
        }
        ActivePillKind.NOTIFICATION -> state.notification?.let {
            if (!it.isSimulated) {
                firePendingIntent(it.contentIntent) ?: openPackage(context, it.packageName)
            }
        }
        ActivePillKind.SYSTEM_EVENT,
        ActivePillKind.NONE -> Unit
    }
}

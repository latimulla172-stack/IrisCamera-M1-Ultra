package com.iriscamera.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.animation.ValueAnimator
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.iriscamera.app.ads.IrisBannerAd
import com.iriscamera.app.platform.IrisPerformanceProfiler
import com.iriscamera.app.state.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class IrisDestination { CAMERA, GALLERY, SETTINGS }

/** Main IRIS application shell. Screens share one persisted theme and retain the camera engine boundary. */
@Composable
fun CameraScreen(
    uiState: CameraUiState,
    actions: CameraActions,
    loadGalleryMedia: suspend () -> List<GalleryMediaItem>,
    loadGalleryThumbnail: suspend (GalleryMediaItem, Int) -> android.graphics.Bitmap?,
    deleteGalleryMedia: suspend (String) -> Boolean,
    encryptGalleryMedia: suspend (String) -> Boolean,
    hasStorageAccess: Boolean,
    onRequestStoragePermission: () -> Unit,
    adsAllowed: Boolean,
    premiumActive: Boolean,
    onWatchRewardedPremium: () -> Unit,
    onCheckUpdates: () -> Unit,
    onShowPrivacyOptions: () -> Unit,
    onInitializeVault: () -> Unit,
    vaultStatus: String,
    vaultItems: List<String>,
    onExportVaultFile: (String) -> Unit,
    onDeleteVaultFile: (String) -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val prefs = remember { context.getSharedPreferences("iris_ui", Context.MODE_PRIVATE) }
    val performanceProfile = remember(uiState.capabilities.hardwareTier) {
        IrisPerformanceProfiler(context).resolve(uiState.capabilities.hardwareTier)
    }
    var accentName by rememberSaveable { mutableStateOf(prefs.getString("accent", IrisAccent.GOLD.name) ?: IrisAccent.GOLD.name) }
    var destinationName by rememberSaveable { mutableStateOf(IrisDestination.CAMERA.name) }
    var darkAppearance by rememberSaveable { mutableStateOf(prefs.getBoolean("dark", true)) }
    var animationsEnabled by rememberSaveable { mutableStateOf(prefs.getBoolean("animations", true)) }
    var hapticsEnabled by rememberSaveable { mutableStateOf(prefs.getBoolean("haptics", true)) }
    var showGalleryAd by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(destinationName) {
        if (destinationName == IrisDestination.GALLERY.name) {
            val visit = prefs.getInt("gallery_ad_visit_count", 0) + 1
            prefs.edit().putInt("gallery_ad_visit_count", visit).apply()
            showGalleryAd = ((visit - 1) % 10) < 4
        }
    }
    val accent = IrisAccent.values().firstOrNull { it.name == accentName } ?: IrisAccent.GOLD
    val destination = IrisDestination.values().firstOrNull { it.name == destinationName } ?: IrisDestination.CAMERA
    DisposableEffect(hostView, destination) {
        hostView.keepScreenOn = destination == IrisDestination.CAMERA
        onDispose { hostView.keepScreenOn = false }
    }
    val palette = IrisPalette.create(accent, darkAppearance)
    val haptics = LocalHapticFeedback.current
    // Respect the device-wide Android animation scale/reduced-motion preference as well as IRIS settings.
    val motionAllowed = animationsEnabled && ValueAnimator.areAnimatorsEnabled() && !performanceProfile.reduceDecorativeMotion
    val contentModifier = if (motionAllowed) Modifier.animateContentSize() else Modifier

    MaterialTheme(
        colorScheme = if (darkAppearance) darkColorScheme(
            primary = palette.accent, secondary = palette.accent,
            background = palette.background, surface = palette.surface
        ) else lightColorScheme(
            primary = palette.accent, secondary = palette.accent,
            background = palette.background, surface = palette.surface
        )
    ) {
        Box(Modifier.fillMaxSize().background(palette.background)) {
            Box(Modifier.fillMaxSize().then(contentModifier)) {
                when (destination) {
                    IrisDestination.CAMERA -> CameraExperience(
                        uiState = uiState,
                        actions = actions,
                        palette = palette,
                        hapticsEnabled = hapticsEnabled,
                        onOpenGallery = { destinationName = IrisDestination.GALLERY.name },
                        onOpenSettings = { destinationName = IrisDestination.SETTINGS.name }
                    )
                    IrisDestination.GALLERY -> GalleryScreen(
                        palette = palette,
                        loadMedia = loadGalleryMedia,
                        loadThumbnail = loadGalleryThumbnail,
                        deleteMedia = deleteGalleryMedia,
                        encryptMedia = encryptGalleryMedia,
                        hasLegacyStoragePermission = hasStorageAccess,
                        previewSizePx = performanceProfile.thumbnailSizePx,
                        onRequestStoragePermission = onRequestStoragePermission,
                        onBack = { destinationName = IrisDestination.CAMERA.name }
                    )
                    IrisDestination.SETTINGS -> SettingsScreen(
                        palette = palette,
                        accent = accent,
                        isDark = darkAppearance,
                        animationsEnabled = animationsEnabled,
                        hapticsEnabled = hapticsEnabled,
                        uiQuality = uiState.videoQuality,
                        supportedQualities = uiState.capabilities.supportedVideoQualities,
                        performanceProfile = performanceProfile,
                        premiumActive = premiumActive,
                        adsAllowed = adsAllowed,
                        vaultStatus = vaultStatus,
                        onBack = { destinationName = IrisDestination.CAMERA.name },
                        onAccentChange = {
                            accentName = it.name
                            prefs.edit().putString("accent", it.name).apply()
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDarkChange = {
                            darkAppearance = it
                            prefs.edit().putBoolean("dark", it).apply()
                        },
                        onAnimationsChange = {
                            animationsEnabled = it
                            prefs.edit().putBoolean("animations", it).apply()
                        },
                        onHapticsChange = {
                            hapticsEnabled = it
                            prefs.edit().putBoolean("haptics", it).apply()
                        },
                        onQualityChange = actions.onSetVideoQuality,
                        onWatchRewardedPremium = onWatchRewardedPremium,
                        onCheckUpdates = onCheckUpdates,
                        onShowPrivacyOptions = onShowPrivacyOptions,
                        onInitializeVault = onInitializeVault,
                        vaultItems = vaultItems,
                        onExportVaultFile = onExportVaultFile,
                        onDeleteVaultFile = onDeleteVaultFile
                    )
                }
            }

            // Compact, clearly-labelled ad dock. It is never part of the camera pipeline.
            if (adsAllowed && !premiumActive && destination == IrisDestination.GALLERY && showGalleryAd) {
                IrisBannerAd(
                    canRequestAds = true,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 78.dp)
                )
            }

            if (destination != IrisDestination.CAMERA) Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (darkAppearance) Color(0xE8171918) else Color(0xEFFFFFFF))
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DestinationItem("CAMERA", "◉", destination == IrisDestination.CAMERA, palette, Modifier.weight(1f)) {
                    destinationName = IrisDestination.CAMERA.name
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                DestinationItem("GALLERY", "▦", destination == IrisDestination.GALLERY, palette, Modifier.weight(1f)) {
                    destinationName = IrisDestination.GALLERY.name
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                DestinationItem("SETTINGS", "⚙", destination == IrisDestination.SETTINGS, palette, Modifier.weight(1f)) {
                    destinationName = IrisDestination.SETTINGS.name
                    if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }
}

@Composable
private fun CameraExperience(
    uiState: CameraUiState,
    actions: CameraActions,
    palette: IrisPalette,
    hapticsEnabled: Boolean,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val latestActions by rememberUpdatedState(actions)
    val haptics = LocalHapticFeedback.current
    val captureScope = rememberCoroutineScope()
    var gridEnabled by rememberSaveable { mutableStateOf(false) }
    var timerSeconds by rememberSaveable { mutableIntStateOf(0) }
    var countdownSeconds by remember { mutableIntStateOf(0) }
    val preview = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val isPhoto = uiState.mode.isPhotoCapture
    val isSlowMotion = uiState.mode == CameraMode.SLOW_MOTION
    val canSlowMotion = uiState.capabilities.supportedSlowMotionFps.isNotEmpty()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (uiState.hasCameraPermission) {
            AndroidView(
                factory = { _: Context ->
                preview.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) latestActions.onTapToFocus(event.x, event.y, preview)
                    true
                }
                latestActions.onBindPreview(preview)
                preview
                },
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x90000000), Color.Transparent, Color.Transparent, Color(0xD9000000)))))
            FocusFrameCorners(Modifier.fillMaxSize().padding(horizontal = 42.dp, vertical = 116.dp))
            if (gridEnabled) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 1.dp.toPx()
                    for (index in 1..2) {
                        val x = size.width * index / 3f
                        val y = size.height * index / 3f
                        drawLine(Color.White.copy(alpha = .48f), androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), stroke, cap = StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = .48f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), stroke, cap = StrokeCap.Round)
                    }
                }
            }
            if (countdownSeconds > 0) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(countdownSeconds.toString(), color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light)
                }
            }
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlassIcon("⚙", Color.White, onClick = onOpenSettings)
                        GlassPill(
                            when {
                                uiState.isRecording -> "● REC  ${uiState.recordingDurationSeconds}s"
                                isSlowMotion -> "SLOW-MO · ${uiState.selectedSlowMotionFps} FPS"
                                uiState.isPreviewReady -> "READY"
                                else -> "STARTING"
                            }, palette.accent
                        )
                        if (uiState.capabilities.hasFlashUnit) {
                            GlassIcon(if (uiState.flashMode == IrisFlashMode.OFF) "ϟ" else "ϟ ON", palette.accent) { actions.onCycleFlash() }
                            GlassIcon("☼", if (uiState.isTorchEnabled) palette.accent else Color.White) { actions.onToggleTorch() }
                        }
                        if (uiState.focusLocked) {
                            GlassIcon("AF·AE", palette.accent) { actions.onResetFocusAndExposure() }
                        }
                        GlassIcon(if (gridEnabled) "▦ ON" else "▦", if (gridEnabled) palette.accent else Color.White) { gridEnabled = !gridEnabled }
                        GlassIcon("${if (timerSeconds == 0) "OFF" else "${timerSeconds}s"}", Color.White) { timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 10; else -> 0 } }
                    }
                }
                if (uiState.mode.isVideoCapture && !uiState.hasAudioPermission) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color(0xAA171717)).padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (uiState.isRecording) "THIS CLIP HAS NO AUDIO TRACK" else "VIDEO AUDIO IS OPTIONAL",
                            color = Color.White,
                            fontSize = 9.sp,
                            letterSpacing = .5.sp
                        )
                        TextButton(
                            enabled = !uiState.isRecording,
                            onClick = { actions.onRequestAudioPermission() }
                        ) { Text("ENABLE MIC", color = palette.accent, fontSize = 9.sp) }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (uiState.errorMessage != null) {
                    Text(uiState.errorMessage, color = Color.White, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xCC7D2929)).clickable { actions.onClearError() }.padding(12.dp))
                    Spacer(Modifier.height(8.dp))
                }
                if (uiState.mode == CameraMode.PRO) {
                    ProControlsPanel(uiState, actions, palette.accent)
                }
                if (isSlowMotion) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (canSlowMotion) "TRUE HIGH-SPEED CAPTURE · ${uiState.selectedSlowMotionFps} FPS" else "HIGH-SPEED NOT SUPPORTED",
                            color = if (canSlowMotion) palette.accent else Color.LightGray,
                            fontSize = 9.sp, letterSpacing = 1.1.sp
                        )
                        if (canSlowMotion) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 5.dp)) {
                                uiState.capabilities.supportedSlowMotionFps.forEach { fps ->
                                    Text(
                                        "$fps",
                                        color = if (fps == uiState.selectedSlowMotionFps) palette.accent else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = if (fps == uiState.selectedSlowMotionFps) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                            .background(if (fps == uiState.selectedSlowMotionFps) Color(0x553B3325) else Color(0x44202020))
                                            .clickable(enabled = !uiState.isRecording) { actions.onSetSlowMotionFps(fps) }
                                            .padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (uiState.mode != CameraMode.PRO && uiState.capabilities.maxExposureIndex > uiState.capabilities.minExposureIndex) {
                    val ev = uiState.exposureIndex * uiState.capabilities.exposureStepEv
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("EV", color = Color.White, fontSize = 9.sp, letterSpacing = 1.sp)
                        Slider(
                            value = uiState.exposureIndex.toFloat().coerceIn(
                                uiState.capabilities.minExposureIndex.toFloat(),
                                uiState.capabilities.maxExposureIndex.toFloat()
                            ),
                            onValueChange = { actions.onSetExposureIndex(it.toInt()) },
                            valueRange = uiState.capabilities.minExposureIndex.toFloat()..uiState.capabilities.maxExposureIndex.toFloat(),
                            modifier = Modifier.weight(1f).height(28.dp),
                            colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                        )
                        Text("${if (ev > 0f) "+" else ""}${String.format("%.1f", ev)}", color = palette.accent, fontSize = 10.sp)
                    }
                }
                val zoomStops = buildList {
                    add(uiState.capabilities.minZoomRatio)
                    addAll(listOf(0.5f, 1f, 2f, 3f, 5f).filter { it in uiState.capabilities.minZoomRatio..uiState.capabilities.maxZoomRatio })
                    add(uiState.capabilities.maxZoomRatio)
                }.filter { it.isFinite() && it > 0f }.distinct().sorted()
                Row(
                    Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(28.dp))
                        .background(Color(0x66303030)).padding(horizontal = 5.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    zoomStops.forEach { value ->
                        val selected = kotlin.math.abs(uiState.zoomRatio - value) < 0.16f
                        val label = if (value == 1f) "1×" else "${value}×"
                        Text(label, color = if (selected) palette.accent else Color.White,
                            fontSize = if (selected) 13.sp else 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.clip(CircleShape)
                                .background(if (selected) Color(0x885D513B) else Color.Transparent)
                                .clickable { actions.onSetZoomRatio(value) }.padding(horizontal = 11.dp, vertical = 9.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                LiquidModeDock(
                    mode = uiState.mode,
                    accent = palette.accent,
                    canPro = uiState.capabilities.supportsManualSensorControls,
                    canSlowMotion = canSlowMotion,
                    canPortrait = uiState.capabilities.supportsPortraitMode,
                    onSelect = actions.onSwitchMode
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    GalleryShortcut(onClick = onOpenGallery)
                    ShutterButton(palette.accent, uiState.isRecording) {
                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isPhoto && timerSeconds > 0) {
                            if (countdownSeconds == 0) captureScope.launch {
                                for (second in timerSeconds downTo 1) {
                                    countdownSeconds = second
                                    delay(1_000L)
                                }
                                countdownSeconds = 0
                                actions.onTakePhoto()
                            }
                        } else if (isPhoto) actions.onTakePhoto() else actions.onToggleVideoRecording()
                    }
                    GlassIcon("⟳", Color.White) { actions.onSwitchLens() }
                }
                Spacer(Modifier.height(10.dp))
                if (uiState.isRecording) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp), horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = { actions.onTogglePauseRecording() }) {
                            Text(if (uiState.isRecordingPaused) "RESUME" else "PAUSE", color = palette.accent, fontSize = 10.sp, letterSpacing = 1.2.sp)
                        }
                        if (uiState.hasAudioPermission) {
                            TextButton(onClick = { actions.onSetAudioMuted(!uiState.isAudioMuted) }) {
                                Text(if (uiState.isAudioMuted) "MIC OFF" else "MIC ON", color = Color.White, fontSize = 10.sp, letterSpacing = 1.2.sp)
                            }
                        } else {
                            Text("NO AUDIO TRACK", color = Color.LightGray, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 10.dp))
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(12.dp))
                Text("Camera access is required", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text("Allow camera access to start the viewfinder. Camera processing stays on this device.", color = Color.LightGray, textAlign = TextAlign.Center, fontSize = 13.sp)
                Spacer(Modifier.height(22.dp))
                Button(onClick = { if (uiState.isCameraPermissionPermanentlyDenied) actions.onOpenAppSettings() else actions.onRequestCameraPermission() }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent)) {
                    Text(if (uiState.isCameraPermissionPermanentlyDenied) "OPEN SETTINGS" else "ALLOW CAMERA", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


@Composable
private fun FocusFrameCorners(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val corner = 26.dp.toPx()
        val stroke = 2.dp.toPx()
        val inset = 2.dp.toPx()
        val c = Color.White.copy(alpha = .72f)
        // Four independent L-shaped focus brackets, matching the clean reference viewfinder.
        drawLine(c, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Offset(corner, inset), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Offset(inset, corner), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(size.width-inset, inset), androidx.compose.ui.geometry.Offset(size.width-corner, inset), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(size.width-inset, inset), androidx.compose.ui.geometry.Offset(size.width-inset, corner), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(inset, size.height-inset), androidx.compose.ui.geometry.Offset(corner, size.height-inset), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(inset, size.height-inset), androidx.compose.ui.geometry.Offset(inset, size.height-corner), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(size.width-inset, size.height-inset), androidx.compose.ui.geometry.Offset(size.width-corner, size.height-inset), stroke, cap = StrokeCap.Round)
        drawLine(c, androidx.compose.ui.geometry.Offset(size.width-inset, size.height-inset), androidx.compose.ui.geometry.Offset(size.width-inset, size.height-corner), stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun GalleryShortcut(onClick: () -> Unit) {
    Box(Modifier.size(58.dp).clip(CircleShape).background(Color(0x99505050)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text("▧", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Light)
    }
}

@Composable
private fun ProControlsPanel(state: CameraUiState, actions: CameraActions, accent: Color) {
    val caps = state.capabilities
    var iso by remember(state.proIso) { mutableFloatStateOf(state.proIso.toFloat()) }
    var exposureMs by remember(state.proExposureTimeNs) { mutableFloatStateOf(state.proExposureTimeNs / 1_000_000f) }
    var focus by remember(state.proFocusDistanceDiopters) { mutableFloatStateOf(state.proFocusDistanceDiopters) }
    val minExposureMs = (caps.minExposureTimeNs.coerceAtLeast(1L) / 1_000_000f).coerceAtLeast(0.001f)
    val maxExposureMs = (caps.maxExposureTimeNs.coerceAtLeast(caps.minExposureTimeNs + 1L) / 1_000_000f).coerceAtLeast(minExposureMs + 0.001f)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xE8171918))
            .padding(horizontal = 15.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PRO · MANUAL SENSOR", color = accent, fontSize = 9.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
            Text(if (state.isProControlsApplied) "MANUAL ACTIVE" else "AUTO / READY", color = Color.LightGray, fontSize = 8.sp)
        }
        Text("ISO  ${iso.toInt()}", color = Color.White, fontSize = 11.sp)
        Slider(value = iso.coerceIn(caps.minIso.toFloat(), caps.maxIso.toFloat()), onValueChange = { iso = it }, onValueChangeFinished = {
            actions.onApplyProControls(iso.toInt(), (exposureMs * 1_000_000f).toLong(), focus)
        }, valueRange = caps.minIso.toFloat()..caps.maxIso.toFloat(), colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent), modifier = Modifier.height(27.dp))
        Text("SHUTTER  ${if (exposureMs >= 1000f) "${exposureMs / 1000f} s" else "${exposureMs.toInt()} ms"}", color = Color.White, fontSize = 11.sp)
        Slider(value = exposureMs.coerceIn(minExposureMs, maxExposureMs), onValueChange = { exposureMs = it }, onValueChangeFinished = {
            actions.onApplyProControls(iso.toInt(), (exposureMs * 1_000_000f).toLong(), focus)
        }, valueRange = minExposureMs..maxExposureMs, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent), modifier = Modifier.height(27.dp))
        if (caps.minimumFocusDistanceDiopters > 0f) {
            Text("MANUAL FOCUS  ${String.format("%.2f", focus)} D", color = Color.White, fontSize = 11.sp)
            Slider(value = focus.coerceIn(0f, caps.minimumFocusDistanceDiopters), onValueChange = { focus = it }, onValueChangeFinished = {
                actions.onApplyProControls(iso.toInt(), (exposureMs * 1_000_000f).toLong(), focus)
            }, valueRange = 0f..caps.minimumFocusDistanceDiopters, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent), modifier = Modifier.height(27.dp))
        }
        if (caps.supportedProWhiteBalance.isNotEmpty()) {
            Text("WHITE BALANCE", color = Color.LightGray, fontSize = 9.sp, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 7.dp, bottom = 5.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                caps.supportedProWhiteBalance.forEach { preset ->
                    TextButton(
                        onClick = { actions.onSetProWhiteBalance(preset) },
                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            preset.label,
                            color = if (state.proWhiteBalance == preset) accent else Color.LightGray,
                            fontSize = 8.sp,
                            fontWeight = if (state.proWhiteBalance == preset) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Camera2 manual request", color = Color.Gray, fontSize = 8.sp)
            TextButton(onClick = { actions.onClearProControls() }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) { Text("RESET AUTO", color = accent, fontSize = 9.sp) }
        }
    }
}

@Composable
private fun DestinationItem(label: String, glyph: String, selected: Boolean, palette: IrisPalette, modifier: Modifier, onClick: () -> Unit) {
    val color by androidx.compose.animation.animateColorAsState(if (selected) palette.accent else palette.muted, label = "destinationColor")
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(if (selected) palette.accentSoft else Color.Transparent).clickable(onClick = onClick).padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(glyph, color = color, fontSize = 18.sp)
        Text(label, color = color, fontSize = 8.sp, letterSpacing = 1.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun GlassPill(text: String, accent: Color) {
    Surface(color = Color(0xAA111313), shape = RoundedCornerShape(30.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .12f))) {
        Text(text, color = accent, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
private fun GlassIcon(text: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0x88131313)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = tint,
            fontSize = if (text.length > 2) 10.sp else 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun ShutterButton(accent: Color, recording: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(76.dp).clip(CircleShape).background(Color.Transparent).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(Color.Transparent).then(Modifier), contentAlignment = Alignment.Center) {
            Surface(shape = CircleShape, color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(4.dp, Color.White), modifier = Modifier.size(66.dp)) {}
            Box(Modifier.size(if (recording) 27.dp else 54.dp).clip(if (recording) RoundedCornerShape(8.dp) else CircleShape).background(if (recording) Color(0xFFE04742) else Color.White))
        }
    }
}

/**
 * Compact two-mode dock with a long-press progressive expansion. Only modes implemented by
 * this engine are listed; Pro and Slow Motion remain gated by the active lens capabilities.
 * A mode is committed only after the user taps its item, never during the expansion gesture.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiquidModeDock(
    mode: CameraMode,
    accent: Color,
    canPro: Boolean,
    canSlowMotion: Boolean,
    canPortrait: Boolean,
    onSelect: (CameraMode) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val availableModes = buildList {
        if (canSlowMotion) add(CameraMode.SLOW_MOTION)
        add(CameraMode.VIDEO)
        add(CameraMode.PHOTO)
        if (canPro) add(CameraMode.PRO)
        if (canPortrait) add(CameraMode.PORTRAIT)
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(30.dp))
            .background(Color(0xB817191B))
            .combinedClickable(
                onClick = {
                    if (expanded) expanded = false
                    else onSelect(if (mode.isVideoCapture) CameraMode.PHOTO else CameraMode.VIDEO)
                },
                onLongClick = { expanded = !expanded }
            ).padding(horizontal = 9.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (expanded) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                availableModes.forEach { candidate ->
                    val label = when (candidate) {
                        CameraMode.SLOW_MOTION -> "SLO-MO"
                        CameraMode.VIDEO -> "VIDEO"
                        CameraMode.PHOTO -> "PHOTO"
                        CameraMode.PRO -> "PRO"
                        CameraMode.PORTRAIT -> "PORTRAIT"
                    }
                    Text(
                        label,
                        color = if (candidate == mode) accent else Color.White,
                        fontSize = 10.sp,
                        fontWeight = if (candidate == mode) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = .7.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (candidate == mode) Color(0x554D4636) else Color.Transparent)
                            .clickable { onSelect(candidate); expanded = false }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    )
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "VIDEO",
                    color = if (mode.isVideoCapture) accent else Color.White.copy(alpha = .72f),
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (mode.isVideoCapture) Color(0x554D4636) else Color.Transparent)
                        .clickable { onSelect(CameraMode.VIDEO) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                )
                Text(
                    "PHOTO",
                    color = if (mode.isPhotoCapture) accent else Color.White.copy(alpha = .72f),
                    fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (mode.isPhotoCapture) Color(0x554D4636) else Color.Transparent)
                        .clickable { onSelect(CameraMode.PHOTO) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun ModeChoice(label: String, selected: Boolean, accent: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Text(label, color = if (selected) accent else if (enabled) Color.White else Color(0xFF777777), fontSize = 10.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, letterSpacing = 1.sp,
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 5.dp, vertical = 7.dp))
}

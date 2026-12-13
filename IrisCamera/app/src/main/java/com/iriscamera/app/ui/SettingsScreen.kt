package com.iriscamera.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iriscamera.app.state.VideoQualityPreset
import com.iriscamera.app.platform.IrisPerformanceProfile
import com.iriscamera.app.ads.IrisBannerAd

private data class SettingSearchEntry(val title: String, val description: String, val group: String)

@Composable
fun SettingsScreen(
    palette: IrisPalette,
    accent: IrisAccent,
    isDark: Boolean,
    animationsEnabled: Boolean,
    hapticsEnabled: Boolean,
    uiQuality: VideoQualityPreset,
    supportedQualities: List<VideoQualityPreset>,
    performanceProfile: IrisPerformanceProfile,
    premiumActive: Boolean,
    adsAllowed: Boolean,
    vaultStatus: String,
    vaultItems: List<String>,
    onExportVaultFile: (String) -> Unit,
    onDeleteVaultFile: (String) -> Unit,
    onBack: () -> Unit,
    onAccentChange: (IrisAccent) -> Unit,
    onDarkChange: (Boolean) -> Unit,
    onAnimationsChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onQualityChange: (VideoQualityPreset) -> Unit,
    onWatchRewardedPremium: () -> Unit,
    onCheckUpdates: () -> Unit,
    onShowPrivacyOptions: () -> Unit,
    onInitializeVault: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("iris_camera_preferences", android.content.Context.MODE_PRIVATE) }
    var classicModeSwitching by remember { mutableStateOf(preferences.getBoolean("classic_mode_switching", false)) }
    var showCaptureIndicators by remember { mutableStateOf(preferences.getBoolean("show_capture_indicators", true)) }
    var showHistogramIndicator by remember { mutableStateOf(preferences.getBoolean("show_histogram_indicator", true)) }
    val entries = listOf(
        SettingSearchEntry("Appearance", "Light and dark surfaces", "PERSONALIZATION"),
        SettingSearchEntry("Accent colors", "Gold, Red and Burgundy", "PERSONALIZATION"),
        SettingSearchEntry("Animations", "Motion preference", "PERSONALIZATION"),
        SettingSearchEntry("Haptics", "Tactile camera feedback", "PERSONALIZATION"),
        SettingSearchEntry("Video quality", "Supported recording profiles", "CAMERA"),
        SettingSearchEntry("Performance profile", "Adaptive device memory and thermal profile", "PERFORMANCE"),
        SettingSearchEntry("Privacy", "Offline-first data handling and consent", "PRIVACY"),
        SettingSearchEntry("Private vault", "Android Keystore and encrypted copies", "SECURITY"),
        SettingSearchEntry("Rewarded Premium", "Optional 24-hour reward", "PREMIUM"),
        SettingSearchEntry("Google Play updates", "In-app update flow", "SYSTEM")
    )
    val filtered = entries.filter { (it.title + " " + it.description + " " + it.group).contains(search, true) }
    val motionModifier = if (animationsEnabled) Modifier.animateContentSize() else Modifier

    Column(Modifier.fillMaxSize().background(palette.background).then(motionModifier)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("MAKE IT YOURS", color = palette.accent, fontSize = 10.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)
                Text("Settings", color = palette.text, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onBack) { Text("CLOSE", color = palette.accent, letterSpacing = 1.sp) }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 122.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (search.isBlank() || filtered.any { it.group == "PERSONALIZATION" }) item {
                SettingDock("PERSONALIZATION", "Appearance and feel", palette) {
                    SettingSwitchRow("Dark appearance", "Deep black surfaces and restrained highlights", isDark, palette, onDarkChange)
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f))
                    Text("ACCENT COLOR", color = palette.muted, fontSize = 9.sp, letterSpacing = 1.6.sp, modifier = Modifier.padding(top = 12.dp, bottom = 9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        IrisAccent.values().forEach { option ->
                            val chosen = option == accent
                            Column(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (chosen) option.color.copy(alpha = .12f) else palette.surfaceRaised)
                                    .border(1.dp, if (chosen) option.color else palette.outline, RoundedCornerShape(14.dp))
                                    .clickable { onAccentChange(option) }.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(Modifier.size(18.dp).clip(CircleShape).background(option.color))
                                Text(option.title, color = palette.text, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp), fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal)
                                if (chosen) Text("SELECTED", color = option.color, fontSize = 8.sp, letterSpacing = .8.sp)
                            }
                        }
                    }
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f), modifier = Modifier.padding(top = 12.dp))
                    SettingSwitchRow("Interface animations", "Animate layout changes and camera feedback", animationsEnabled, palette, onAnimationsChange)
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f))
                    SettingSwitchRow("Haptic feedback", "Light tactile confirmation on supported devices", hapticsEnabled, palette, onHapticsChange)
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f))
                    SettingSwitchRow("Classic mode switching", "Use direct mode selection instead of the expandable Liquid Glass dock", classicModeSwitching, palette) {
                        classicModeSwitching = it
                        preferences.edit().putBoolean("classic_mode_switching", it).apply()
                    }
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f))
                    SettingSwitchRow("Capture indicators", "Show supported capture status indicators", showCaptureIndicators, palette) {
                        showCaptureIndicators = it
                        preferences.edit().putBoolean("show_capture_indicators", it).apply()
                    }
                    HorizontalDivider(color = palette.outline.copy(alpha = .6f))
                    SettingSwitchRow("Histogram indicator", "Show histogram availability in Pro controls", showHistogramIndicator, palette) {
                        showHistogramIndicator = it
                        preferences.edit().putBoolean("show_histogram_indicator", it).apply()
                    }
                }
            }

            if (search.isBlank() || filtered.any { it.group == "CAMERA" }) item {
                SettingDock("CAMERA", "Capture preferences", palette) {
                    Text("VIDEO RESOLUTION", color = palette.muted, fontSize = 9.sp, letterSpacing = 1.6.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(VideoQualityPreset.HD_720P, VideoQualityPreset.FHD_1080P, VideoQualityPreset.UHD_4K).forEach { quality ->
                            val supported = quality in supportedQualities
                            val selected = quality == uiQuality
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accentSoft else palette.surfaceRaised)
                                    .border(1.dp, if (selected) palette.accent else palette.outline, RoundedCornerShape(12.dp))
                                    .clickable(enabled = supported) { onQualityChange(quality) }.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(when (quality) { VideoQualityPreset.HD_720P -> "HD"; VideoQualityPreset.FHD_1080P -> "FHD"; VideoQualityPreset.UHD_4K -> "4K" }, color = if (selected) palette.accent else palette.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(when (quality) { VideoQualityPreset.HD_720P -> "720p"; VideoQualityPreset.FHD_1080P -> "1080p"; VideoQualityPreset.UHD_4K -> "2160p" }, color = palette.muted, fontSize = 9.sp)
                            }
                        }
                    }
                    Text("Only resolutions reported by the active camera are selectable.", color = palette.muted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }

            if (search.isBlank() || filtered.any { it.group == "PERFORMANCE" }) item {
                SettingDock("PERFORMANCE", "Adaptive device profile", palette) {
                    SettingActionRow("Current profile", "${performanceProfile.description}", performanceProfile.name, palette)
                    SettingActionRow("Gallery preview size", "Thumbnail rendering adapts to available device headroom.", "${performanceProfile.thumbnailSizePx}px", palette)
                    SettingActionRow("System motion", "IRIS respects Android's system-wide animation scale in addition to your app preference.", if (performanceProfile.reduceDecorativeMotion) "REDUCED" else "SYSTEM", palette)
                }
            }

            if (search.isBlank() || filtered.any { it.group == "PRIVACY" }) item {
                SettingDock("PRIVACY", "Offline-first by design", palette) {
                    SettingActionRow("Camera and media", "Capture and local album access remain available without ads or update services.", "LOCAL", palette)
                    SettingActionRow("Automatic uploads", "IRIS does not automatically upload photos or videos.", "DISABLED", palette)
                    SettingActionRow("Network services", "Only ad consent, ads, rewarded verification and Google Play updates use network access.", "ISOLATED", palette)
                    SettingButton("Privacy choices", "Open the consent and privacy options supplied by the ad privacy SDK.", "MANAGE PRIVACY", palette, onShowPrivacyOptions)
                }
            }

            if (search.isBlank() || filtered.any { it.group == "SECURITY" }) item {
                SettingDock("SECURITY", "Private media vault", palette) {
                    SettingActionRow("Encryption", "AES-256-GCM with a non-exportable Android Keystore key. This protects imported copies; the public camera album is not silently encrypted.", if (vaultStatus.contains("ready", true)) "KEY READY" else "NOT INITIALIZED", palette)
                    Text(vaultStatus, color = palette.muted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 4.dp))
                    SettingButton("Initialize vault key", "Create or verify the local Keystore encryption key.", "INITIALIZE", palette, onInitializeVault)
                    if (vaultItems.isEmpty()) {
                        Text("No encrypted copies yet. Open an item in Gallery and choose ENCRYPT PRIVATE COPY.", color = palette.muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
                    } else {
                        Text("ENCRYPTED ITEMS · ${vaultItems.size}", color = palette.muted, fontSize = 9.sp, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                        vaultItems.forEach { fileName ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(fileName, color = palette.text, fontSize = 9.sp, maxLines = 2, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onExportVaultFile(fileName) }) { Text("EXPORT", color = palette.accent, fontSize = 9.sp) }
                                TextButton(onClick = { onDeleteVaultFile(fileName) }) { Text("DELETE", color = Color(0xFFD16B67), fontSize = 9.sp) }
                            }
                        }
                    }
                    SettingActionRow("Recovery and biometrics", "No universal decryption backdoor or biometric app lock is claimed. Export is explicit and requires you to choose a destination. Device/key loss can make vault contents unrecoverable.", "LOCAL KEY", palette)
                }
            }

            if (search.isBlank() || filtered.any { it.group == "PREMIUM" }) item {
                SettingDock("IRIS PREMIUM", "Optional rewarded access", palette) {
                    SettingActionRow("Premium status", if (premiumActive) "Your temporary reward window is active on this device." else "Premium is currently inactive.", if (premiumActive) "ACTIVE" else "STANDARD", palette)
                    if (!premiumActive) {
                        SettingButton("Watch a rewarded ad", "Premium is activated only after Google's earned-reward callback. An ad may not always be available.", "UNLOCK FOR 24 HOURS", palette, onWatchRewardedPremium)
                    } else {
                        Text("Your 24-hour reward window is active.", color = palette.accent, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    SettingActionRow("Verification note", "This build stores a local 24-hour window. Production-grade protection against tampering requires a server-side verification endpoint.", "TEST INTEGRATION", palette)
                }
            }

            if (search.isBlank() || filtered.any { it.group == "SYSTEM" }) item {
                SettingDock("SYSTEM", "App updates", palette) {
                    SettingActionRow("Google Play updates", "Flexible in-app update flow. It becomes available only when IRIS is installed from a Play testing or release track.", "PLAY STORE", palette)
                    SettingButton("Check for updates", "Check whether Google Play has an update for this app.", "CHECK NOW", palette, onCheckUpdates)
                    SettingActionRow("Current build", "IRIS Camera · integrated development build", "1.0.0", palette)
                }
            }

            if (filtered.isEmpty() && search.isNotBlank()) item {
                Text("No settings match ‘$search’.", color = palette.muted, modifier = Modifier.padding(18.dp))
            }
            if (adsAllowed && !premiumActive) item {
                SettingDock("SPONSORED", "Support IRIS Camera", palette) {
                    Text("This optional advertisement is clearly labelled and does not affect camera operation.", color = palette.muted, fontSize = 10.sp, lineHeight = 15.sp)
                    IrisBannerAd(canRequestAds = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            }
        }

        androidx.compose.material3.Surface(color = palette.surface.copy(alpha = .98f), shadowElevation = 10.dp) {
            TextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                placeholder = { Text("Search settings", color = palette.muted, fontSize = 13.sp) },
                leadingIcon = { Text("⌕", color = palette.accent, fontSize = 23.sp) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = palette.surfaceRaised,
                    unfocusedContainerColor = palette.surfaceRaised,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = palette.accent
                )
            )
        }
    }
}

@Composable
private fun SettingDock(title: String, heading: String, palette: IrisPalette, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(IrisCardRadius),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline.copy(alpha = .8f))
    ) {
        Column(Modifier.fillMaxWidth().padding(17.dp)) {
            Text(title, color = palette.accent, fontSize = 9.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold)
            Text(heading, color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp, bottom = 12.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, palette: IrisPalette, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent, uncheckedThumbColor = palette.muted, uncheckedTrackColor = palette.surfaceRaised))
    }
}

@Composable
private fun SettingActionRow(title: String, subtitle: String, tag: String, palette: IrisPalette) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(tag, color = palette.accent, fontSize = 8.sp, letterSpacing = .5.sp)
        }
        Text(subtitle, color = palette.muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun SettingButton(title: String, subtitle: String, buttonText: String, palette: IrisPalette, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, color = palette.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(subtitle, color = palette.muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.Black),
            shape = RoundedCornerShape(12.dp)
        ) { Text(buttonText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp) }
    }
}

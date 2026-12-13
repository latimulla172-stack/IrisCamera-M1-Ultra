package com.iriscamera.app.ui

import com.iriscamera.app.logging.IrisLogger

import android.content.Context
import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import android.widget.ImageView
import android.widget.VideoView
import android.widget.MediaController
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import com.iriscamera.app.state.GalleryMediaItem
import kotlinx.coroutines.launch

@Composable
fun GalleryScreen(
    palette: IrisPalette,
    loadMedia: suspend () -> List<GalleryMediaItem>,
    loadThumbnail: suspend (GalleryMediaItem, Int) -> Bitmap?,
    deleteMedia: suspend (String) -> Boolean,
    encryptMedia: suspend (String) -> Boolean,
    hasLegacyStoragePermission: Boolean,
    previewSizePx: Int,
    onRequestStoragePermission: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<GalleryMediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<GalleryMediaItem?>(null) }
    var pendingDelete by remember { mutableStateOf<GalleryMediaItem?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var sortMode by rememberSaveable { mutableStateOf("NEWEST") }
    var showDetails by remember { mutableStateOf(false) }
    val filteredItems = when (filter) {
        "PHOTOS" -> items.filterNot { it.isVideo }
        "VIDEOS" -> items.filter { it.isVideo }
        else -> items
    }
    val visibleItems = when (sortMode) {
        "OLDEST" -> filteredItems.sortedBy { it.dateAddedEpochSeconds }
        "NAME" -> filteredItems.sortedBy { it.displayName.lowercase() }
        "SIZE" -> filteredItems.sortedByDescending { it.sizeBytes }
        else -> filteredItems.sortedByDescending { it.dateAddedEpochSeconds }
    }

    LaunchedEffect(refreshKey, hasLegacyStoragePermission) {
        loading = hasLegacyStoragePermission
        items = if (hasLegacyStoragePermission) runCatching { loadMedia() }.getOrDefault(emptyList()) else emptyList()
        loading = false
    }

    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("YOUR MOMENTS", color = palette.accent, fontSize = 10.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)
                Text("Gallery", color = palette.text, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onBack) { Text("CLOSE", color = palette.accent, letterSpacing = 1.sp) }
        }
        if (!hasLegacyStoragePermission) {
            Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("LOCAL ALBUM ACCESS", color = palette.accent, fontSize = 10.sp, letterSpacing = 1.8.sp)
                    Text("Allow media access", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 9.dp))
                    Text("Android 8–9 requires storage permission to read the IRIS Camera album.", color = palette.muted, fontSize = 12.sp, lineHeight = 18.sp)
                    TextButton(onClick = onRequestStoragePermission) { Text("ALLOW ACCESS", color = palette.accent) }
                }
            }
        } else if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("▧", fontSize = 42.sp, color = palette.accent)
                    Text("Your gallery is waiting", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Text("Photos and videos captured with IRIS Camera will appear here.", color = palette.muted, fontSize = 13.sp, lineHeight = 19.sp)
                    TextButton(onClick = { refreshKey++ }) { Text("REFRESH", color = palette.accent) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${items.size} ITEMS  ·  IRIS CAMERA ALBUM", color = palette.muted, fontSize = 10.sp, letterSpacing = 1.1.sp)
                TextButton(onClick = { sortMode = when (sortMode) { "NEWEST" -> "OLDEST"; "OLDEST" -> "NAME"; "NAME" -> "SIZE"; else -> "NEWEST" } }) {
                    Text("SORT · ${when(sortMode) { "NEWEST" -> "NEWEST"; "OLDEST" -> "OLDEST"; "NAME" -> "A–Z"; else -> "LARGEST" }}", color = palette.accent, fontSize = 9.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL", "PHOTOS", "VIDEOS").forEach { option ->
                    Surface(
                        modifier = Modifier.clickable { filter = option },
                        color = if (filter == option) palette.accent.copy(alpha = .18f) else palette.surfaceRaised,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (filter == option) palette.accent else palette.outline)
                    ) {
                        Text(option, color = if (filter == option) palette.accent else palette.muted, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp))
                    }
                }
            }
            if (visibleItems.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No ${filter.lowercase()} in this album yet.", color = palette.muted, fontSize = 12.sp)
                }
            } else LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(visibleItems, key = { it.uri }) { media ->
                    Card(
                        modifier = Modifier.aspectRatio(0.86f).clickable { selected = media },
                        shape = RoundedCornerShape(15.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surfaceRaised)
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            MediaImagePreview(media, Modifier.fillMaxSize(), loadThumbnail = loadThumbnail, thumbSize = 480)
                            if (media.isVideo) {
                                Surface(
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.72f)
                                ) { Text("▶ VIDEO", color = Color.White, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) }
                            }
                        }
                    }
                }
            }
        }
        message?.let { Text(it, color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(12.dp)) }
    }

    selected?.let { media ->
        Dialog(
            onDismissRequest = { selected = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF101211)
            ) {
                Column(Modifier.fillMaxSize().padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(if (media.isVideo) "VIDEO PREVIEW" else "PHOTO PREVIEW", color = palette.accent, fontSize = 9.sp, letterSpacing = 1.7.sp)
                            Text(media.displayName, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Added ${java.text.SimpleDateFormat("dd MMM yyyy · HH:mm", java.util.Locale.getDefault()).format(java.util.Date(media.dateAddedEpochSeconds * 1000L))}", color = Color.LightGray, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showDetails = true }) { Text("DETAILS", color = palette.accent, fontSize = 9.sp) }
                            TextButton(onClick = { selected = null; showDetails = false }) { Text("CLOSE", color = palette.accent) }
                        }
                    }
                    Box(
                        Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp)
                            .background(Color.Black, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (media.isVideo) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val controls = MediaController(ctx)
                                        controls.setAnchorView(this)
                                        setMediaController(controls)
                                    }
                                },
                                update = { view ->
                                    if (view.tag != media.uri) {
                                        view.tag = media.uri
                                        view.setVideoURI(Uri.parse(media.uri))
                                        view.setOnPreparedListener { player ->
                                            player.isLooping = false
                                            view.start()
                                        }
                                    }
                                }
                            )
                        } else {
                            MediaImagePreview(media, Modifier.fillMaxSize(), loadThumbnail = loadThumbnail, thumbSize = previewSizePx)
                        }
                    }
                    Text("The original file remains unchanged unless you confirm deletion.", color = Color.LightGray, fontSize = 10.sp, modifier = Modifier.padding(bottom = 9.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { shareMedia(context, media) }, modifier = Modifier.weight(1f)) {
                            Text("SHARE", color = palette.accent)
                        }
                        TextButton(onClick = {
                            val target = media
                            selected = null
                            scope.launch {
                                val stored = runCatching { encryptMedia(target.uri) }.getOrDefault(false)
                                message = if (stored) "An authenticated encrypted private copy was saved in the IRIS vault. The original remains in Gallery." else "Could not encrypt this media item."
                            }
                        }, modifier = Modifier.weight(1f)) {
                            Text("PRIVATE COPY", color = palette.accent)
                        }
                        TextButton(onClick = { pendingDelete = media; selected = null }, modifier = Modifier.weight(1f)) {
                            Text("DELETE", color = Color(0xFFE07D76))
                        }
                    }
                }
            }
        }
    }
    if (showDetails && selected != null) {
        val media = selected!!
        AlertDialog(
            onDismissRequest = { showDetails = false },
            containerColor = palette.surfaceRaised,
            title = { Text("Media details", color = palette.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Name  ·  ${media.displayName}", color = palette.text, fontSize = 12.sp)
                    Text("Type  ·  ${if (media.isVideo) "Video" else "Photo"}", color = palette.muted, fontSize = 12.sp)
                    Text("Size  ·  ${formatBytes(media.sizeBytes)}", color = palette.muted, fontSize = 12.sp)
                    Text("Date  ·  ${java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(media.dateAddedEpochSeconds * 1000L))}", color = palette.muted, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showDetails = false }) { Text("DONE", color = palette.accent) } }
        )
    }
    pendingDelete?.let { media ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = palette.surfaceRaised,
            title = { Text("Delete this item?", color = palette.text) },
            text = { Text("This removes the selected IRIS Camera media from your device. This action cannot be undone.", color = palette.muted) },
            confirmButton = {
                TextButton(onClick = {
                    val target = media
                    pendingDelete = null
                    scope.launch {
                        val deleted = runCatching { deleteMedia(target.uri) }.getOrDefault(false)
                        message = if (deleted) "Media deleted." else "Could not delete this media item."
                        refreshKey++
                    }
                }) { Text("DELETE", color = Color(0xFFD16B67)) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("CANCEL", color = palette.muted) } }
        )
    }
}

@Composable
private fun MediaImagePreview(
    media: GalleryMediaItem,
    modifier: Modifier,
    loadThumbnail: suspend (GalleryMediaItem, Int) -> Bitmap?,
    thumbSize: Int
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = media.uri, key2 = thumbSize) {
        value = loadThumbnail(media, thumbSize)
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true } },
        update = { view ->
            if (view.drawable == null || view.tag != media.uri) {
                view.tag = media.uri
                view.setImageBitmap(bitmap)
            } else if (bitmap != null) {
                view.setImageBitmap(bitmap)
            }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "Unknown"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) { value /= 1024.0; unit++ }
    return String.format(java.util.Locale.getDefault(), "%.1f %s", value, units[unit])
}

private fun shareMedia(context: Context, media: GalleryMediaItem) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = if (media.isVideo) "video/*" else "image/*"
        putExtra(Intent.EXTRA_STREAM, Uri.parse(media.uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try { context.startActivity(Intent.createChooser(intent, "Share with")) } catch (error: Exception) { IrisLogger.failure("gallery", "share_media", error) }
}

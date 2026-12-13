package com.iriscamera.app.gallery

import com.iriscamera.app.logging.IrisLogger

import android.content.ContentResolver
import android.graphics.Bitmap
import android.util.Size
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import com.iriscamera.app.state.IrisMediaContract
import com.iriscamera.app.state.GalleryMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Queries only the app's own IRIS Camera album and handles its media deletion. */
class IrisGalleryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val packageName = appContext.packageName

    suspend fun loadAlbumMedia(): List<GalleryMediaItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<GalleryMediaItem>()
        queryCollection(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            relativePath = "${android.os.Environment.DIRECTORY_PICTURES}/${IrisMediaContract.ALBUM_NAME}/",
            into = result
        )
        queryCollection(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            relativePath = "${android.os.Environment.DIRECTORY_MOVIES}/${IrisMediaContract.ALBUM_NAME}/",
            into = result
        )
        result.sortedByDescending { it.dateAddedEpochSeconds }
    }


    /** Decodes a bounded thumbnail off the main thread for Gallery presentation. */
    suspend fun loadThumbnail(media: GalleryMediaItem, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(media.uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.loadThumbnail(uri, Size(sizePx.coerceIn(96, 2048), sizePx.coerceIn(96, 2048)), null)
            } else {
                @Suppress("DEPRECATION")
                val id = ContentUris.parseId(uri)
                @Suppress("DEPRECATION")
                if (media.isVideo) {
                    MediaStore.Video.Thumbnails.getThumbnail(resolver, id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                } else {
                    MediaStore.Images.Thumbnails.getThumbnail(resolver, id, MediaStore.Images.Thumbnails.MINI_KIND, null)
                }
            }
        }.onFailure { IrisLogger.failure("gallery", "load_thumbnail", it) }.getOrNull()
    }

    suspend fun deleteOwnedMedia(uriValue: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriValue)
            if (uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY) return@withContext false
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.OWNER_PACKAGE_NAME, MediaStore.MediaColumns.DISPLAY_NAME)
            } else {
                @Suppress("DEPRECATION")
                arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DISPLAY_NAME)
            }
            val belongsToIrisAlbum = resolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) false else {
                    val path = cursor.getString(0).orEmpty()
                    val nameIndex = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) 2 else 1
                    val filenameBelongsToIris = cursor.getString(nameIndex).orEmpty().startsWith("IRIS_")
                    val pathBelongsToIris = path.contains("/${IrisMediaContract.ALBUM_NAME}/") ||
                        path == "${android.os.Environment.DIRECTORY_PICTURES}/${IrisMediaContract.ALBUM_NAME}/" ||
                        path == "${android.os.Environment.DIRECTORY_MOVIES}/${IrisMediaContract.ALBUM_NAME}/"
                    val packageOwnsMedia = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                        cursor.getString(1) == packageName
                    filenameBelongsToIris && pathBelongsToIris && packageOwnsMedia
                }
            } ?: false
            belongsToIrisAlbum && resolver.delete(uri, null, null) > 0
        } catch (error: Exception) {
            IrisLogger.failure("gallery", "delete_media", error)
            false
        }
    }

    private fun queryCollection(
        collection: Uri,
        isVideo: Boolean,
        relativePath: String,
        into: MutableList<GalleryMediaItem>
    ) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE
        )
        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf(relativePath, packageName, "IRIS_%")
        } else {
            @Suppress("DEPRECATION")
            val dataColumn = MediaStore.MediaColumns.DATA
            selection = "$dataColumn LIKE ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("%/${IrisMediaContract.ALBUM_NAME}/%", "IRIS_%")
        }

        try {
            val queryArgs = Bundle().apply {
                putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
                putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.DATE_ADDED))
                putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
                putInt(ContentResolver.QUERY_ARG_LIMIT, 100)
            }
            resolver.query(collection, projection, queryArgs, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                while (cursor.moveToNext()) {
                    into += GalleryMediaItem(
                        uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn)).toString(),
                        displayName = cursor.getString(nameColumn) ?: "IRIS media",
                        isVideo = isVideo,
                        dateAddedEpochSeconds = cursor.getLong(dateColumn),
                        sizeBytes = cursor.getLong(sizeColumn)
                    )
                }
            }
        } catch (error: Exception) {
            IrisLogger.failure("gallery", "query_album", error)
            // An inaccessible or unavailable collection is represented as an empty result.
        }
    }
}

package com.iriscamera.app.engine

import com.iriscamera.app.logging.IrisLogger

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import androidx.camera.video.MediaStoreOutputOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** MediaStore naming, output options, storage checks and gallery lookup. */
class MediaStorageHelper(context: Context) {

    private val appContext: Context = context.applicationContext
    private val resolver: ContentResolver get() = appContext.contentResolver

    fun createPhotoContentValues(): ContentValues =
        baseValues("jpg", "image/jpeg", Environment.DIRECTORY_PICTURES).apply {
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
        }

    fun createVideoContentValues(): ContentValues =
        baseValues("mp4", "video/mp4", Environment.DIRECTORY_MOVIES).apply {
            put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
        }

    fun buildPhotoOutputOptions(): ImageCapture.OutputFileOptions =
        ImageCapture.OutputFileOptions.Builder(
            resolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            createPhotoContentValues()
        ).build()

    fun buildVideoOutputOptions(): MediaStoreOutputOptions =
        MediaStoreOutputOptions.Builder(
            resolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(createVideoContentValues()).build()

    /** Returns true when at least [minimumBytes] are free; true if the check itself fails. */
    @Suppress("DEPRECATION")
    fun hasEnoughStorage(minimumBytes: Long): Boolean =
        try {
            StatFs(Environment.getExternalStorageDirectory().absolutePath).availableBytes >= minimumBytes
        } catch (e: Exception) {
            IrisLogger.failure("storage", "free_space_check", e)
            true
        }

    /** Most recent IRIS Camera photo or video as a content Uri string, or null. Runs on IO. */
    suspend fun loadLatestSavedMediaUri(): String? = withContext(Dispatchers.IO) {
        val image = queryLatest(MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        val video = queryLatest(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        listOfNotNull(image, video).maxByOrNull { it.second }?.first?.toString()
    }

    private fun queryLatest(collection: Uri): Pair<Uri, Long>? {
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED)
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?"
            )
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(ALBUM_NAME))
            putStringArray(
                ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_ADDED)
            )
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
            )
            putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
        }
        return try {
            resolver.query(collection, projection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    ContentUris.withAppendedId(collection, cursor.getLong(0)) to cursor.getLong(1)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            IrisLogger.failure("storage", "query_latest_media", e)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun baseValues(extension: String, mimeType: String, publicDirectory: String): ContentValues {
        val name = timestampedName(extension)
        val values = ContentValues()
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, "$publicDirectory/$ALBUM_NAME")
        } else {
            val file = uniqueLegacyFile(publicDirectory, name)
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            values.put(MediaStore.MediaColumns.DATA, file.absolutePath)
        }
        return values
    }

    private fun timestampedName(extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "IRIS_$stamp.$extension"
    }

    @Suppress("DEPRECATION")
    private fun uniqueLegacyFile(publicDirectory: String, name: String): File {
        val directory = File(Environment.getExternalStoragePublicDirectory(publicDirectory), ALBUM_NAME)
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val base = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.')
        var file = File(directory, name)
        var counter = 1
        while (file.exists()) {
            file = File(directory, "${base}_$counter.$extension")
            counter++
        }
        return file
    }

    companion object {
        const val ALBUM_NAME = "IRIS Camera"
        const val MIN_PHOTO_STORAGE_BYTES = 20L * 1024 * 1024
        const val MIN_VIDEO_STORAGE_BYTES = 100L * 1024 * 1024
    }
}

package com.reelweft.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException

object DownloadExporter {
    @RequiresApi(Build.VERSION_CODES.Q)
    fun exportToMovies(
        context: Context,
        source: File,
        displayName: String,
        folders: List<String> = emptyList(),
    ): Uri {
        if (!source.isFile) throw IOException("The offline file is missing.")
        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val safeFolders = folders
            .map { DownloadPaths.sanitizeStem(it) }
            .filter { it.isNotBlank() }
        val relativePath = (listOf(Environment.DIRECTORY_MOVIES, "Reelweft") + safeFolders)
            .joinToString("/") + "/"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IOException("Could not create a file in Movies/Reelweft.")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException("Could not open the exported file for writing.")
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            return uri
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    fun copyToUri(context: Context, source: File, destination: Uri) {
        if (!source.isFile) throw IOException("The offline file is missing.")
        val output = context.contentResolver.openOutputStream(destination, "w")
            ?: throw IOException("Could not open the export destination.")
        output.use { out ->
            source.inputStream().use { input -> input.copyTo(out) }
        }
    }
}

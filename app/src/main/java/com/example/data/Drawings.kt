package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Stage only the image explicitly selected by the user. Never upload a path from a cloud record.
internal class Drawings {
    @Volatile private var pending: Pair<String, ByteArray>? = null

    suspend fun stage(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = ByteArrayOutputStream()
        requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            val buffer = ByteArray(16384)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(bytes.size() + count <= 900000) { "Choose a drawing up to 900 KB." }
                bytes.write(buffer, 0, count)
            }
        }
        val data = bytes.toByteArray()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
            bounds.outWidth.toLong() * bounds.outHeight <= 40000000) { "Choose an image up to 40 MP." }
        val key = "pending:" + UUID.randomUUID()
        pending = key to data
        key
    }

    fun image(key: String) = requireNotNull(pending?.takeIf { it.first == key }?.second) {
        "Please reselect the drawing."
    }
}

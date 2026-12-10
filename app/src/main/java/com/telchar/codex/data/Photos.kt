package com.telchar.codex.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Photos of logged pieces, copied into the app's own storage as JPEGs no larger than [MAX] pixels on
 * the long side, so a picture still shows if the original is deleted from the gallery.
 */
object Photos {
    private const val MAX = 1600

    private fun dir(ctx: Context) = File(ctx.filesDir, "photos").apply { mkdirs() }

    fun file(ctx: Context, name: String) = File(dir(ctx), name)

    /** Copies the picture at [uri] in; returns its file name, or null if it could not be read. */
    fun add(ctx: Context, uri: Uri, pieceId: Long): String? = runCatching {
        val bmp = decode(ctx, uri, MAX) ?: return null
        val name = "$pieceId-${System.currentTimeMillis()}.jpg"
        file(ctx, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        name
    }.getOrNull()

    /** Loads a stored photo scaled down to about [size] pixels on the long side. */
    fun load(ctx: Context, name: String, size: Int): Bitmap? = runCatching {
        val f = file(ctx, name)
        if (!f.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, size) })
    }.getOrNull()

    fun delete(ctx: Context, name: String) { file(ctx, name).delete() }

    /** Largest power of two that keeps the long side at or above [target]. */
    fun sample(w: Int, h: Int, target: Int): Int {
        var s = 1
        while (maxOf(w, h) / (s * 2) >= target) s *= 2
        return s
    }

    private fun decode(ctx: Context, uri: Uri, max: Int): Bitmap? =
        if (Build.VERSION.SDK_INT >= 28) {
            // ImageDecoder turns the picture the right way up from its camera orientation tag
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                val w = info.size.width; val h = info.size.height
                val k = minOf(1.0, max.toDouble() / maxOf(w, h))
                d.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, max) })
            }
        }
}

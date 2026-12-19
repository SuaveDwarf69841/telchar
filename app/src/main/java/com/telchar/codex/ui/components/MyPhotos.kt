package com.telchar.codex.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.telchar.codex.ui.theme.Forge
import org.json.JSONObject
import java.io.File

/** Your own bench photos for one guide: kept in the app's private storage, never uploaded. */
object PhotoStore {
    private fun dir(ctx: Context, id: String) = File(ctx.filesDir, "photos/$id").apply { mkdirs() }
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("photos", Context.MODE_PRIVATE)

    fun list(ctx: Context, id: String): List<File> = dir(ctx, id).listFiles { f -> f.extension == "jpg" }?.sortedBy { it.name } ?: emptyList()
    fun count(ctx: Context): Int = File(ctx.filesDir, "photos").walk().count { it.extension == "jpg" }
    fun newFile(ctx: Context, id: String) = File(dir(ctx, id), "${System.currentTimeMillis()}.jpg")
    fun uriFor(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".updates", f)

    fun caption(ctx: Context, f: File): String = prefs(ctx).getString(f.path, "") ?: ""
    fun setCaption(ctx: Context, f: File, text: String) = prefs(ctx).edit().putString(f.path, text).apply()
    fun delete(ctx: Context, f: File) { f.delete(); prefs(ctx).edit().remove(f.path).apply() }

    /** Copies a picked image in, shrunk to at most 1600 px on its long side. */
    fun import(ctx: Context, id: String, uri: Uri): File? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return null
        val out = newFile(ctx, id)
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        out
    }.getOrNull()

    /** Shrinks a camera photo in place, in the same way. */
    fun shrink(f: File) = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        if (sample > 1) {
            val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        }
    }

    fun thumb(f: File, max: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > max * 2) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()
}

@Composable
fun MyPhotos(id: String, color: Color, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val photos = remember(id, version) { PhotoStore.list(ctx, id) }
    var pending by remember { mutableStateOf<File?>(null) }
    var open by remember { mutableStateOf<File?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        uris.forEach { PhotoStore.import(ctx, id, it) }
        if (uris.isNotEmpty()) version++
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pending
        if (ok && f != null && f.length() > 0) PhotoStore.shrink(f) else f?.delete()
        pending = null; version++
    }
    Column(modifier) {
        Text(
            if (photos.isEmpty()) "Keep a record of your own work here: your first attempt, the fix, the finished piece. Photos stay on this phone."
            else "${photos.size} photo${if (photos.size == 1) "" else "s"} · tap one to add a note or remove it",
            style = MaterialTheme.typography.bodyMedium, color = Forge.Muted,
        )
        Spacer(Modifier.height(10.dp))
        if (photos.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photos, key = { it.path }) { f ->
                    val bmp = remember(f.path, version) { PhotoStore.thumb(f, 240) }
                    Column(Modifier.size(width = 120.dp, height = 140.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Add a note or remove") { open = f }) {
                        if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.size(120.dp).border(1.dp, color.copy(alpha = 0.5f)), contentScale = ContentScale.Crop)
                        Text(PhotoStore.caption(ctx, f).ifBlank { " " }, style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag("📷 Take a photo", color) {
                val f = PhotoStore.newFile(ctx, id); pending = f
                runCatching { camera.launch(PhotoStore.uriFor(ctx, f)) }.onFailure { pending = null; f.delete() }
            }
            Tag("🖼 Add from gallery", color) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
    }
    open?.let { f ->
        var note by remember(f.path) { mutableStateOf(PhotoStore.caption(ctx, f)) }
        val big = remember(f.path) { PhotoStore.thumb(f, 900) }
        Dialog(onDismissRequest = { PhotoStore.setCaption(ctx, f, note); open = null; version++ }) {
            Column(Modifier.fillMaxWidth().background(Forge.Deep).border(1.dp, color).padding(12.dp)) {
                if (big != null) Image(big.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 420.dp), contentScale = ContentScale.Fit)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Note") }, placeholder = { Text("e.g. first try, solder balled at the left joint") })
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag("Save", color) { PhotoStore.setCaption(ctx, f, note); open = null; version++ }
                    Tag("Delete photo", Forge.Rose) { PhotoStore.delete(ctx, f); open = null; version++ }
                }
            }
        }
    }
}

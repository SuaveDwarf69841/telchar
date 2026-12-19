package com.telchar.codex.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.telchar.codex.data.Photo
import com.telchar.codex.ui.theme.Forge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decodes bundled photos from assets, sampled down to what the screen needs, and keeps the small ones. */
object BenchPhotoLoader {
    private val cache = android.util.LruCache<String, Bitmap>(24)

    fun decode(ctx: Context, src: String, max: Int): Bitmap? {
        val key = "$src@$max"
        cache.get(key)?.let { return it }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.assets.open(src).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max) sample *= 2
            ctx.assets.open(src).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }.getOrNull()?.also { if (max <= 600) cache.put(key, it) }
    }
}

@Composable
private fun rememberAssetBitmap(src: String, max: Int): ImageBitmap? {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, src, max) {
        value = withContext(Dispatchers.IO) { BenchPhotoLoader.decode(ctx, src, max)?.asImageBitmap() }
    }
    return bmp
}

/** "Photo: Mauro Cateb · CC BY-SA 3.0", the attribution every free licence asks for. */
fun Photo.creditLine(): String = listOf(credit.takeIf { it.isNotBlank() }?.let { "Photo: $it" }, lic.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · ")

/**
 * Real photographs of the technique at the bench, in a row you swipe through.
 * Each one carries its caption and credit; tap to see it full screen, pinch to zoom.
 */
@Composable
fun BenchPhotos(photos: List<Photo>, color: Color, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(-1) }
    // a lone photo fills the row instead of sitting in a third of empty space
    val single = photos.size == 1
    val cardW = if (single) (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 32).coerceAtLeast(236).dp else 236.dp
    val shape = androidx.compose.foundation.shape.CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
    Column(modifier) {
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(photos, key = { _, p -> p.src }) { i, p ->
                val bmp = rememberAssetBitmap(p.src, 520)
                Column(
                    Modifier.width(cardW)
                        .background(Forge.Panel, shape)
                        .border(1.dp, color.copy(alpha = 0.35f), shape)
                        .clip(shape)
                        .clickable(role = Role.Button, onClickLabel = "Enlarge photo") { open = i },
                ) {
                    Box(Modifier.fillMaxWidth().height(if (single) 210.dp else 168.dp).background(Forge.Deep), contentAlignment = Alignment.Center) {
                        if (bmp != null) Image(bmp, p.cap, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Text("◇", color = color.copy(alpha = 0.5f))
                    }
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(p.cap, style = MaterialTheme.typography.bodyMedium, color = Forge.Text, maxLines = 3)
                        Spacer(Modifier.height(4.dp))
                        Text(p.creditLine(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1)
                    }
                }
            }
        }
        Text(
            "Real photographs under free licences, from Wikimedia Commons and museum open-access collections. Tap one to enlarge.",
            style = MaterialTheme.typography.labelSmall, color = Forge.Muted,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
    }
    if (open in photos.indices) PhotoViewer(photos, open, color, onPage = { open = it }) { open = -1 }
}

/** Full-screen view: pinch to zoom, drag to pan, double-tap to reset; arrows step through the guide's photos. */
@Composable
private fun PhotoViewer(photos: List<Photo>, at: Int, color: Color, onPage: (Int) -> Unit, onClose: () -> Unit) {
    val p = photos[at]
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Forge.Void).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${at + 1} / ${photos.size}", style = MaterialTheme.typography.labelSmall, color = Forge.Muted, modifier = Modifier.weight(1f))
                Tag("Close", color) { onClose() }
            }
            val bmp = rememberAssetBitmap(p.src, 1400)
            var scale by remember(p.src) { mutableFloatStateOf(1f) }
            var offset by remember(p.src) { mutableStateOf(Offset.Zero) }
            val zoom = rememberTransformableState { z, pan, _ ->
                scale = (scale * z).coerceIn(1f, 5f)
                offset = if (scale == 1f) Offset.Zero else offset + pan
            }
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .transformable(zoom)
                    .pointerInput(p.src) { detectTapGestures(onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f; offset = Offset.Zero }) },
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) Image(
                    bmp, p.cap,
                    Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
                    contentScale = ContentScale.Fit,
                )
            }
            Column(Modifier.fillMaxWidth().background(Forge.Deep).padding(16.dp)) {
                Text(p.cap, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
                Spacer(Modifier.height(6.dp))
                Text(p.creditLine(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (at > 0) Tag("‹ Previous", color) { onPage(at - 1) }
                    if (at < photos.size - 1) Tag("Next ›", color) { onPage(at + 1) }
                    Spacer(Modifier.weight(1f))
                    if (p.url.isNotBlank()) Tag("Source ↗", Forge.Muted) {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.url))) }
                    }
                }
            }
        }
    }
}

package com.telchar.codex.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.telchar.codex.data.Photos
import com.telchar.codex.ui.theme.Forge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A stored piece photo, loaded off the main thread and cropped to a square plate. */
@Composable
fun PhotoThumb(name: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val img by produceState<ImageBitmap?>(null, name, px) {
        value = withContext(Dispatchers.IO) { Photos.load(ctx, name, px)?.asImageBitmap() }
    }
    Box(modifier.size(size).clip(SmallPlate).border(androidx.compose.ui.unit.Dp(1f), Forge.Line, SmallPlate).background(Forge.Deep), contentAlignment = Alignment.Center) {
        img?.let { Image(it, contentDescription = "Photo of the piece", contentScale = ContentScale.Crop, modifier = Modifier.size(size)) }
            ?: Text("…", color = Forge.Faint)
    }
}

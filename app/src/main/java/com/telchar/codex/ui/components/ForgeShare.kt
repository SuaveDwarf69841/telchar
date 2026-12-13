package com.telchar.codex.ui.components

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.telchar.codex.data.ForgeSpec
import java.io.File

/** Saves a design as a .tpiece file and opens the share sheet, so it can be sent to the computer running Blender. */
fun shareForgeSpec(ctx: Context, spec: ForgeSpec) {
    val dir = File(ctx.cacheDir, "designs").apply { mkdirs() }
    val file = File(dir, "${spec.from}.tpiece").apply { writeText(spec.toJson()) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".updates", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, "${spec.title} for Telchar Forge")
        .putExtra(Intent.EXTRA_TEXT, spec.toJson())
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, "Send to the Forge"))
}

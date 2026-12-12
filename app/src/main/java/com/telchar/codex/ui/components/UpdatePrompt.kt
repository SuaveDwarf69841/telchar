package com.telchar.codex.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.telchar.codex.data.Release
import com.telchar.codex.data.Updater
import com.telchar.codex.ui.theme.Forge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Checks GitHub for a newer Telchar whenever the app comes to the front (at most every few hours),
 * and offers to download and install it in one tap.
 */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var progress by remember { mutableStateOf(-1f) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (release == null) release = withContext(Dispatchers.IO) { Updater.check(ctx) }
            // back from the "install unknown apps" screen with the file ready: carry on
            file?.let { if (Updater.canInstall(ctx)) Updater.install(ctx, it) }
        }
    }

    val r = release ?: return
    fun installNow(f: File) { file = f; if (Updater.canInstall(ctx)) Updater.install(ctx, f) else Updater.askInstallPermission(ctx) }
    AlertDialog(
        onDismissRequest = { if (progress < 0) release = null },
        containerColor = Forge.Panel,
        title = { Text("A new Telchar is ready", color = Forge.Gold) },
        text = {
            Column {
                Text("Build ${r.build} · you have ${Updater.installedName(ctx)}", color = Forge.Muted, style = MaterialTheme.typography.bodySmall)
                if (r.notes.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(r.notes.lines().take(8).joinToString("\n"), color = Forge.Text, style = MaterialTheme.typography.bodyMedium) }
                if (progress >= 0) { Spacer(Modifier.height(12.dp)); LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Forge.Mithril) }
                if (file != null && !Updater.canInstall(ctx)) { Spacer(Modifier.height(8.dp)); Text("Allow Telchar to install apps on the screen that opened, then come back.", color = Forge.Ember, style = MaterialTheme.typography.bodySmall) }
                error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = Forge.Ember, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = progress < 0 || file != null, onClick = {
                file?.let { installNow(it); return@TextButton }
                error = null; progress = 0f
                scope.launch {
                    val f = withContext(Dispatchers.IO) { runCatching { Updater.download(ctx, r) { p -> progress = p } } }
                    f.onSuccess { progress = 1f; installNow(it) }.onFailure { progress = -1f; error = "Couldn't download it (${it.message}). Try again, or get it from GitHub." }
                }
            }) { Text(if (file != null) "Install" else if (progress >= 0) "Downloading…" else "Update now", color = Forge.Mithril) }
        },
        dismissButton = {
            if (error != null) TextButton(onClick = { Updater.openPage(ctx, r.pageUrl) }) { Text("Open GitHub", color = Forge.Muted) }
            else if (progress < 0) TextButton(onClick = { release = null }) { Text("Later", color = Forge.Muted) }
        },
    )
}

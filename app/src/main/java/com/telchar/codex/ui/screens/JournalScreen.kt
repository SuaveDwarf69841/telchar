package com.telchar.codex.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Piece
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SectionTitle
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.data.METALS
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import java.time.LocalDate

@Composable
fun JournalScreen(nav: Nav, newFor: String? = null) {
    val codex = LocalCodex.current
    val journal = LocalJournal.current
    val progress = LocalProgress.current
    val ctx = LocalContext.current
    val pieces by journal.pieces
    val notes by journal.notes
    val days by journal.days
    var editing by remember { mutableStateOf(newFor?.let { blankPiece(listOf(it)) }) }
    var viewing by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(journal.export(progress).toByteArray()) } }.isSuccess
            Toast.makeText(ctx, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val r = runCatching { ctx.contentResolver.openInputStream(uri)?.use { journal.import(it.readBytes().decodeToString(), progress) } }
            Toast.makeText(ctx, r.fold({ "Restored: $it" }, { "Couldn't read that file: ${it.message}" }), Toast.LENGTH_LONG).show()
        }
    }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Bench Journal", "Your work", accent = Forge.Gold, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp), accent = Forge.Gold) {
                    Row {
                        Stat("${pieces.size}", "pieces", Modifier.weight(1f))
                        Stat("%.1f".format(pieces.sumOf { it.hours }), "hours", Modifier.weight(1f))
                        Stat("%.1f".format(pieces.sumOf { it.grams }), "grams", Modifier.weight(1f))
                        Stat("${journal.streak()}", "day streak", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("${days.size} days at the bench so far. Ticking a step, playing a quiz or logging a piece counts.", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), accent = Forge.Ember, onClick = { editing = blankPiece(emptyList()) }) {
                    Eyebrow("Log a piece", Forge.Ember)
                    Spacer(Modifier.height(4.dp))
                    Text("Record what you made: metal, weight, hours, techniques and what you'd do differently.", style = MaterialTheme.typography.bodySmall, color = Forge.Muted)
                }
            }
            if (pieces.isNotEmpty()) {
                item { Column(Modifier.padding(start = 20.dp, top = 14.dp, bottom = 8.dp)) { SectionTitle("Made at the bench", "Newest first", accent = Forge.Gold) } }
                items(pieces, key = { it.id }) { p ->
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Gold, onClick = { editing = p }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.title.ifBlank { "Untitled piece" }, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                                Text(listOfNotNull(p.date, p.metal.ifBlank { null }, p.grams.takeIf { it > 0 }?.let { "%.2f g".format(it) }, p.hours.takeIf { it > 0 }?.let { "%.1f h".format(it) }).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                        }
                        if (p.techniques.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(p.techniques.mapNotNull { codex.technique(it)?.title }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = Forge.Mithril)
                        }
                        if (p.notes.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(p.notes, style = MaterialTheme.typography.bodySmall, color = Forge.Text, maxLines = 3) }
                        if (p.photos.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                p.photos.take(4).forEach { com.telchar.codex.ui.components.PhotoThumb(it, 64.dp, Modifier.clickable { viewing = it }) }
                                if (p.photos.size > 4) Text("+${p.photos.size - 4}", style = MaterialTheme.typography.labelLarge, color = Forge.Muted, modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }
                    }
                }
            }
            val noted = notes.keys.mapNotNull { codex.technique(it) }
            if (noted.isNotEmpty()) {
                item { Column(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)) { SectionTitle("Your bench notes", "On techniques", accent = Forge.Mithril) } }
                items(noted, key = { "n-" + it.id }) { t ->
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Mithril, onClick = { nav.technique(t.id) }) {
                        Text(t.title, style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                        Text(notes[t.id].orEmpty(), style = MaterialTheme.typography.bodySmall, color = Forge.Muted, maxLines = 3)
                    }
                }
            }
            item {
                Column(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)) { SectionTitle("Backup", "Keep it, or move it to a new phone", accent = Forge.Silver) }
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = { exporter.launch("telchar-backup-${LocalDate.now()}.json") }) {
                        Text("Save a backup", style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                        Text("Progress, notes, pieces, stock and commissions. Photos stay on the phone.", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                    Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = { importer.launch(arrayOf("application/json", "text/*", "*/*")) }) {
                        Text("Restore", style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                        Text("Adds to what's here; nothing is lost", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                }
            }
        }
    }
    editing?.let { p -> PieceEditor(p, onDone = { editing = null }) }
    viewing?.let { name ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { viewing = null }) {
            val w = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 32.dp
            com.telchar.codex.ui.components.PhotoThumb(name, w, Modifier.clickable { viewing = null })
        }
    }
}

private fun blankPiece(techniques: List<String>) = Piece(System.currentTimeMillis(), "", LocalDate.now().toString(), techniques = techniques)

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono), color = Forge.Gold)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PieceEditor(p0: Piece, onDone: () -> Unit) {
    val journal = LocalJournal.current
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val exists = journal.pieces.value.any { it.id == p0.id }
    var title by remember { mutableStateOf(p0.title) }
    var date by remember { mutableStateOf(p0.date) }
    var metal by remember { mutableStateOf(p0.metal) }
    var grams by remember { mutableStateOf(if (p0.grams > 0) "%.2f".format(p0.grams) else "") }
    var hours by remember { mutableStateOf(if (p0.hours > 0) "%.1f".format(p0.hours) else "") }
    var techs by remember { mutableStateOf(p0.techniques) }
    var notes by remember { mutableStateOf(p0.notes) }
    var photos by remember { mutableStateOf(p0.photos) }
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        photos = photos + uris.mapNotNull { com.telchar.codex.data.Photos.add(ctx, it, p0.id) }
    }
    // photos added in this sitting are thrown away again if the edit is cancelled
    fun cancel() { (photos - p0.photos.toSet()).forEach { com.telchar.codex.data.Photos.delete(ctx, it) }; onDone() }
    // offer the techniques the smith is working on first, then the rest
    val offer = remember { (p0.techniques + progress.marked.value + progress.mastered.value + codex.techniques.map { it.id }).distinct().mapNotNull { codex.technique(it) } }
    var showAll by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Gold, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Gold)
    AlertDialog(
        onDismissRequest = { cancel() },
        containerColor = Forge.Panel,
        title = { Text(if (exists) "Edit piece" else "Log a piece", color = Forge.Gold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("What is it?") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                Eyebrow("Metal", Forge.Gold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    METALS.forEach { m -> Chip(m.name, metal == m.name) { metal = if (metal == m.name) "" else m.name } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(grams, { grams = it }, label = { Text("Grams") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(hours, { hours = it }, label = { Text("Hours") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                }
                Eyebrow("Techniques used", Forge.Gold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (if (showAll) offer else offer.take(10)).forEach { t -> Chip(t.title, t.id in techs) { techs = if (t.id in techs) techs - t.id else techs + t.id } }
                    if (!showAll && offer.size > 10) Chip("All ${offer.size}…", false) { showAll = true }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes: what worked, what you'd change") }, colors = colors, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp))
                Eyebrow("Photos", Forge.Gold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    photos.forEach { name ->
                        Box {
                            com.telchar.codex.ui.components.PhotoThumb(name, 64.dp)
                            Text("✕", color = Forge.Text, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.align(Alignment.TopEnd).background(Forge.Void.copy(alpha = 0.7f)).clickable { photos = photos - name }.padding(horizontal = 5.dp))
                        }
                    }
                    Chip("Add photos", false) { picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = runCatching { LocalDate.parse(date.trim()).toString() }.getOrDefault(LocalDate.now().toString())
                journal.savePiece(p0.copy(title = title.trim(), date = d, metal = metal, grams = num(grams) ?: 0.0, hours = num(hours) ?: 0.0, techniques = techs, notes = notes.trim(), photos = photos))
                // photos taken off the piece are removed from storage once the edit is saved
                (p0.photos - photos.toSet()).forEach { com.telchar.codex.data.Photos.delete(ctx, it) }
                onDone()
            }) { Text("Save", color = Forge.Gold) }
        },
        dismissButton = {
            Row {
                if (exists) TextButton(onClick = { (photos - p0.photos.toSet()).forEach { com.telchar.codex.data.Photos.delete(ctx, it) }; journal.deletePiece(p0.id); onDone() }) { Text("Delete", color = Forge.Rose) }
                TextButton(onClick = { cancel() }) { Text("Cancel", color = Forge.Muted) }
            }
        },
    )
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = if (on) Forge.Gold else Forge.Muted,
        modifier = Modifier.border(1.dp, if (on) Forge.Gold else Forge.Line, SmallPlate)
            .background(if (on) Forge.Gold.copy(alpha = 0.1f) else Forge.Deep, SmallPlate)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

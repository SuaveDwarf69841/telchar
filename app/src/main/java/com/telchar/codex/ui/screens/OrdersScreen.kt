package com.telchar.codex.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Order
import com.telchar.codex.data.Orders
import com.telchar.codex.data.Stock
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import java.time.LocalDate

private fun statusColor(s: Int): Color = when (s) { 0, 1 -> Forge.Muted; 2 -> Forge.Gold; 3 -> Forge.Ember; 4 -> Forge.Mithril; else -> Forge.Faint }

/** Commissions: a queue of work for clients, soonest due first, with what is still owed. */
@Composable
fun OrdersScreen(nav: Nav) {
    val journal = LocalJournal.current
    val orders by journal.orders
    val today = LocalDate.now()
    var showDone by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Order?>(null) }
    val queue = Orders.queue(orders, today)
    val done = orders.filter { it.status >= Orders.DONE }.sortedByDescending { it.due }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var remind by remember { mutableStateOf(com.telchar.codex.data.Reminders.enabled(ctx) && com.telchar.codex.data.Reminders.canNotify(ctx)) }
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(Orders.csv(orders).toByteArray()) } }.isSuccess
            android.widget.Toast.makeText(ctx, if (ok) "Commissions saved" else "Couldn't save the file", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        remind = ok; com.telchar.codex.data.Reminders.set(ctx, ok)
    }

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Commissions", "Work for clients", accent = Forge.Gold, onBack = { nav.back() }) }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("${queue.size}", "open", Modifier.weight(1f))
                    Stat("${Orders.dueWithin(orders, 7, today).size}", "due this week", Modifier.weight(1f))
                    Stat(Stock.qty(Orders.outstanding(orders)), "still owed", Modifier.weight(1f))
                }
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Gold, onClick = { editing = Order(System.currentTimeMillis(), "", "") }) {
                    Text("New commission", style = MaterialTheme.typography.titleSmall, color = Forge.Gold)
                }
            }
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Morning reminders", style = MaterialTheme.typography.titleSmall, color = Forge.Text)
                        Text("A notification at 8 am when work is due today, tomorrow or late", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                    androidx.compose.material3.Switch(remind, { on ->
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 && !com.telchar.codex.data.Reminders.canNotify(ctx)) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else { remind = on; com.telchar.codex.data.Reminders.set(ctx, on) }
                    }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Forge.Void, checkedTrackColor = Forge.Gold))
                }
            }
            if (orders.isEmpty()) item {
                Text("Track each piece from enquiry to collection: when it is due, the quote and the deposit. Late work rises to the top.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
            }
            items(queue, key = { it.id }) { o -> OrderPlate(o, today) { editing = o } }
            if (orders.isNotEmpty()) item {
                Text("Save as a spreadsheet (CSV) ›", style = MaterialTheme.typography.labelLarge, color = Forge.Gold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp).clickable { saver.launch("telchar-commissions-${LocalDate.now()}.csv") })
            }
            if (done.isNotEmpty()) {
                item {
                    Text(if (showDone) "Hide collected (${done.size})" else "Show collected (${done.size})", style = MaterialTheme.typography.labelLarge, color = Forge.Muted,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp).clickable { showDone = !showDone })
                }
                if (showDone) items(done, key = { "d" + it.id }) { o -> OrderPlate(o, today) { editing = o } }
            }
        }
    }
    editing?.let { e -> OrderEditor(e, isNew = orders.none { it.id == e.id }, onSave = { journal.saveOrder(it); editing = null }, onDelete = { journal.deleteOrder(e.id); editing = null }, onDismiss = { editing = null }) }
}

@Composable
private fun OrderPlate(o: Order, today: LocalDate, onClick: () -> Unit) {
    val left = Orders.daysLeft(o, today)
    val late = o.status < Orders.DONE && left != null && left < 0
    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = if (late) Forge.Rose else statusColor(o.status), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(o.piece.ifBlank { "Untitled piece" }, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(o.client.ifBlank { "No client" }, style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Orders.STATUS[o.status.coerceIn(0, Orders.DONE)], style = MaterialTheme.typography.labelMedium, color = statusColor(o.status))
                if (o.status < Orders.DONE) Text(Orders.dueLabel(o, today), style = MaterialTheme.typography.labelSmall, color = if (late) Forge.Rose else Forge.Muted)
            }
        }
        if (o.quote > 0) {
            Spacer(Modifier.height(6.dp))
            Text("Quote ${Stock.qty(o.quote)} · paid ${Stock.qty(o.paid)}" + if (Orders.owed(o) > 0) " · owed ${Stock.qty(Orders.owed(o))}" else " · paid in full",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = Mono), color = Forge.Muted)
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Plate(modifier, accent = Forge.Gold) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono), color = Forge.Gold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderEditor(o: Order, isNew: Boolean, onSave: (Order) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var client by remember { mutableStateOf(o.client) }
    var piece by remember { mutableStateOf(o.piece) }
    var due by remember { mutableStateOf(o.due) }
    var quote by remember { mutableStateOf(if (o.quote > 0) Stock.qty(o.quote) else "") }
    var paid by remember { mutableStateOf(if (o.paid > 0) Stock.qty(o.paid) else "") }
    var status by remember { mutableStateOf(o.status) }
    var contact by remember { mutableStateOf(o.contact) }
    var notes by remember { mutableStateOf(o.notes) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Gold, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Gold)
    val num = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val dateOk = due.isBlank() || runCatching { LocalDate.parse(due.trim()) }.isSuccess
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Forge.Deep,
        title = { Text(if (isNew) "New commission" else "Commission", color = Forge.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(piece, { piece = it }, label = { Text("Piece") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(client, { client = it }, label = { Text("Client") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(contact, { contact = it }, label = { Text("Phone or email") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(due, { due = it }, label = { Text("Due (YYYY-MM-DD)") }, singleLine = true, isError = !dateOk, colors = colors, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(quote, { quote = it }, label = { Text("Quote") }, singleLine = true, keyboardOptions = num, colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(paid, { paid = it }, label = { Text("Paid") }, singleLine = true, keyboardOptions = num, colors = colors, modifier = Modifier.weight(1f))
                }
                Eyebrow("Stage", Forge.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Orders.STATUS.forEachIndexed { i, s -> ScopeChip(s, status == i, statusColor(i).takeIf { i < Orders.DONE } ?: Forge.Silver) { status = i } }
                }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes: size, metal, stones, engraving") }, colors = colors, modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = (piece.isNotBlank() || client.isNotBlank()) && dateOk, onClick = {
                fun n(s: String) = s.replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(o.copy(client = client.trim(), piece = piece.trim(), due = due.trim(), quote = n(quote), paid = n(paid), status = status, contact = contact.trim(), notes = notes.trim()))
            }) { Text("Save", color = Forge.Gold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Delete", color = Forge.Rose) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = Forge.Muted) }
            }
        },
    )
}

package com.telchar.codex.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Stock
import com.telchar.codex.data.StockItem
import com.telchar.codex.ui.LocalJournal
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono

/** Bench stock: what you have, what is running low, and a shopping list to send yourself. */
@Composable
fun StockScreen(nav: Nav) {
    val journal = LocalJournal.current
    val stock by journal.stock
    val ctx = LocalContext.current
    var editing by remember { mutableStateOf<StockItem?>(null) }
    val buy = Stock.shopping(stock)

    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Bench Stock", "Tools and supplies", accent = Forge.Silver, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = if (buy.isEmpty()) Forge.Mithril else Forge.Rose) {
                    Eyebrow("Shopping list", if (buy.isEmpty()) Forge.Mithril else Forge.Rose)
                    Spacer(Modifier.height(6.dp))
                    if (buy.isEmpty()) {
                        Text(if (stock.isEmpty()) "Add what you keep at the bench and set when to reorder it." else "Nothing is running low.", color = Forge.Text)
                    } else {
                        buy.take(8).forEach { i ->
                            Text("• ${i.name}" + if (i.unit.isNotBlank()) "  ·  ${Stock.qty(i.qty)} ${i.unit} left" else "", style = MaterialTheme.typography.bodyMedium, color = if (i.qty <= 0) Forge.Rose else Forge.Text)
                        }
                        if (buy.size > 8) Text("and ${buy.size - 8} more", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                        Spacer(Modifier.height(8.dp))
                        Text("Send this list ›", style = MaterialTheme.typography.labelLarge, color = Forge.Rose, modifier = Modifier.clickable {
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Stock.shoppingText(stock)), "Send shopping list"))
                        })
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Plate(Modifier.weight(1f), accent = Forge.Silver, onClick = { editing = StockItem(System.currentTimeMillis(), "", Stock.CATEGORIES[2], 1.0) }) {
                        Text("Add an item", style = MaterialTheme.typography.titleSmall, color = Forge.Silver)
                    }
                    if (Stock.missingStarters(stock, 0).isNotEmpty()) {
                        Plate(Modifier.weight(1f), accent = Forge.Gold, onClick = { journal.addStarters() }) {
                            Text(if (stock.isEmpty()) "Start with the usual" else "Add the usual", style = MaterialTheme.typography.titleSmall, color = Forge.Gold)
                        }
                    }
                }
            }
            Stock.grouped(stock).forEach { (cat, list) ->
                item(key = "c-$cat") { Eyebrow(cat, Forge.Silver, Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp)) }
                items(list, key = { it.id }) { i -> StockRow(i, onEdit = { editing = i }, onAdjust = { by -> journal.saveStock(Stock.adjust(i, by)) }) }
            }
        }
    }
    editing?.let { e -> StockEditor(e, isNew = stock.none { it.id == e.id }, onSave = { journal.saveStock(it); editing = null }, onDelete = { journal.deleteStock(e.id); editing = null }, onDismiss = { editing = null }) }
}

@Composable
private fun StockRow(i: StockItem, onEdit: () -> Unit, onAdjust: (Double) -> Unit) {
    val low = Stock.isLow(i)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 3.dp).fillMaxWidth()
            .border(1.dp, if (low) Forge.Rose.copy(alpha = 0.5f) else Forge.Line, SmallPlate).background(Forge.Panel, SmallPlate)
            .clickable(onClick = onEdit).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(i.name, style = MaterialTheme.typography.bodyLarge, color = Forge.Text)
            if (low) Text(if (i.qty <= 0) "Out" else "Running low", style = MaterialTheme.typography.labelSmall, color = Forge.Rose)
        }
        Step("−") { onAdjust(-1.0) }
        Text("${Stock.qty(i.qty)}${if (i.unit.isNotBlank()) " " + i.unit else ""}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = Mono), color = if (low) Forge.Rose else Forge.Silver, modifier = Modifier.padding(horizontal = 6.dp))
        Step("+") { onAdjust(1.0) }
    }
}

@Composable
private fun Step(label: String, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).border(1.dp, Forge.Line, SmallPlate).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = Forge.Silver)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockEditor(i: StockItem, isNew: Boolean, onSave: (StockItem) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(i.name) }
    var cat by remember { mutableStateOf(i.category) }
    var qty by remember { mutableStateOf(Stock.qty(i.qty)) }
    var unit by remember { mutableStateOf(i.unit) }
    var low by remember { mutableStateOf(Stock.qty(i.low)) }
    val colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Silver, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Silver)
    val num = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Forge.Deep,
        title = { Text(if (isNew) "Add to stock" else "Edit stock", color = Forge.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Item") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Stock.CATEGORIES.forEach { c -> ScopeChip(c, cat == c, Forge.Silver) { cat = c } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qty, { qty = it }, label = { Text("Have") }, singleLine = true, keyboardOptions = num, colors = colors, modifier = Modifier.weight(1f))
                    OutlinedTextField(unit, { unit = it }, label = { Text("Unit") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(low, { low = it }, label = { Text("Reorder at or below") }, singleLine = true, keyboardOptions = num, colors = colors, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                onSave(i.copy(name = name.trim(), category = cat, qty = qty.replace(',', '.').toDoubleOrNull() ?: 0.0, unit = unit.trim(), low = low.replace(',', '.').toDoubleOrNull() ?: 0.0))
            }) { Text("Save", color = Forge.Silver) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Delete", color = Forge.Rose) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = Forge.Muted) }
            }
        },
    )
}

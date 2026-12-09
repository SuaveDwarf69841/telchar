package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono

@Composable
fun TablesScreen(nav: Nav) {
    val codex = LocalCodex.current
    val groups = codex.tables.groupBy { it.group }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Bench Tables", "Reference data", accent = Forge.Silver) }
            if (codex.glossary.isNotEmpty()) item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Ember, onClick = { nav.glossary() }) {
                    Text("Glossary of the bench", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Spacer(Modifier.height(2.dp))
                    Text("${codex.glossary.size} words every jeweller uses, each linked to the technique that explains it.", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
            item { Eyebrow("Bench calculators", Forge.Ember, Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp)) }
            CALCULATORS.forEach { c ->
                item(key = "calc-${c.id}") {
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Ember, onClick = { nav.calc(c.id) }) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                        Spacer(Modifier.height(2.dp))
                        Text(c.blurb, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                    }
                }
            }
            if (codex.tables.isEmpty()) {
                item { Text("Tables are being inscribed.", color = Forge.Muted, modifier = Modifier.padding(20.dp)) }
            }
            groups.forEach { (group, tables) ->
                item(key = "g-$group") { Eyebrow(group, Forge.Silver, Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp)) }
                tables.forEach { t ->
                    item(key = t.id) {
                        Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Silver, onClick = { nav.table(t.id) }) {
                            Text(t.title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                            Spacer(Modifier.height(2.dp))
                            Text("${t.rows.size} rows · ${t.columns.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = Forge.Muted, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TableScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val t = codex.table(id) ?: return
    val scroll = rememberScrollState()
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header(t.title, t.group, accent = Forge.Silver, onBack = { nav.back() }) }
            if (t.note.isNotBlank()) item {
                Text(t.note, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            }
            item {
                Column(
                    Modifier
                        .padding(16.dp)
                        .border(1.dp, Forge.Line, SmallPlate)
                        .background(Forge.Panel, SmallPlate)
                        .horizontalScroll(scroll),
                ) {
                    Row(Modifier.background(Forge.PanelHi)) {
                        t.columns.forEachIndexed { i, c ->
                            Text(
                                c.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Forge.Mithril,
                                modifier = Modifier.widthIn(min = if (i == 0) 130.dp else 96.dp, max = 220.dp).padding(10.dp),
                            )
                        }
                    }
                    t.rows.forEachIndexed { r, row ->
                        Row(Modifier.background(if (r % 2 == 0) Forge.Panel else Forge.Deep)) {
                            row.forEachIndexed { i, cell ->
                                Text(
                                    cell,
                                    style = if (i == 0) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyMedium.copy(fontFamily = Mono),
                                    color = if (i == 0) Forge.Text else Forge.Silver,
                                    modifier = Modifier.widthIn(min = if (i == 0) 130.dp else 96.dp, max = 220.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

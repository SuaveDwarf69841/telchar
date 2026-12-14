package com.telchar.codex.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Style
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge

/** A plate that opens the styles atlas, for the top of the Ages tab. */
@Composable
fun StylesAtlasPlate(nav: Nav, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    if (codex.styles.isEmpty()) return
    Plate(modifier.testTag("styles"), accent = Forge.Gold, onClick = { nav.styles() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow("Styles atlas", color = Forge.Gold)
                Spacer(Modifier.height(4.dp))
                Text("Learn to see a style", style = MaterialTheme.typography.titleLarge, color = Forge.Text)
                Text("${codex.styles.size} styles, how to recognise them and how they were made", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
            }
            Text("Open ›", style = MaterialTheme.typography.labelLarge, color = Forge.Gold)
        }
    }
}

/** Every style in time order, with a quiz to train your eye. */
@Composable
fun StylesScreen(nav: Nav) {
    val codex = LocalCodex.current
    val order = codex.eras.map { it.id }
    val styles = codex.styles.sortedBy { order.indexOf(it.era).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Styles atlas", "${styles.size} styles · learn to see them", accent = Forge.Gold, onBack = { nav.back() }) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Mithril, onClick = { nav.recall("styles") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Eyebrow("Train your eye", color = Forge.Mithril)
                            Spacer(Modifier.height(4.dp))
                            Text("Identify the style", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                            Text("Name the style from what you see on the piece", style = MaterialTheme.typography.labelMedium, color = Forge.Muted)
                        }
                        Text("Quiz ›", style = MaterialTheme.typography.labelLarge, color = Forge.Mithril)
                    }
                }
            }
            items(styles, key = { it.id }) { StyleRow(it, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
        }
    }
}

@Composable
fun StyleRow(st: Style, nav: Nav, modifier: Modifier = Modifier) {
    Plate(modifier, accent = Forge.Gold, onClick = { nav.style(st.id) }) {
        Text("${st.period} · ${st.region}", style = MaterialTheme.typography.labelMedium, color = Forge.Gold)
        Spacer(Modifier.height(2.dp))
        Text(st.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
        Spacer(Modifier.height(4.dp))
        Text(st.look, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted, maxLines = 2)
    }
}

/** One style: the look, what to look for, its age and the techniques that made it. */
@Composable
fun StyleScreen(nav: Nav, id: String) {
    val codex = LocalCodex.current
    val st = codex.style(id) ?: return
    val era = codex.era(st.era)
    val techs = st.techniques.mapNotNull(codex::technique)
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(st.name, "${st.period} · ${st.region}", accent = Forge.Gold, onBack = { nav.back() }) }
            item { Text(st.look, style = MaterialTheme.typography.bodyLarge, color = Forge.Text, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Gold) {
                    Eyebrow("What to look for", color = Forge.Gold)
                    Spacer(Modifier.height(8.dp))
                    st.recognise.forEach { Bullet(it, Forge.Gold, "◆") }
                }
            }
            item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Mithril) {
                    Eyebrow("Bench note", color = Forge.Mithril)
                    Spacer(Modifier.height(6.dp))
                    Text(st.note, style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.85f))
                }
            }
            if (era != null) item {
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), accent = Forge.Gold, onClick = { nav.era(era.id) }) {
                    Eyebrow("Age", color = Forge.Gold)
                    Spacer(Modifier.height(4.dp))
                    Text("${era.name} ›", style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                    Text(era.period, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
            if (techs.isNotEmpty()) {
                item { Eyebrow("How it was made", Forge.Gold, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp)) }
                items(techs, key = { it.id }) { TechniqueRow(it, nav, Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) }
            }
        }
    }
}

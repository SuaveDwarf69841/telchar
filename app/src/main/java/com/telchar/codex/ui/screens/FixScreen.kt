package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.PlateShape
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SectionTitle
import com.telchar.codex.ui.theme.Forge

/** "Fix it": common bench problems, grouped, each opening to its cause, its fix and the guides that teach it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FixScreen(nav: Nav) {
    val codex = LocalCodex.current
    val open = remember { mutableStateListOf<String>() }
    // Problems you've marked as fixed at your bench: a small, kind reward. Keep in step with fixSolved() in web/fx.js.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fixPrefs = remember { ctx.getSharedPreferences("telchar_fix", android.content.Context.MODE_PRIVATE) }
    var solved by remember { androidx.compose.runtime.mutableStateOf(fixPrefs.getStringSet("solved", emptySet())!!.toSet()) }
    val groups = codex.fixes.groupBy { it.group }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Header, intro and chips come first; each group is then one title item plus its problems.
    val groupStart = groups.keys.runningFold(3) { at, g -> at + 1 + groups.getValue(g).size }
    ScreenBox {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Header("Fix it", "What went wrong, why, and what to do", accent = Forge.Rose, onBack = { nav.back() }) }
            item {
                Text(
                    "Find what you can see on the bench. Tap it for the cause and the fix, then open the guide.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Forge.Muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
            item {
                FlowRow(Modifier.padding(horizontal = 20.dp)) {
                    groups.keys.forEachIndexed { i, g ->
                        Text(
                            "$g · ${groups.getValue(g).size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Forge.Rose,
                            modifier = Modifier
                                .padding(end = 6.dp, top = 6.dp)
                                .border(1.dp, Forge.Line, PlateShape)
                                .clickable { scope.launch { list.animateScrollToItem(groupStart[i]) } }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            groups.forEach { (group, fixes) ->
                item(key = "g-$group") {
                    Column(Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp)) { SectionTitle(group, "Problems", accent = Forge.Rose) }
                }
                items(fixes, key = { it.symptom }) { f ->
                    val isOpen = f.symptom in open
                    Plate(
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        accent = Forge.Rose,
                        onClick = { if (isOpen) open.remove(f.symptom) else open.add(f.symptom) },
                        padding = 14.dp,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (f.symptom in solved) Text("✓ ", style = MaterialTheme.typography.titleSmall, color = Forge.Mithril)
                            Text(f.symptom, style = MaterialTheme.typography.titleSmall, color = Forge.Text, modifier = Modifier.weight(1f))
                            Text(if (isOpen) "−" else "+", style = MaterialTheme.typography.titleMedium, color = Forge.Rose)
                        }
                        if (isOpen) {
                            Spacer(Modifier.height(8.dp))
                            Text(labelled("Why: ", f.why), style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.9f))
                            Spacer(Modifier.height(6.dp))
                            Text(labelled("Fix: ", f.fix), style = MaterialTheme.typography.bodyMedium, color = Forge.Text.copy(alpha = 0.9f))
                            Spacer(Modifier.height(8.dp))
                            FlowRow {
                                f.ids.mapNotNull { codex.technique(it) }.forEach { t ->
                                    Text(
                                        t.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Forge.Mithril,
                                        modifier = Modifier
                                            .padding(end = 6.dp, top = 6.dp)
                                            .border(1.dp, Forge.Line, PlateShape)
                                            .clickable { nav.technique(t.id) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            val done = f.symptom in solved
                            Text(
                                if (done) "✓ SOLVED" else "I FIXED IT",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) Forge.Void else Forge.Mithril,
                                modifier = Modifier.padding(top = 10.dp)
                                    .background(if (done) Forge.Mithril else androidx.compose.ui.graphics.Color.Transparent)
                                    .border(1.dp, Forge.Mithril.copy(alpha = 0.5f))
                                    .clickable {
                                        solved = if (done) solved - f.symptom else solved + f.symptom
                                        fixPrefs.edit().putStringSet("solved", solved).apply()
                                        if (!done) com.telchar.codex.ui.components.Anvil.tink(4)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun labelled(label: String, body: String) = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(label) }
    append(body)
}

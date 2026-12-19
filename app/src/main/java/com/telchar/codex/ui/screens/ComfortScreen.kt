package com.telchar.codex.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.Comfort
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Anvil
import com.telchar.codex.ui.components.BenchFeelPrefs
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge

/** Comfort: tune how much the app moves, buzzes and celebrates, so it helps focus instead of pulling at it. */
@Composable
fun ComfortScreen(nav: Nav) {
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Header("Comfort", "Make the forge fit your focus", onBack = { nav.back() }) }
            item {
                Text(
                    "Everyone focuses differently. Switch off whatever pulls at your attention, and keep what keeps you going.",
                    style = MaterialTheme.typography.bodyMedium, color = Forge.Body,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            // One tap to a whole setup, so tuning the app is never a chore of its own
            item { Group("Quick setups") }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Preset("Quiet focus", "Still, silent, plain. Progress still counts.", Modifier.weight(1f)) {
                        Comfort.set(Comfort.stillMotion, true); Comfort.set(Comfort.plainBackground, true); Comfort.set(Comfort.haptics, false); Comfort.set(Comfort.rewards, false)
                        BenchFeelPrefs.sound = false; BenchFeelPrefs.buzz = false; BenchFeelPrefs.calm = true; BenchFeelPrefs.save()
                    }
                    Preset("Full forge", "Sparks, sound, buzz and every reward.", Modifier.weight(1f)) {
                        Comfort.set(Comfort.stillMotion, false); Comfort.set(Comfort.plainBackground, false); Comfort.set(Comfort.haptics, true); Comfort.set(Comfort.rewards, true)
                        BenchFeelPrefs.sound = true; BenchFeelPrefs.buzz = true; BenchFeelPrefs.calm = false; BenchFeelPrefs.save()
                        Anvil.tink(4)
                    }
                }
            }
            item { Group("Seeing") }
            item { Toggle("Larger text", "About 15% bigger everywhere, on top of your phone's font size.", Comfort.largeText) }
            item { Toggle("Plain background", "Hide the blueprint grid behind screens for a calmer page.", Comfort.plainBackground) }
            item { Toggle("Still motion", "No pulsing skill nodes or celebration pops. Diagrams still play when you tap them.", Comfort.stillMotion) }
            item { Group("Feeling") }
            item { Toggle("Haptic ticks", "A small buzz when you tick a step, and a double buzz when a timer ends.", Comfort.haptics) }
            item {
                // the anvil sound lives in bench feel; shown here too so every sense is in one place
                SimpleToggle("Anvil sound", "A short ring when you tick a step, clear a drill or log good work.", BenchFeelPrefs.sound) {
                    BenchFeelPrefs.sound = it; BenchFeelPrefs.save(); if (it) Anvil.tink(3)
                }
            }
            item { Toggle("Rewards and pop-ups", "EXP pops, achievement toasts and rank-ups. Off still counts your progress, quietly.", Comfort.rewards) }
            item { Group("Pacing") }
            item { Toggle("Break nudges", "After a forge timer session, offer a 5 or 10 minute rest and call you back after it.", Comfort.breakNudges) }
        }
    }
}

@Composable
private fun Preset(title: String, line: String, modifier: Modifier, onClick: () -> Unit) {
    Plate(modifier, accent = Forge.Mithril, padding = 14.dp, onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
        Text(line, style = MaterialTheme.typography.bodySmall, color = Forge.Muted)
    }
}

@Composable
private fun SimpleToggle(title: String, line: String, on: Boolean, set: (Boolean) -> Unit) {
    Plate(Modifier.padding(horizontal = 16.dp), accent = if (on) Forge.Mithril else Forge.Line, padding = 14.dp) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { set(!on) }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = on, onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Forge.Void, checkedTrackColor = Forge.Mithril,
                    uncheckedThumbColor = Forge.Muted, uncheckedTrackColor = Forge.Deep, uncheckedBorderColor = Forge.LineHi,
                ),
            )
        }
    }
}

@Composable
private fun Group(title: String) {
    Eyebrow(title, Forge.Mithril, Modifier.padding(start = 20.dp, top = 14.dp))
}

@Composable
private fun Toggle(title: String, line: String, state: MutableState<Boolean>) {
    Plate(Modifier.padding(horizontal = 16.dp), accent = if (state.value) Forge.Mithril else Forge.Line, padding = 14.dp) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Switch) { Comfort.set(state, !state.value) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = Forge.Muted)
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.value,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Forge.Void, checkedTrackColor = Forge.Mithril,
                    uncheckedThumbColor = Forge.Muted, uncheckedTrackColor = Forge.Deep, uncheckedBorderColor = Forge.LineHi,
                ),
            )
        }
    }
}

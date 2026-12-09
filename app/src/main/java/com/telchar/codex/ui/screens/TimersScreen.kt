package com.telchar.codex.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SectionTitle
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlinx.coroutines.delay

/** A bench job with its usual time, from the Codex. */
data class BenchTimer(val name: String, val seconds: Int, val note: String)

val TIMER_PRESETS = listOf(
    BenchTimer("Pickle after soldering", 5 * 60, "Warm pickle, 1–10 min until the fire scale lifts. Copper tongs only."),
    BenchTimer("Liver of sulphur dip", 30, "Dip in short bursts and rinse between: patina builds gold, rose, blue, then black."),
    BenchTimer("Enamel firing", 2 * 60, "760–850 °C for 1–3 min: pull it at orange-peel for a matte coat, glassy for the last firing."),
    BenchTimer("Investment bench set", 9 * 60, "Mix, vacuum and pour within the working time, then leave the flask still until it sets."),
    BenchTimer("Investment cure before burnout", 60 * 60, "At least an hour, ideally two, before the flask goes in the kiln."),
    BenchTimer("Tumble polish", 45 * 60, "Steel shot and burnishing compound, 30 min to 2 h. Check every half hour."),
    BenchTimer("Ultrasonic clean", 5 * 60, "Never with emerald, opal, pearl, or fracture-filled stones."),
    BenchTimer("Two-part epoxy set", 5 * 60, "Handle once set, full strength after 24 h."),
)

/** Running timers live outside any one screen, so leaving the page doesn't stop them. */
object RunningTimers {
    data class Running(val id: Long, val name: String, val endsAt: Long, val total: Long)
    val list = mutableStateListOf<Running>()
    fun start(name: String, seconds: Int) { val now = System.currentTimeMillis(); list += Running(now, name, now + seconds * 1000L, seconds * 1000L) }
    fun stop(id: Long) { list.removeAll { it.id == id } }
}

private fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

@Composable
fun TimersScreen(nav: Nav) {
    var now by androidx.compose.runtime.remember { mutableLongStateOf(System.currentTimeMillis()) }
    var custom by rememberSaveable { mutableStateOf("10") }
    val view = LocalView.current
    val running = RunningTimers.list
    val rang = androidx.compose.runtime.remember { mutableSetOf<Long>() }
    LaunchedEffect(Unit) {
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull()
        try {
            while (true) {
                now = System.currentTimeMillis()
                view.keepScreenOn = running.any { it.endsAt > now }
                running.filter { it.endsAt <= now && it.id !in rang }.forEach { rang += it.id; tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1200) }
                delay(250)
            }
        } finally { tone?.release(); view.keepScreenOn = false }
    }
    ScreenBox {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header("Bench Timers", "At the bench", accent = Forge.Ember, onBack = { nav.back() }) }
            item { Text("Timers keep running if you look at another page, and the screen stays awake while one runs. They chime when done.", color = Forge.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
            if (running.isNotEmpty()) {
                item { Column(Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp)) { SectionTitle("Running", accent = Forge.Ember) } }
                items(running.toList(), key = { it.id }) { r ->
                    val left = r.endsAt - now; val done = left <= 0
                    Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = if (done) Forge.Gold else Forge.Ember, onClick = { RunningTimers.stop(r.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text)
                                Text(if (done) "Done · tap to clear" else "Tap to cancel", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                            }
                            Text(if (done) "DONE" else clock(left), style = MaterialTheme.typography.headlineSmall.copy(fontFamily = Mono), color = if (done) Forge.Gold else Forge.Ember)
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { (1 - left.toFloat() / r.total).coerceIn(0f, 1f) }, color = if (done) Forge.Gold else Forge.Ember, trackColor = Forge.Line, drawStopIndicator = {}, modifier = Modifier.height(3.dp))
                    }
                }
            }
            item { Column(Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp)) { SectionTitle("Start a timer", "Usual times from the Codex", accent = Forge.Gold) } }
            items(TIMER_PRESETS) { p ->
                Plate(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), accent = Forge.Gold, onClick = { RunningTimers.start(p.name, p.seconds) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall, color = Forge.Text, modifier = Modifier.weight(1f))
                        Text(clock(p.seconds * 1000L), style = MaterialTheme.typography.titleMedium.copy(fontFamily = Mono), color = Forge.Gold)
                    }
                    Text(p.note, style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
                }
            }
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Eyebrow("Your own", Forge.Gold)
                    Field("Minutes", custom) { custom = it }
                    Plate(accent = Forge.Gold, onClick = { num(custom)?.takeIf { it > 0 }?.let { RunningTimers.start("${custom.trim()} min timer", (it * 60).toInt()) } }) {
                        Text("Start ${custom.trim()} min", color = Forge.Gold, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

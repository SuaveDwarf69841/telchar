package com.telchar.codex.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.theme.Forge
import kotlinx.coroutines.delay

/**
 * A game-style "system window": a dark holographic panel with glowing corner brackets,
 * faint scan lines and a framed title, used for the smith's status and quests.
 */
@Composable
fun SystemWindow(title: String, modifier: Modifier = Modifier, accent: Color = Forge.Mithril, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xEB0E202C), Color(0xF2070E14))))
            .border(1.dp, accent.copy(alpha = 0.55f))
            .drawBehind {
                var y = 0f
                while (y < size.height) { drawLine(accent.copy(alpha = 0.035f), Offset(0f, y), Offset(size.width, y), 1f); y += 3.dp.toPx() }
                val i = 4.dp.toPx(); val l = 14.dp.toPx(); val w = 2.dp.toPx()
                listOf(Offset(i, i) to Offset(1f, 1f), Offset(size.width - i, i) to Offset(-1f, 1f),
                    Offset(i, size.height - i) to Offset(1f, -1f), Offset(size.width - i, size.height - i) to Offset(-1f, -1f)).forEach { (o, d) ->
                    drawLine(accent, o, Offset(o.x + d.x * l, o.y), w); drawLine(accent, o, Offset(o.x, o.y + d.y * l), w)
                }
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        SystemTitle(title, accent)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun SystemTitle(title: String, accent: Color = Forge.Mithril) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, accent))))
        Text(
            title.uppercase(), color = accent, letterSpacing = 4.sp, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp).border(1.dp, accent).background(accent.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(accent, Color.Transparent))))
    }
}

/**
 * The rank token: a gold-rimmed hex with an engraved ember face and a metal letter, finished in
 * holo foil. Every part is sized from the token itself, so it reads the same on the Hall's small
 * status strip as on the Tree's larger status window.
 */
@Composable
fun RankHex(letter: String, modifier: Modifier = Modifier.size(74.dp, 84.dp)) {
    // a holo token: it leans with the phone and a foil band slides across it
    val tilt = rememberPhoneTilt()
    val light = rememberFoilLight(tilt)
    val hex = androidx.compose.foundation.shape.GenericShape { sz, _ ->
        moveTo(sz.width / 2, 0f); lineTo(sz.width, sz.height * .25f); lineTo(sz.width, sz.height * .75f)
        lineTo(sz.width / 2, sz.height); lineTo(0f, sz.height * .75f); lineTo(0f, sz.height * .25f); close()
    }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier
            .graphicsLayer {
                rotationY = tilt.x * 18f; rotationX = -tilt.y * 14f
                cameraDistance = 10f * density
            }
            .clip(hex)
            .holoFoil(light.x, light.y, strength = 0.26f),
        contentAlignment = Alignment.Center,
    ) {
        val h = maxHeight
        val showLabel = h >= 70.dp
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val hh = size.height
            fun hexPath(inset: Float) = Path().apply {
                val iw = w - inset * 2; val ih = hh - inset * 2
                moveTo(inset + iw / 2, inset); lineTo(inset + iw, inset + ih * .25f); lineTo(inset + iw, inset + ih * .75f)
                lineTo(inset + iw / 2, inset + ih); lineTo(inset, inset + ih * .75f); lineTo(inset, inset + ih * .25f); close()
            }
            // the rim: polished gold, light and dark bands like a struck coin's edge
            drawPath(hexPath(0f), Brush.linearGradient(listOf(Color(0xFFF5D77F), Color(0xFF8A6A24), Color(0xFFFFF1B8), Color(0xFFA17D2C), Color(0xFFF5D77F)), Offset.Zero, Offset(w, hh)))
            // the face: dark ember enamel set inside a thin dark bevel
            val rim = w * 0.055f
            val face = hexPath(rim)
            drawPath(face, Brush.radialGradient(listOf(Color(0xFF5A240A), Color(0xFF1A0904)), center = Offset(w / 2, hh * .4f), radius = w * .75f))
            // sunburst engraving radiating from behind the letter
            clipPath(face) {
                val c = Offset(w / 2, hh * .46f)
                for (i in 0 until 30) {
                    val a = Math.toRadians(i * 12.0)
                    drawLine(Color(0x14FFD296), c, Offset(c.x + w * Math.cos(a).toFloat(), c.y + w * Math.sin(a).toFloat()), strokeWidth = w * 0.016f)
                }
                drawRect(Brush.radialGradient(listOf(Color(0x47FFAA5A), Color.Transparent), center = Offset(w / 2, hh * .42f), radius = w * .45f))
            }
            drawPath(face, Color(0xE61A0E04), style = Stroke(w * 0.02f))
            // an engraved inner ring, kept clear of the letter
            drawPath(hexPath(rim + w * 0.075f), Brush.linearGradient(listOf(Color(0x8CFFF1B8), Color(0x408A6A24), Color(0x66FFF1B8)), Offset.Zero, Offset(w, hh)), style = Stroke(w * 0.013f))
        }
        // the letter and label scale with the token; on a small token the label is left off so the letter has room
        val density = androidx.compose.ui.platform.LocalDensity.current
        val letterSp = with(density) { (h * if (showLabel) 0.42f else 0.5f).toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = if (showLabel) h * 0.04f else 0.dp)) {
            Text(
                letter, fontSize = letterSp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.headlineLarge.copy(
                    brush = Brush.verticalGradient(0f to Color(0xFFFFFAF0), 0.45f to Color(0xFFFFE0A8), 0.6f to Color(0xFFD99A42), 1f to Color(0xFFFFF1C9)),
                    shadow = androidx.compose.ui.graphics.Shadow(Forge.Ember, blurRadius = 18f),
                    lineHeight = letterSp,
                    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                ),
            )
            if (showLabel) Text(
                "RANK", color = Color(0xFFF5D77F), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
                fontSize = with(density) { (h * 0.11f).toSp() }, letterSpacing = with(density) { (h * 0.025f).toSp() },
            )
        }
    }
}

/**
 * Watches the mastered skills and shows a system message for each new one, and a
 * full-screen rank-up when the smith climbs a rank. Place it over the whole app.
 */
/** The forge timer: one focus session at a time, shared by every screen. */
object ForgeTimer {
    var minutes by androidx.compose.runtime.mutableIntStateOf(0)
    var endsAt by androidx.compose.runtime.mutableLongStateOf(0L)
    val running get() = endsAt > 0L
    /** True while the running timer is a rest, not a work session. */
    var isBreak by androidx.compose.runtime.mutableStateOf(false)
    /** Minutes of work just finished, while a break is being offered; 0 when none is. */
    var offerBreak by androidx.compose.runtime.mutableIntStateOf(0)
    /** Steps ticked when this work session began, while its sudden quest is open; -1 when none is. */
    var suddenBase by androidx.compose.runtime.mutableIntStateOf(-1)
    fun start(m: Int) { offerBreak = 0; isBreak = false; minutes = m; endsAt = System.currentTimeMillis() + m * 60_000L }
    fun startBreak(m: Int) { start(m); isBreak = true }
    fun stop() { endsAt = 0L; minutes = 0; isBreak = false; suddenBase = -1 }
    /** A short rest scaled to the work: five minutes after up to 25, ten after longer. */
    fun breakFor(workMinutes: Int) = if (workMinutes > 25) 10 else 5
}

/** A short double buzz, so a timer ending is noticed even mid-task with eyes on the bench. */
fun buzz(context: android.content.Context, long: Boolean = true) {
    if (!com.telchar.codex.data.Comfort.haptics.value) return
    runCatching {
        @Suppress("DEPRECATION")
        val v = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator ?: return
        if (long) v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1))
        else v.vibrate(android.os.VibrationEffect.createOneShot(30, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

/** Small row of focus-session buttons. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TimerChips(color: Color = Forge.Ember) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(5, 15, 25).forEach { m -> com.telchar.codex.ui.components.Tag("⏱ $m min", color) { ForgeTimer.start(m) } }
    }
}

@Composable
fun BoxScope.SystemAlerts() {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val mastered by progress.mastered
    val tree = codex.tree ?: return
    val discIds = remember(codex) { codex.disciplines.map { it.id } }
    fun standing(m: Set<String>) = tree.standing(m, { codex.technique(it)?.discipline }, discIds)
    val steps by progress.stepChecks
    val log by progress.log
    val daily by progress.daily
    val achieved by progress.achievements
    val goal by progress.goal
    var last by remember { mutableStateOf(mastered) }
    var lastSteps by remember { mutableStateOf(steps.size) }
    var toast by remember { mutableStateOf<Pair<String, String>?>(null) }
    val queue = remember { androidx.compose.runtime.mutableStateListOf<Pair<String, String>>() }
    var rankUp by remember { mutableStateOf<com.telchar.codex.data.SkillTree.Standing?>(null) }
    var expPop by remember { mutableStateOf(0) }
    LaunchedEffect(mastered) {
        val added = mastered - last
        val before = standing(last)
        last = mastered
        val id = added.firstOrNull() ?: return@LaunchedEffect
        val after = standing(mastered)
        queue += "Skill mastered · ${codex.technique(id)?.title ?: id}" to "+100 EXP · ${after.mastered} of ${after.total} skills on the grid"
        com.telchar.codex.data.Forge.rollLoot(id, id in tree.capstones, progress.loot.value)?.let { progress.addLoot(it); queue += "Loot dropped · Title: $it" to "Equipped. Change it on the Achievements page" }
        if (id in tree.capstones && id !in progress.bosses.value) {
            progress.bossDefeated(id); progress.addBonus(com.telchar.codex.data.Forge.BOSS_EXP)
            queue += "Boss defeated · ${codex.technique(id)?.title ?: id}" to "+${com.telchar.codex.data.Forge.BOSS_EXP} EXP bounty"
        }
        if (after.index > before.index) rankUp = after
        if (id in goal && tree.route(goal).all { it in mastered }) progress.questFinished()
    }
    LaunchedEffect(steps.size) {
        if (steps.size > lastSteps) { expPop++ }
        lastSteps = steps.size
        val base = ForgeTimer.suddenBase
        if (ForgeTimer.running && base >= 0 && steps.size - base >= com.telchar.codex.data.Forge.SUDDEN_STEPS) {
            ForgeTimer.suddenBase = -1
            progress.addBonus(com.telchar.codex.data.Forge.SUDDEN_EXP)
            queue += "Sudden quest cleared" to "+${com.telchar.codex.data.Forge.SUDDEN_EXP} EXP · the iron was hot"
        }
    }
    // a work session opens a sudden quest: a small, concrete target with a clock on it
    LaunchedEffect(ForgeTimer.endsAt) {
        if (ForgeTimer.running && !ForgeTimer.isBreak) {
            ForgeTimer.suddenBase = steps.size
            queue += "Sudden quest" to "tick ${com.telchar.codex.data.Forge.SUDDEN_STEPS} steps before the timer ends · +${com.telchar.codex.data.Forge.SUDDEN_EXP} EXP"
        }
    }
    // weekly quests: claimed once, the moment the fourth clears
    val weeklyClaimed by progress.weekly
    LaunchedEffect(log, weeklyClaimed) {
        val week = com.telchar.codex.data.Forge.weekOf(com.telchar.codex.data.today())
        if (week !in weeklyClaimed && com.telchar.codex.data.Forge.weeklyQuests(log).all { it.done }) {
            progress.claimWeekly(week)
            queue += "Weekly quests cleared" to "+${com.telchar.codex.data.Forge.WEEKLY_EXP} EXP bonus"
        }
    }
    // level-ups: frequent early on, each one announced, so progress is felt session by session
    val exp = rememberExp()
    var levelUp by remember { mutableStateOf(0) }
    var lastLevel by remember { mutableStateOf(com.telchar.codex.data.Forge.level(exp).level) }
    LaunchedEffect(exp) {
        val lv = com.telchar.codex.data.Forge.level(exp)
        if (lv.level > lastLevel) {
            queue += "Level up · Lv. ${lv.level}" to "${lv.need} EXP to the next level"
            levelUp = lv.level
        }
        lastLevel = lv.level
    }
    // once a day the System greets you and points at today's quests
    LaunchedEffect(Unit) {
        val prefs = ctx.getSharedPreferences("telchar_system", android.content.Context.MODE_PRIVATE)
        val day = com.telchar.codex.data.today()
        if (prefs.getString("greeted", null) != day) {
            prefs.edit().putString("greeted", day).apply()
            delay(1200)
            val away = com.telchar.codex.data.Forge.daysAway(log)
            queue += (if (away >= 3) "Welcome back, Smith" else "Daily quests have arrived") to
                (if (away >= 3) "the forge kept warm · your streak resumes today" else "three quests on the Tree tab · +50 EXP for all three")
        }
    }
    // Daily bonus and achievements, checked whenever anything changes.
    // Forge timer: tick, embers and the finish reward.
    if (ForgeTimer.running) {
        var now by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(ForgeTimer.endsAt) {
            while (ForgeTimer.running) {
                now = System.currentTimeMillis()
                if (now >= ForgeTimer.endsAt) {
                    val m = ForgeTimer.minutes
                    val wasBreak = ForgeTimer.isBreak
                    ForgeTimer.stop()
                    buzz(ctx)
                    if (wasBreak) {
                        queue += "Break over" to "the bench is waiting when you are"
                    } else {
                        progress.sessionDone(m)
                        queue += "Forge session complete · $m min" to "+$m EXP · the fire held"
                        if (com.telchar.codex.data.Comfort.breakNudges.value) ForgeTimer.offerBreak = m
                    }
                    break
                }
                delay(1000)
            }
        }
        val total = ForgeTimer.minutes * 60_000f
        val left = (ForgeTimer.endsAt - now).coerceAtLeast(0)
        val done = (1f - left / total).coerceIn(0f, 1f)
        val resting = ForgeTimer.isBreak
        val tint = if (resting) Forge.Mithril else Forge.Ember
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().aboveTabBar()
                .background(if (resting) Color(0xF0061214) else Color(0xF0120A06)).border(1.dp, tint).padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (resting) "☕" else "🔥".repeat(1 + (done * 4).toInt()), modifier = Modifier.width(78.dp))
            Column(Modifier.weight(1f)) {
                val sudden = ForgeTimer.suddenBase
                Text(
                    (if (resting) "BREAK · " else "FORGE TIMER · ") + "%d:%02d".format(left / 60000, (left / 1000) % 60) +
                        if (!resting && sudden >= 0) "  ·  QUEST ${(steps.size - sudden).coerceIn(0, com.telchar.codex.data.Forge.SUDDEN_STEPS)}/${com.telchar.codex.data.Forge.SUDDEN_STEPS}" else "",
                    color = tint, style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).background(Forge.Line)) {
                    Box(Modifier.fillMaxWidth(done).height(4.dp).background(if (resting) Brush.horizontalGradient(listOf(Forge.MithrilDim, Forge.Mithril)) else Brush.horizontalGradient(listOf(Forge.Ember, Color(0xFFFFD9A8)))))
                }
            }
            if (!resting) Box(
                Modifier.height(36.dp).border(1.dp, Forge.Ember.copy(alpha = 0.6f)).clickable(onClickLabel = "Open focus room") { Focus.open = true }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text("FORGE WITH ME", color = Color(0xFFFFD9A8), style = MaterialTheme.typography.labelSmall) }
            Box(
                Modifier.size(48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Stop timer") { ForgeTimer.stop() },
                contentAlignment = Alignment.Center,
            ) { Text("✕", color = Forge.Muted, style = MaterialTheme.typography.titleMedium) }
        }
    }
    // after a work session: a nudge to rest, since hyperfocus rarely stops by itself
    if (!ForgeTimer.running && ForgeTimer.offerBreak > 0) {
        val mins = ForgeTimer.breakFor(ForgeTimer.offerBreak)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().aboveTabBar()
                .background(Color(0xF0061214)).border(1.dp, Forge.Mithril).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text("Good session. Rest your eyes and hands?", color = Forge.Text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag("☕ $mins min break", Forge.Mithril) { ForgeTimer.startBreak(mins) }
                Tag("Skip", Forge.Muted) { ForgeTimer.offerBreak = 0 }
            }
        }
    }
    LaunchedEffect(mastered, steps.size, log, progress.questsDone.value) {
        val day = com.telchar.codex.data.today()
        if (day !in daily && com.telchar.codex.data.Forge.dailyQuests(codex, tree, log, mastered) { progress.setTodaySkillQuest(it) }.all { it.done }) {
            progress.claimDaily(day); queue += "Daily quests cleared" to "+50 EXP bonus"
        }
        val st = com.telchar.codex.data.Forge.stats(codex, tree, steps.size, mastered, progress.daily.value.size, log, progress.questsDone.value, progress.sessions.value.size)
        com.telchar.codex.data.Forge.achievements.filter { it.name !in progress.achievements.value && it.test(st) }.forEach {
            progress.unlock(it.name); queue += "Achievement unlocked · ${it.glyph} ${it.name}" to it.description
        }
    }
    LaunchedEffect(queue.size, toast) {
        if (toast == null && queue.isNotEmpty()) {
            val next = queue.removeAt(0)
            // with rewards off, only the timer still speaks up: progress is counted quietly
            if (!com.telchar.codex.data.Comfort.rewards.value && !next.first.startsWith("Forge") && !next.first.startsWith("Break")) return@LaunchedEffect
            toast = next
            delay(2600)
            toast = null
            delay(300)
        }
    }
    val still = com.telchar.codex.ui.theme.rememberReduceMotion()
    if (expPop > 0 && !still && com.telchar.codex.data.Comfort.rewards.value) {
        val a = remember(expPop) { Animatable(0f) }
        LaunchedEffect(expPop) { a.animateTo(1f, androidx.compose.animation.core.tween(1000)) }
        if (a.value < 1f) Text(
            "+10 EXP", color = Forge.Mithril, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = (110 + 60 * a.value).dp).graphicsLayerAlpha(1f - a.value),
        )
    }
    AnimatedVisibility(
        toast != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut() + slideOutVertically { -it / 3 },
    ) {
        val t = toast ?: ("" to "")
        Column(Modifier.fillMaxWidth().background(Color(0xF5071016)).border(1.dp, Forge.Mithril).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SystemTitle("System") }
                // close this message now instead of waiting for it to fade
                Box(
                    Modifier.size(44.dp).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Close message") { toast = null },
                    contentAlignment = Alignment.Center,
                ) { Text("✕", color = Forge.Muted, style = MaterialTheme.typography.titleMedium) }
            }
            Column(Modifier.padding(end = 10.dp)) {
                Text(t.first, color = Forge.Text, style = MaterialTheme.typography.bodyLarge)
                Text(t.second.uppercase(), color = Forge.Muted, style = MaterialTheme.typography.labelSmall)
                if (queue.isNotEmpty()) {
                    Text(
                        "Close all · ${queue.size} more waiting",
                        style = MaterialTheme.typography.labelMedium, color = Forge.Mithril,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { queue.clear(); toast = null }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
    // a brief level-up flash in the middle of the screen: big enough to feel, gone in under two seconds
    if (levelUp > 0 && rankUp == null && com.telchar.codex.data.Comfort.rewards.value) {
        val shown = levelUp
        val a = remember(shown) { Animatable(if (still) 1f else 0f) }
        LaunchedEffect(shown) {
            if (!still) a.animateTo(1f, androidx.compose.animation.core.tween(260))
            delay(1400)
            if (!still) a.animateTo(0f, androidx.compose.animation.core.tween(300))
            levelUp = 0
        }
        Column(
            Modifier.align(Alignment.Center).alpha(a.value).scale(0.92f + 0.08f * a.value)
                .background(Brush.radialGradient(listOf(Color(0xE60A2A2E), Color(0x00070E14))))
                .clickable(remember { MutableInteractionSource() }, null) { levelUp = 0 }
                .padding(horizontal = 48.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("LEVEL UP", color = Forge.Mithril, letterSpacing = 8.sp, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Lv. $shown", color = Forge.Text, fontSize = 56.sp, fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.displayLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(Forge.Mithril, blurRadius = 40f)),
            )
        }
    }
    if (!com.telchar.codex.data.Comfort.rewards.value) rankUp = null
    rankUp?.let { s ->
        val pop = remember(s) { Animatable(0.3f) }
        LaunchedEffect(s) { if (still) pop.snapTo(1f) else pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
        Column(
            Modifier.fillMaxSize()
                .background(Brush.radialGradient(listOf(Color(0xF23C1808), Color(0xF7040609))))
                .clickable(remember { MutableInteractionSource() }, null) { rankUp = null },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text("RANK UP", color = Forge.Mithril, letterSpacing = 8.sp, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            // the new rank on a gold-rimmed holo card that sways until you dismiss it
            val tilt = rememberPhoneTilt()
            val light = rememberFoilLight(tilt)
            val sway = if (still) 0f else androidx.compose.animation.core.rememberInfiniteTransition(label = "sway").animateFloat(
                -1f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2500, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "sway",
            ).value
            val card = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .padding(vertical = 14.dp)
                    .scale(pop.value)
                    .graphicsLayer {
                        rotationY = sway * 10f + tilt.x * 16f; rotationX = sway * -4f - tilt.y * 12f
                        cameraDistance = 12f * density
                        shadowElevation = 24f * density; shape = card; clip = true
                        ambientShadowColor = Forge.Ember; spotShadowColor = Forge.Ember
                    }
                    .size(150.dp, 200.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF3A1A08), Color(0xFF120804))), card)
                    .border(2.dp, Brush.linearGradient(listOf(Color(0xFFF5D77F), Color(0xFF8A6A24), Color(0xFFFFF1B8), Color(0xFFA17D2C), Color(0xFFF5D77F))), card)
                    .holoFoil((light.x + sway * 0.25f).coerceIn(0f, 1f), light.y, strength = 0.32f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s.rank.letter, color = Color(0xFFFFE2B8), fontSize = 110.sp, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.displayLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFFFF6B3D), blurRadius = 60f)),
                )
            }
            Text(s.rank.name, color = Forge.Text, style = MaterialTheme.typography.headlineSmall)
            Text(s.next?.let { "Next: Rank ${it.letter} · ${it.name}" } ?: "The grid is complete.", color = Forge.Muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Text("TAP TO CONTINUE", color = Forge.Faint, letterSpacing = 3.sp, fontSize = 11.sp)
        }
    }
}

private fun Modifier.graphicsLayerAlpha(alpha: Float) = this.alpha(alpha.coerceIn(0f, 1f))

/**
 * Lifts a floating bar clear of the bottom tabs. The overlay covers the whole window, so it adds the
 * system navigation inset as well as the tab bar's own 80dp, then a small gap.
 */
private fun Modifier.aboveTabBar() = this.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 92.dp)

package com.telchar.codex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telchar.codex.data.Forge as Rules
import com.telchar.codex.ui.LocalCodex
import com.telchar.codex.ui.LocalProgress
import com.telchar.codex.ui.theme.Forge

/** Total EXP from everything the smith has done, read live from progress. */
@Composable
fun rememberExp(): Int {
    val progress = LocalProgress.current
    val steps by progress.stepChecks
    val mastered by progress.mastered
    val daily by progress.daily
    val sessions by progress.sessions
    val weekly by progress.weekly
    val bonus by progress.bonus
    return Rules.exp(steps.size, mastered.size, daily.size, sessions.sum(), weekly.size, bonus)
}

/** "LV. 7" with a glowing EXP bar and the numbers toward the next level. */
@Composable
fun LevelLine(exp: Int, modifier: Modifier = Modifier, accent: Color = Forge.Mithril) {
    val lv = Rules.level(exp)
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Level ${lv.level}, ${lv.into} of ${lv.need} EXP to the next" }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("LV.", color = accent, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(bottom = 3.dp))
            Spacer(Modifier.width(4.dp))
            Text("${lv.level}", color = Forge.Text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("${lv.into} / ${lv.need} EXP", style = MaterialTheme.typography.labelSmall, color = Forge.Muted, modifier = Modifier.padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(4.dp))
        GlowBar(lv.fraction, accent)
    }
}

/** A segmented system-style bar: ten cells that fill, the last one lit brighter. */
@Composable
fun GlowBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).background(Forge.Line.copy(alpha = 0.7f))) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.45f), color))),
        )
        // cell dividers give the bar its "system gauge" look and make small gains easier to see
        Row(Modifier.fillMaxWidth().height(6.dp)) {
            repeat(10) { i ->
                Spacer(Modifier.weight(1f))
                if (i < 9) Box(Modifier.width(2.dp).height(6.dp).background(Forge.Void))
            }
        }
    }
}

/**
 * The smith's status, small enough for the Hall: rank, level, EXP to the next level, streak and
 * today's quests. Tapping it opens the skill tree's full status window.
 */
@Composable
fun SmithStrip(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val tree = codex.tree ?: return
    val mastered by progress.mastered
    val log by progress.log
    val title by progress.title
    val standing = tree.standing(mastered, { codex.technique(it)?.discipline }, codex.disciplines.map { it.id })
    val quests = Rules.dailyQuests(codex, tree, log, mastered) { progress.setTodaySkillQuest(it) }
    val exp = rememberExp()
    SystemWindow("Status", modifier.clickable(onClickLabel = "Open the skill tree", onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RankHex(standing.rank.letter, Modifier.size(52.dp, 60.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(standing.rank.name, style = MaterialTheme.typography.titleMedium, color = Forge.Text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                title?.let { Text("“$it”", style = MaterialTheme.typography.labelSmall, color = Forge.Gold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                Spacer(Modifier.height(4.dp))
                LevelLine(exp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("🔥 ${Rules.streak(log)} day streak", style = MaterialTheme.typography.labelMedium, color = Forge.Muted, modifier = Modifier.weight(1f).padding(end = 8.dp))
            val done = quests.count { it.done }
            Text(
                if (done == quests.size) "DAILY QUESTS CLEAR ✓" else "DAILY QUESTS $done/${quests.size} ›",
                style = MaterialTheme.typography.labelMedium, color = if (done == quests.size) Forge.Mithril else Forge.Ember,
            )
        }
    }
}

/** This week's quests, with the bonus for clearing all of them. */
@Composable
fun WeeklyQuests(modifier: Modifier = Modifier) {
    val progress = LocalProgress.current
    val log by progress.log
    val weekly by progress.weekly
    val quests = Rules.weeklyQuests(log)
    val cleared = Rules.weekOf(com.telchar.codex.data.today()) in weekly
    SystemWindow("Weekly quests", modifier, accent = Forge.Mithril) {
        quests.forEach { q ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).border(1.dp, Forge.Mithril).background(if (q.done) Forge.Mithril else Color.Transparent), contentAlignment = Alignment.Center) {
                    if (q.done) Text("✓", color = Forge.Void, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(q.text, style = MaterialTheme.typography.bodyMedium, color = if (q.done) Forge.Muted else Forge.Text)
                    if (!q.done && q.need > 1) GlowBar(q.progress / q.need.toFloat(), Forge.Mithril, Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("${q.progress}/${q.need}", style = MaterialTheme.typography.labelMedium, color = Forge.Mithril)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            (if (cleared) "Week cleared · +${Rules.WEEKLY_EXP} EXP earned" else "Clear all four by Sunday for +${Rules.WEEKLY_EXP} EXP").uppercase(),
            style = MaterialTheme.typography.labelSmall, color = if (cleared) Forge.Mithril else Forge.Muted,
        )
    }
}

/** The nearest masterwork, faced as a boss with an HP bar that falls as you tick its steps. */
@Composable
fun BossWindow(onFight: (String) -> Unit, onRoute: (String) -> Unit, modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val tree = codex.tree ?: return
    val mastered by progress.mastered
    val steps by progress.stepChecks
    val boss = Rules.boss(tree, codex, mastered, steps) ?: return
    val t = codex.technique(boss.id) ?: return
    val red = Color(0xFFFF5A4E)
    SystemWindow(if (boss.sealed > 0) "Boss · sealed" else "Boss", modifier, accent = red) {
        Text(t.title, style = MaterialTheme.typography.titleLarge, color = Forge.Text)
        Text("MASTERWORK · BOUNTY +${Rules.BOSS_EXP} EXP AND A TITLE", style = MaterialTheme.typography.labelSmall, color = red)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("HP", color = red, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
            Text("${boss.left} / ${boss.hp}", style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
        }
        Spacer(Modifier.height(4.dp))
        GlowBar(boss.left / boss.hp.toFloat(), red)
        Spacer(Modifier.height(10.dp))
        Text(
            if (boss.sealed > 0) "Sealed. Master ${boss.sealed} more skill${if (boss.sealed == 1) "" else "s"} on its route to break the seal."
            else "Each step you tick strikes for 10. Mastering it lands the final blow.",
            style = MaterialTheme.typography.bodyMedium, color = Forge.Body,
        )
        Spacer(Modifier.height(10.dp))
        Tag(if (boss.sealed > 0) "⚑ Take the route" else "⚔ Fight ›", red) { if (boss.sealed > 0) onRoute(boss.id) else onFight(boss.id) }
    }
}

/** The attribute sheet: four bench strengths that grow with the disciplines you train. */
@Composable
fun AttributeSheet(modifier: Modifier = Modifier) {
    val codex = LocalCodex.current
    val progress = LocalProgress.current
    val steps by progress.stepChecks
    val mastered by progress.mastered
    val attrs = Rules.attributes(codex, steps, mastered)
    val top = attrs.maxOf { it.value }.coerceAtLeast(1)
    SystemWindow("Attributes", modifier, accent = Forge.Gold) {
        attrs.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).border(1.dp, Forge.Gold.copy(alpha = 0.6f)).background(Forge.Gold.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Text(a.glyph, color = Forge.Gold, fontSize = 15.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.name.uppercase(), color = Forge.Text, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${a.value}", color = if (a.value == top && top > 10) Forge.Gold else Forge.Text, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(3.dp))
                    GlowBar(a.value / top.toFloat(), Forge.Gold)
                    Text(a.blurb, style = MaterialTheme.typography.labelSmall, color = Forge.Muted, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("EVERY TICKED STEP +1 · EVERY MASTERED SKILL +5", style = MaterialTheme.typography.labelSmall, color = Forge.Faint)
    }
}

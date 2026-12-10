package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.telchar.codex.data.BenchMath
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.data.GEMS
import com.telchar.codex.data.METALS
import com.telchar.codex.data.Stones
import com.telchar.codex.ui.theme.Forge
import kotlin.math.roundToInt

private fun f1(x: Double) = "%.1f".format(x)
private fun f2(x: Double) = "%.2f".format(x)

/** A row of option chips in the calculators' own style. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pick(label: String, options: List<String>, selected: String, labels: List<String> = options, onPick: (String) -> Unit) {
    Eyebrow(label, Forge.Ember)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, o ->
            val on = o == selected
            Text(
                labels[i], style = MaterialTheme.typography.labelMedium, color = if (on) Forge.Ember else Forge.Muted,
                modifier = Modifier.border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
                    .background(if (on) Forge.Ember.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
                    .clickable { onPick(o) }.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Notes(vararg lines: String) {
    Plate(accent = Forge.Ember) {
        Eyebrow("Smith's notes", Forge.Ember)
        Spacer(Modifier.height(6.dp))
        lines.forEach { Bullet(it, Forge.Ember, "!") }
    }
}

@Composable
internal fun SizeConverter() {
    var mode by rememberSaveable { mutableStateOf("us") }
    var v by rememberSaveable { mutableStateOf("7") }
    Pick("I have a size in", listOf("us", "uk", "iso", "id"), mode, listOf("US / Canada", "UK / Australia", "Europe (ISO)", "Inside Ø mm")) { mode = it; v = "" }
    Field(when (mode) { "us" -> "US size, e.g. 7.25"; "uk" -> "UK letter, e.g. N½"; "iso" -> "ISO size (inside circumference mm)"; else -> "Inside diameter mm" }, v, text = mode == "uk") { v = it }
    val id = when (mode) {
        "us" -> num(v)?.let { BenchMath.usToId(it) }
        "uk" -> BenchMath.ukToUs(v)?.let { BenchMath.usToId(it) }
        "iso" -> num(v)?.let { BenchMath.isoToId(it) }
        else -> num(v)
    }
    if (id != null && id in 10.0..30.0) {
        val us = BenchMath.idToUs(id)
        Result("US / Canada", "%.2f".format((us * 4).roundToInt() / 4.0))
        Result("UK / Australia", BenchMath.usToUk(us))
        Result("Europe (ISO 8653)", "%.1f".format(BenchMath.idToIso(id)))
        Result("Japan (approx.)", BenchMath.idToJp(id).toString())
        Result("Inside diameter · circumference", "${f2(id)} mm · ${f1(BenchMath.idToIso(id))} mm")
        Notes(
            "Wide bands (6 mm and over) fit tighter: size up a quarter to a half.",
            "Fingers swell in heat and late in the day. Size at room temperature, not first thing in the morning.",
            "Measure a ring with a stepped mandrel at the middle of the band, not the edge.",
        )
    } else if (v.isNotBlank()) Text("That isn't a size I can read.", color = Forge.Muted)
}

@Composable
internal fun BlankLength() {
    var us by rememberSaveable { mutableStateOf("7") }
    var t by rememberSaveable { mutableStateOf("1.6") }
    var w by rememberSaveable { mutableStateOf("4") }
    var metal by rememberSaveable { mutableIntStateOf(0) }
    Field("US size", us) { us = it }
    Field("Stock thickness mm", t) { t = it }
    Field("Stock width mm", w) { w = it }
    MetalPick("Metal", metal) { metal = it }
    val s = num(us); val th = num(t); val wd = num(w)
    if (s != null && th != null) {
        val id = BenchMath.usToId(s); val len = BenchMath.blankLength(id, th)
        Result("Cut the blank", "${f1(len)} mm")
        if (wd != null) Result("Weight of the band", "${f2(BenchMath.grams(BenchMath.sheetMm3(len, wd, th), METALS[metal].density))} g")
        Notes(
            "This is the length along the middle of the metal (inside diameter plus one thickness, times π). Add about 0.5 mm if you file the ends square.",
            "D-shape and court profiles bend like flat stock of the same thickness, so the same length works.",
            "Close the seam tight with no light through it before soldering; solder never fills a gap well.",
        )
    }
}

@Composable
internal fun ShapeWeight() {
    var shape by rememberSaveable { mutableStateOf("sheet") }
    var a by rememberSaveable { mutableStateOf("50") }
    var b by rememberSaveable { mutableStateOf("20") }
    var c by rememberSaveable { mutableStateOf("1") }
    var metal by rememberSaveable { mutableIntStateOf(0) }
    Pick("Shape", listOf("sheet", "round", "square", "tube", "ball"), shape, listOf("Sheet", "Round wire", "Square wire", "Tube", "Ball / grain")) { shape = it }
    when (shape) {
        "sheet" -> { Field("Length mm", a) { a = it }; Field("Width mm", b) { b = it }; Field("Thickness mm", c) { c = it } }
        "round" -> { Field("Diameter mm", c) { c = it }; Field("Length mm", a) { a = it } }
        "square" -> { Field("Side mm", c) { c = it }; Field("Length mm", a) { a = it } }
        "tube" -> { Field("Outside diameter mm", b) { b = it }; Field("Wall mm", c) { c = it }; Field("Length mm", a) { a = it } }
        else -> Field("Diameter mm", c) { c = it }
    }
    MetalPick("Metal", metal) { metal = it }
    val x = num(a); val y = num(b); val z = num(c)
    val mm3 = when (shape) {
        "sheet" -> if (x != null && y != null && z != null) BenchMath.sheetMm3(x, y, z) else null
        "round" -> if (x != null && z != null) BenchMath.roundWireMm3(z, x) else null
        "square" -> if (x != null && z != null) BenchMath.squareWireMm3(z, x) else null
        "tube" -> if (x != null && y != null && z != null) BenchMath.tubeMm3(y, z, x) else null
        else -> z?.let { BenchMath.ballMm3(it) }
    }
    if (mm3 != null) {
        val g = BenchMath.grams(mm3, METALS[metal].density)
        Result(METALS[metal].name, "${f2(g)} g")
        Result("Troy ounces · pennyweight", "%.3f ozt · %.2f dwt".format(g / BenchMath.TROY_OZ_G, g / 1.55517384))
        Result("Volume", "${f1(mm3)} mm³")
    }
}

@Composable
internal fun Gauge() {
    var g by rememberSaveable { mutableStateOf("18") }
    var mm by rememberSaveable { mutableStateOf("1.0") }
    Field("AWG / B&S gauge", g) { g = it }
    num(g)?.let { Result("Gauge ${g.trim()} is", "${"%.3f".format(BenchMath.awgToMm(it))} mm") }
    Field("…or millimetres", mm) { mm = it }
    num(mm)?.takeIf { it > 0 }?.let { m ->
        val exact = BenchMath.mmToAwg(m); val near = exact.roundToInt()
        Result("Nearest gauge", "$near (exactly ${f1(exact)}) · ${"%.3f".format(BenchMath.awgToMm(near.toDouble()))} mm")
    }
    Notes(
        "Higher gauge, thinner metal: every 6 gauges halves the thickness.",
        "Common bench stock: 18 ga (1.0 mm) for ring shanks and back plates, 20 ga (0.8 mm) for jump rings, 26–28 ga (0.4–0.3 mm) for bezel strip.",
        "UK suppliers often sell by millimetre; SWG is a different scale, so check which one a supplier means.",
    )
}

@Composable
internal fun StoneCarats() {
    var cut by rememberSaveable { mutableStateOf("round") }
    var gem by rememberSaveable { mutableIntStateOf(0) }
    var size by rememberSaveable { mutableStateOf("6.5") }
    var ct by rememberSaveable { mutableStateOf("") }
    Pick("Cut", Stones.CUTS, cut) { cut = it }
    Pick("Gem", GEMS.indices.map { it.toString() }, gem.toString(), GEMS.map { it.name }) { gem = it.toInt() }
    Field("Length mm (diameter for rounds)", size) { size = it }
    num(size)?.takeIf { it > 0 }?.let { Result("Weighs about", "${f2(Stones.carats(cut, it, gem))} ct") }
    Field("…or carats wanted", ct) { ct = it }
    num(ct)?.takeIf { it > 0 }?.let { Result("Length for ${ct.trim()} ct", "${f2(Stones.sizeForCarats(cut, it, gem))} mm") }
    Notes(
        "Estimates assume standard proportions: deep or shallow stones of the same size weigh more or less.",
        "Coloured stones are heavier or lighter than diamond by their specific gravity: a 1 ct sapphire is smaller than a 1 ct diamond.",
        "Cut the seat to the stone in your hand, not the number: measure with a gauge.",
    )
}

@Composable
internal fun BezelStrip() {
    var l by rememberSaveable { mutableStateOf("8") }
    var w by rememberSaveable { mutableStateOf("6") }
    var t by rememberSaveable { mutableStateOf("0.4") }
    Field("Stone length mm", l) { l = it }
    Field("Stone width mm (same as length for round)", w) { w = it }
    Field("Bezel strip thickness mm", t) { t = it }
    val a = num(l); val b = num(w); val th = num(t)
    if (a != null && b != null && th != null) {
        Result("Cut the strip", "${f1(BenchMath.bezelLength(a, b, th))} mm")
        Notes(
            "Wrap the strip round the stone, mark the overlap and cut on the mark: better slightly tight, then stretch on a bezel mandrel.",
            "Fine silver or 22k bezels push over far more easily than sterling or 18k.",
            "Height: about a third of the stone's height above the girdle is enough to hold it; cabochons need more.",
        )
    }
}

@Composable
internal fun ChainCalc() {
    var len by rememberSaveable { mutableStateOf("450") }
    var id by rememberSaveable { mutableStateOf("5") }
    var wire by rememberSaveable { mutableStateOf("1.0") }
    var metal by rememberSaveable { mutableIntStateOf(0) }
    Field("Chain length mm (45 cm = 450)", len) { len = it }
    Field("Jump ring inside Ø mm (mandrel size)", id) { id = it }
    Field("Wire Ø mm", wire) { wire = it }
    MetalPick("Metal", metal) { metal = it }
    val L = num(len); val d = num(id); val w = num(wire)
    if (L != null && d != null && w != null && d > w) {
        val c = BenchMath.chain(L, d, w, METALS[metal].density)
        Result("Jump rings", "${c.rings}")
        Result("Wire to coil", "${f1(c.wireMm / 10)} cm (+10% for waste)")
        Result("Weight", "${f2(c.grams)} g")
        Notes(
            "Aspect ratio (inside Ø ÷ wire) decides the weave: 3 to 4 suits most maille, below 3 rings won't close round each other.",
            "Saw-cut rings close flush; pinch-cut rings leave a gap that catches hair.",
        )
    }
}

@Composable
internal fun MeltValue() {
    var g by rememberSaveable { mutableStateOf("10") }
    var metal by rememberSaveable { mutableIntStateOf(4) }
    var unit by rememberPref("melt.unit", "g")
    var price by rememberPref("melt.price.$metal", "")
    var pay by rememberPref("melt.pay", "100")
    Field("Weight in grams", g) { g = it }
    MetalPick("Metal", metal) { metal = it }
    Pick("Price is per", listOf("g", "oz"), unit, listOf("Gram of pure metal", "Troy ounce of pure metal")) { unit = it }
    Field("Price of the pure metal", price) { price = it }
    Field("Buyer pays % of melt", pay) { pay = it }
    val w = num(g); val p = num(price); val pc = num(pay) ?: 100.0
    val fine = BenchMath.fineness(METALS[metal].name)
    if (w != null) Result("Pure metal in it", "${f2(w * fine)} g (${"%.1f".format(fine * 1000)} fine)")
    if (w != null && p != null) {
        val perG = if (unit == "oz") p / BenchMath.TROY_OZ_G else p
        Result("Melt value", f2(BenchMath.meltValue(w, fine, perG)))
        if (pc < 100) Result("At $pc%", f2(BenchMath.meltValue(w, fine, perG, pc / 100)))
    }
    Notes("Look up today's spot price for gold, silver or platinum per troy ounce; refiners usually pay 80–97% of it.", "Keep filings and sweeps from each metal separate: mixed scrap is assayed at the lowest fineness.")
}

@Composable
internal fun JobQuote() {
    var g by rememberSaveable { mutableStateOf("5") }
    var perG by rememberPref("quote.perG", "")
    var waste by rememberPref("quote.waste", "10")
    var stones by rememberSaveable { mutableStateOf("0") }
    var hours by rememberSaveable { mutableStateOf("3") }
    var rate by rememberPref("quote.rate", "")
    var extras by rememberSaveable { mutableStateOf("0") }
    var markup by rememberPref("quote.markup", "100")
    var tax by rememberPref("quote.tax", "10")
    Eyebrow("Materials", Forge.Ember)
    Field("Metal weight g", g) { g = it }
    Field("Metal price per gram", perG) { perG = it }
    Field("Metal loss and sprues %", waste) { waste = it }
    Field("Stones (your cost)", stones) { stones = it }
    Field("Findings, casting, plating", extras) { extras = it }
    Eyebrow("Labour and margin", Forge.Ember)
    Field("Hours at the bench", hours) { hours = it }
    Field("Hourly rate", rate) { rate = it }
    Field("Markup on cost %", markup) { markup = it }
    Field("Tax %", tax) { tax = it }
    val q = BenchMath.quote(num(g) ?: 0.0, num(perG) ?: 0.0, num(waste) ?: 0.0, num(stones) ?: 0.0, num(hours) ?: 0.0, num(rate) ?: 0.0, num(extras) ?: 0.0, num(markup) ?: 0.0, num(tax) ?: 0.0)
    Result("Metal · stones · labour", "${f2(q.metal)} · ${f2(num(stones) ?: 0.0)} · ${f2(q.labour)}")
    Result("Cost to make", f2(q.cost))
    Result("Price before tax", f2(q.price))
    Result("Customer pays", f2(q.total))
    if (q.total > 0) {
        val journal = com.telchar.codex.ui.LocalJournal.current
        val ctx = androidx.compose.ui.platform.LocalContext.current
        Plate(accent = Forge.Gold, onClick = {
            journal.saveOrder(com.telchar.codex.data.Order(System.currentTimeMillis(), "", "New piece (${f2(num(g) ?: 0.0)} g)", quote = Math.round(q.total * 100) / 100.0, status = 1))
            android.widget.Toast.makeText(ctx, "Added to Commissions as a quote", android.widget.Toast.LENGTH_SHORT).show()
        }) { Text("Start a commission with this quote ›", style = MaterialTheme.typography.titleSmall, color = Forge.Gold) }
    }
    Notes("Your rate, markup, tax and metal price are remembered for next time.", "Price the metal at replacement cost, not what you paid: you'll restock at today's price.", "Quote design and CAD time separately from bench time; customers understand both.")
}

/** A text field value kept between visits, for figures like your hourly rate that rarely change. */
@Composable
internal fun rememberPref(key: String, default: String): androidx.compose.runtime.MutableState<String> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = androidx.compose.runtime.remember { ctx.getSharedPreferences("telchar_calc", android.content.Context.MODE_PRIVATE) }
    val state = androidx.compose.runtime.remember(key) { mutableStateOf(prefs.getString(key, default) ?: default) }
    androidx.compose.runtime.LaunchedEffect(key, state.value) { prefs.edit().putString(key, state.value).apply() }
    return state
}

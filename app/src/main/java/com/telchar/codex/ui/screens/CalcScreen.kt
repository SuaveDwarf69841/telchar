package com.telchar.codex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.Nav
import com.telchar.codex.ui.components.Bullet
import com.telchar.codex.ui.components.Eyebrow
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.Plate
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.components.SmallPlate
import com.telchar.codex.ui.forge.METALS
import com.telchar.codex.ui.theme.Forge
import com.telchar.codex.ui.theme.Mono
import kotlin.math.PI

data class Calc(val id: String, val title: String, val blurb: String)

val CALCULATORS = listOf(
    Calc("resize", "Ring resizing", "How much metal to add or remove to change a ring size."),
    Calc("convert", "Metal weight converter", "Same piece, different metal: convert weights, or wax to metal for casting."),
    Calc("alloy", "Karat alloy mixer", "How much fine gold and alloy to make a target karat."),
    Calc("sizes", "Ring size converter", "US, UK and Australian letters, European (ISO), Japanese and inside diameter."),
    Calc("blank", "Ring blank length", "How long to cut the stock for a band of a given size and thickness, and what it weighs."),
    Calc("weight", "Metal weight by shape", "Sheet, wire, square wire, tube or a cast ball: grams in any metal before you buy or cut."),
    Calc("gauge", "Wire and sheet gauge", "AWG (Brown & Sharpe) gauge to millimetres and back."),
    Calc("stone", "Stone carats and size", "Carat weight from millimetres for any cut and gem, or the size that makes a carat weight."),
    Calc("bezel", "Bezel strip length", "How long to cut bezel strip so it wraps the stone with a tight seam."),
    Calc("chain", "Chain and jump rings", "How many rings, how much wire and what it weighs for a chain of a given length."),
    Calc("melt", "Scrap and melt value", "What the precious metal in a piece is worth at today's price."),
    Calc("quote", "Job quote", "Metal, stones, labour and markup to a price for the customer."),
)

internal fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

@Composable
fun CalcScreen(nav: Nav, id: String) {
    val calc = CALCULATORS.firstOrNull { it.id == id } ?: return
    ScreenBox {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Header(calc.title, "Bench calculator", accent = Forge.Ember, onBack = { nav.back() })
            Text(calc.blurb, color = Forge.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (id) {
                    "resize" -> Resize()
                    "convert" -> Convert()
                    "alloy" -> Alloy()
                    "sizes" -> SizeConverter()
                    "blank" -> BlankLength()
                    "weight" -> ShapeWeight()
                    "gauge" -> Gauge()
                    "stone" -> StoneCarats()
                    "bezel" -> BezelStrip()
                    "chain" -> ChainCalc()
                    "melt" -> MeltValue()
                    "quote" -> JobQuote()
                }
            }
        }
    }
}

@Composable
internal fun Field(label: String, value: String, text: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (text) KeyboardType.Text else KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Forge.Ember, unfocusedBorderColor = Forge.Line, cursorColor = Forge.Ember),
    )
}

@Composable
internal fun Result(label: String, value: String) {
    Column(Modifier.fillMaxWidth().border(1.dp, Forge.Line, SmallPlate).background(Forge.Panel, SmallPlate).padding(12.dp)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Forge.Muted)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = Mono), color = Forge.Ember)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetalPick(label: String, selected: Int, onPick: (Int) -> Unit) {
    Eyebrow(label, Forge.Ember)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        METALS.forEachIndexed { i, m ->
            val on = i == selected
            Text(
                m.name, style = MaterialTheme.typography.labelMedium, color = if (on) Forge.Ember else Forge.Muted,
                modifier = Modifier.border(1.dp, if (on) Forge.Ember else Forge.Line, SmallPlate)
                    .background(if (on) Forge.Ember.copy(alpha = 0.1f) else Forge.Panel, SmallPlate)
                    .clickable { onPick(i) }.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Resize() {
    var from by rememberSaveable { mutableStateOf("7") }
    var to by rememberSaveable { mutableStateOf("8.5") }
    var t by rememberSaveable { mutableStateOf("1.6") }
    Field("Current US size", from) { from = it }
    Field("Target US size", to) { to = it }
    Field("Band thickness mm", t) { t = it }
    val a = num(from); val b = num(to); val th = num(t) ?: 0.0
    if (a != null && b != null) {
        val idA = 11.63 + 0.8128 * a; val idB = 11.63 + 0.8128 * b
        val dl = PI * (idB - idA)
        Result(if (dl >= 0) "Add to the shank" else "Remove from the shank", "%.2f mm".format(kotlin.math.abs(dl)))
        Result("New blank length (neutral axis)", "%.1f mm".format(PI * (idB + th)))
        Plate(accent = Forge.Ember) {
            Eyebrow("Smith's notes", Forge.Ember)
            Spacer(Modifier.height(6.dp))
            Bullet("Plain bands can be stretched on a mandrel by up to about one size; beyond that, cut and add or remove metal.", Forge.Ember, "!")
            Bullet("Add a piece of the same metal and profile and solder with hard solder; for gold use karat-matched solder.", Forge.Ember, "!")
            Bullet("Protect heat-sensitive stones (emerald, opal, tanzanite) or remove them before soldering.", Forge.Ember, "!")
        }
    }
}

@Composable
private fun Convert() {
    var w by rememberSaveable { mutableStateOf("5") }
    var a by rememberSaveable { mutableIntStateOf(0) }
    var b by rememberSaveable { mutableIntStateOf(4) }
    Field("Weight in grams (or wax grams)", w) { w = it }
    MetalPick("From", a) { a = it }
    MetalPick("To", b) { b = it }
    val g = num(w)
    if (g != null) {
        Result("${METALS[b].name}", "%.2f g".format(g * METALS[b].density / METALS[a].density))
        Result("From a wax model of $w g", "%.2f g + 30–50%% for sprues".format(g * METALS[b].density))
    }
}

@Composable
private fun Alloy() {
    var k by rememberSaveable { mutableStateOf("18") }
    var total by rememberSaveable { mutableStateOf("10") }
    var fine by rememberSaveable { mutableStateOf("") }
    Field("Target karat", k) { k = it }
    Field("Total weight wanted (g)", total) { total = it }
    Field("…or fine gold you have (g)", fine) { fine = it }
    val kk = num(k)?.coerceIn(1.0, 24.0)
    val tw = num(total); val fg = num(fine)
    if (kk != null) {
        if (fg != null && fg > 0) {
            val alloy = fg * (24 / kk - 1)
            Result("Alloy to add", "%.2f g".format(alloy))
            Result("Total ${"%.0f".format(kk)}k metal", "%.2f g".format(fg + alloy))
        } else if (tw != null) {
            Result("Fine gold", "%.2f g".format(tw * kk / 24))
            Result("Alloy (master alloy / Ag + Cu)", "%.2f g".format(tw - tw * kk / 24))
        }
        Text("Add a few hundredths of a gram extra fine gold so small melting losses never take you below the legal fineness.", color = Forge.Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

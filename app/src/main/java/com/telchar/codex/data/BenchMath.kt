package com.telchar.codex.data

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The arithmetic behind the bench calculators: plain functions, so they can be checked against trade charts. */
object BenchMath {
    // ---------- ring sizes ----------
    /** Inside diameter in mm for a US/Canada size (the trade formula: 0.8128 mm per size). */
    fun usToId(us: Double) = 11.63 + 0.8128 * us
    fun idToUs(id: Double) = (id - 11.63) / 0.8128

    /** ISO 8653 size, used across Europe: the inside circumference in mm. */
    fun idToIso(id: Double) = PI * id
    fun isoToId(iso: Double) = iso / PI

    private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"

    /** UK and Australian letter sizes run two letters per US size: US 6 is L½, US 7 is N½. */
    fun usToUk(us: Double): String {
        val idx = 2 * us + 0.5 // 1-based letter index, halves allowed
        val n = (idx * 2).roundToInt() / 2.0
        val whole = floor(n).toInt().coerceIn(1, 26)
        val half = n - floor(n) >= 0.5
        val base = LETTERS[whole - 1].toString()
        return if (whole == 26 && n > 26) "Z+${"%.1f".format(n - 26)}" else base + if (half) "½" else ""
    }

    /** The UK letter (with optional ½) back to a US size. */
    fun ukToUs(uk: String): Double? {
        val t = uk.trim().uppercase().replace("1/2", "½").replace(".5", "½")
        if (t.isEmpty()) return null
        val i = LETTERS.indexOf(t[0]); if (i < 0) return null
        val idx = i + 1 + if (t.contains("½")) 0.5 else 0.0
        return (idx - 0.5) / 2
    }

    /** Japanese sizes step 1 mm of circumference: JP n is about 40 + n mm round the inside (JP 9 is 49 mm, US 5). */
    fun idToJp(id: Double) = (PI * id - 40).roundToInt().coerceAtLeast(1)

    /** Blank length for a band: measured along the middle of the metal, so ID + thickness. */
    fun blankLength(id: Double, thickness: Double, allowance: Double = 0.0) = PI * (id + thickness) + allowance

    // ---------- metal by shape ----------
    fun sheetMm3(l: Double, w: Double, t: Double) = l * w * t
    fun roundWireMm3(dia: Double, l: Double) = PI * dia * dia / 4 * l
    fun squareWireMm3(side: Double, l: Double) = side * side * l
    fun tubeMm3(od: Double, wall: Double, l: Double) = PI / 4 * (od * od - (od - 2 * wall).coerceAtLeast(0.0).pow(2)) * l
    fun ballMm3(dia: Double) = PI / 6 * dia * dia * dia
    fun grams(mm3: Double, density: Double) = mm3 / 1000 * density

    // ---------- gauges ----------
    /** American Wire Gauge, also called Brown & Sharpe: 0 gauge is 8.25 mm, every 6 gauges halves the diameter. */
    fun awgToMm(g: Double) = 0.127 * 92.0.pow((36 - g) / 39)
    fun mmToAwg(mm: Double) = 36 - 39 * ln(mm / 0.127) / ln(92.0)

    // ---------- settings ----------
    /** Bezel strip length to wrap a stone, measured on the strip's centre line, plus a hair for the seam. */
    fun bezelLength(stoneL: Double, stoneW: Double, wall: Double): Double {
        val a = (stoneL + wall) / 2; val b = (stoneW + wall) / 2
        // Ramanujan's ellipse perimeter, exact for circles
        return PI * (3 * (a + b) - sqrt((3 * a + b) * (a + 3 * b))) + 0.2
    }

    // ---------- chain ----------
    data class Chain(val rings: Int, val wireMm: Double, val grams: Double)

    /** A simple 1-in-1 chain of round jump rings: each ring adds its inside diameter less one wire to the length. */
    fun chain(lengthMm: Double, ringId: Double, wire: Double, density: Double): Chain {
        val pitch = (ringId - wire).coerceAtLeast(0.2)
        val rings = kotlin.math.ceil(lengthMm / pitch).toInt().coerceAtLeast(1)
        val per = PI * (ringId + wire) + 0.0
        val total = per * rings
        return Chain(rings, total, grams(roundWireMm3(wire, total), density))
    }

    // ---------- money ----------
    /** Pure metal content of each alloy in Telchar's metal list, by name. */
    fun fineness(metalName: String): Double = when {
        metalName.startsWith("Fine silver") -> 0.999
        metalName.startsWith("Sterling") -> 0.925
        metalName.startsWith("9k") -> 0.375
        metalName.startsWith("14k") -> 0.585
        metalName.startsWith("18k") -> 0.750
        metalName.startsWith("22k") -> 0.916
        metalName.startsWith("Platinum 950") || metalName.startsWith("Palladium 950") -> 0.950
        else -> 1.0
    }

    const val TROY_OZ_G = 31.1034768

    /** Value of the precious metal in a piece: weight × fineness × price of the pure metal per gram. */
    fun meltValue(grams: Double, fineness: Double, purePerGram: Double, payout: Double = 1.0) = grams * fineness * purePerGram * payout

    data class Quote(val metal: Double, val stones: Double, val labour: Double, val cost: Double, val price: Double, val tax: Double, val total: Double)

    /** Cost to make, then the selling price with markup on the cost and tax on top. */
    fun quote(metalGrams: Double, metalPerGram: Double, wastePct: Double, stones: Double, hours: Double, rate: Double, extras: Double, markupPct: Double, taxPct: Double): Quote {
        val metal = metalGrams * (1 + wastePct / 100) * metalPerGram
        val labour = hours * rate
        val cost = metal + stones + labour + extras
        val price = cost * (1 + markupPct / 100)
        val tax = price * taxPct / 100
        return Quote(metal, stones, labour, cost, price, tax, price + tax)
    }
}

package com.telchar.codex.data

import kotlin.math.PI

/** Bench metals with their densities in g/cm³, used by the calculators and the journal. */
data class Metal(val name: String, val density: Double)

/** Gems with specific gravity and Mohs hardness. */
data class Gem(val name: String, val sg: Double, val mohs: Double)

val METALS = listOf(
    Metal("Sterling silver", 10.36), Metal("Fine silver", 10.49), Metal("9k yellow", 11.2),
    Metal("14k yellow", 13.1), Metal("18k yellow", 15.5), Metal("18k rose", 15.1),
    Metal("18k white", 15.9), Metal("22k yellow", 17.8), Metal("Platinum 950", 21.0),
    Metal("Palladium 950", 12.0), Metal("Copper", 8.96), Metal("Brass", 8.5), Metal("Titanium", 4.51),
)

val GEMS = listOf(
    Gem("Diamond", 3.52, 10.0), Gem("Moissanite", 3.21, 9.25), Gem("Sapphire", 4.0, 9.0), Gem("Ruby", 4.0, 9.0),
    Gem("Emerald", 2.72, 7.5), Gem("Aquamarine", 2.69, 7.5), Gem("Garnet", 4.05, 7.0), Gem("Amethyst", 2.65, 7.0),
    Gem("Topaz", 3.53, 8.0), Gem("Peridot", 3.34, 6.5), Gem("Tourmaline", 3.06, 7.0), Gem("Tanzanite", 3.35, 6.0),
    Gem("Opal", 2.15, 5.5), Gem("Moonstone", 2.57, 6.0), Gem("Cubic zirconia", 5.8, 8.0),
)

/** Stone weight from size, using the trade's estimating formulas with standard proportions. */
object Stones {
    val CUTS = listOf("round", "oval", "princess", "cushion", "emerald", "asscher", "radiant", "baguette", "pear", "marquise", "heart", "trillion", "cabochon")

    // width ÷ length, crown ÷ width, pavilion ÷ width for each cut's usual proportions
    private val SHAPE = mapOf(
        "round" to doubleArrayOf(1.0, 0.162, 0.431), "oval" to doubleArrayOf(0.72, 0.15, 0.43),
        "princess" to doubleArrayOf(1.0, 0.11, 0.62), "emerald" to doubleArrayOf(0.72, 0.12, 0.43),
        "cushion" to doubleArrayOf(0.9, 0.16, 0.45), "pear" to doubleArrayOf(0.62, 0.15, 0.43),
        "marquise" to doubleArrayOf(0.5, 0.15, 0.43), "heart" to doubleArrayOf(0.95, 0.14, 0.45),
        "cabochon" to doubleArrayOf(0.75, 0.45, 0.06), "baguette" to doubleArrayOf(0.33, 0.12, 0.5),
        "asscher" to doubleArrayOf(1.0, 0.13, 0.45), "radiant" to doubleArrayOf(0.8, 0.13, 0.5),
        "trillion" to doubleArrayOf(1.0, 0.12, 0.4),
    )

    /** Carats for a stone [len] mm long (the diameter for rounds). */
    fun carats(cut: String, len: Double, gem: Int): Double {
        val g = GEMS[gem.coerceIn(0, GEMS.lastIndex)]; val s = SHAPE[cut] ?: SHAPE.getValue("round")
        val w = len * s[0]; val crown = w * s[1]; val pav = w * s[2]; val girdle = w * 0.015
        val depth = crown + pav + 2 * girdle
        val sg = g.sg / 3.52
        return when (cut) {
            "round" -> len * len * depth * 0.0061 * sg
            "oval" -> ((len + w) / 2).let { it * it } * depth * 0.0062 * sg
            // a domed oval: half an ellipsoid on a short flat-backed base, weighed directly
            "cabochon" -> (PI / 6 * len * w * crown + PI / 4 * len * w * (pav + 2 * girdle)) / 1000 * g.sg / 0.2
            else -> {
                val k = when (cut) {
                    "princess", "baguette" -> 0.0083; "cushion" -> 0.0081; "emerald", "asscher", "radiant" -> 0.0080
                    "pear", "heart" -> 0.0059; "marquise" -> 0.00565; else -> 0.0057
                }
                len * w * depth * k * sg
            }
        }
    }

    /** Stone length that gives a carat weight: weight grows with the cube of size. */
    fun sizeForCarats(cut: String, ct: Double, gem: Int): Double = Math.cbrt(ct / carats(cut, 1.0, gem))
}

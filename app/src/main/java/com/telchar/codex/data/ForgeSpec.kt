package com.telchar.codex.data

import org.json.JSONObject

/**
 * A starting design for the Telchar Forge add-on for Blender, made from a guide: a ring shank and,
 * for setting guides, a stone and its setting. Saved as a ".tpiece" JSON file that the add-on opens.
 *
 * Names and ranges match the add-on (blender/telchar_forge/props.py and data.py), so a file made here
 * builds the same piece there. Units are millimetres; ring sizes are US.
 */
data class ForgeSpec(
    val from: String,
    val title: String,
    val us: Float = 7f,
    val profile: String = "COMFORT",
    val widthTop: Float = 2.6f,
    val widthBottom: Float = 2.0f,
    val thickTop: Float = 1.8f,
    val thickBottom: Float = 1.5f,
    val metal: String = "Sterling silver",
    val finish: String = "POLISHED",
    /** No stone for a plain band. */
    val stone: Stone? = null,
) {
    data class Stone(val gem: String = "Diamond", val shape: String = "round", val size: Float = 6.5f, val ratio: Float = 1f, val head: String = "PRONGS")

    /** Inside diameter in mm, the same formula the add-on uses. */
    val diameter get() = ForgeSpec.diameter(us)

    /**
     * Rough weight of the shank in grams: the mean circumference times the average cross-section,
     * scaled by how much of the rectangle the profile fills. Good to about ten per cent.
     */
    fun shankGrams(): Float {
        val w = (widthTop + widthBottom) / 2
        val th = (thickTop + thickBottom) / 2
        val fill = fills[profile] ?: 0.8f
        val mm3 = Math.PI.toFloat() * (diameter + th) * w * th * fill
        return mm3 / 1000f * (density[metal] ?: 10.36f)
    }

    fun toJson(): String = JSONObject()
        .put("telchar_piece", 1)
        .put("from", JSONObject().put("id", from).put("title", title))
        .put(
            "shank",
            JSONObject().put("us", us.toDouble()).put("profile", profile)
                .put("width_top", widthTop.toDouble()).put("width_bottom", widthBottom.toDouble())
                .put("thick_top", thickTop.toDouble()).put("thick_bottom", thickBottom.toDouble())
                .put("metal", metal).put("finish", finish),
        )
        .put(
            "stone",
            stone?.let { JSONObject().put("gem", it.gem).put("shape", it.shape).put("size", it.size.toDouble()).put("ratio", it.ratio.toDouble()).put("head", it.head) }
                ?: JSONObject.NULL,
        )
        .toString(1)

    companion object {
        val metals = listOf(
            "Sterling silver", "Fine silver", "9k yellow", "14k yellow", "18k yellow", "18k rose", "18k white",
            "22k yellow", "Platinum 950", "Palladium 950", "Copper", "Brass", "Titanium",
        )
        val gems = listOf(
            "Diamond", "Moissanite", "Sapphire", "Ruby", "Emerald", "Aquamarine", "Garnet", "Amethyst", "Topaz",
            "Peridot", "Tourmaline", "Tanzanite", "Opal", "Moonstone", "Cubic zirconia", "Quartz (clear)", "Spinel",
        )
        val shapes = listOf("round", "oval", "pear", "marquise", "cushion", "princess", "emerald", "asscher", "baguette", "trillion", "hexagon", "cabochon")
        val profiles = listOf("D" to "D shape", "COMFORT" to "Comfort fit", "COURT" to "Court", "FLAT" to "Flat", "FLAT_COURT" to "Flat court", "KNIFE" to "Knife edge")
        val heads = listOf("PRONGS" to "Prongs", "BEZEL" to "Bezel", "NONE" to "Loose stone")

        /** g/cm³, as in the add-on. */
        val density = mapOf(
            "Sterling silver" to 10.36f, "Fine silver" to 10.49f, "9k yellow" to 11.2f, "14k yellow" to 13.1f, "18k yellow" to 15.5f,
            "18k rose" to 15.1f, "18k white" to 15.9f, "22k yellow" to 17.8f, "Platinum 950" to 21.0f, "Palladium 950" to 12.0f,
            "Copper" to 8.96f, "Brass" to 8.5f, "Titanium" to 4.51f,
        )
        /** Share of the width × thickness rectangle each profile fills. */
        private val fills = mapOf("FLAT" to 0.97f, "FLAT_COURT" to 0.9f, "D" to 0.82f, "COMFORT" to 0.78f, "COURT" to 0.72f, "KNIFE" to 0.6f)

        fun diameter(us: Float) = 11.63f + 0.8128f * us

        private fun s(gem: String, shape: String, size: Float, ratio: Float, head: String) = Stone(gem, shape, size, ratio, head)

        /** Guides that make a ring, and the piece each one starts from. */
        private val presets: Map<String, (Technique) -> ForgeSpec> = mapOf(
            "ring-shank" to { t -> ForgeSpec(t.id, t.title, profile = "D", widthTop = 3f, widthBottom = 3f, thickTop = 1.5f, thickBottom = 1.5f) },
            "comfort-fit-band" to { t -> ForgeSpec(t.id, t.title, profile = "COMFORT", widthTop = 4f, widthBottom = 4f, thickTop = 1.8f, thickBottom = 1.8f, metal = "18k yellow") },
            "stacking-rings" to { t -> ForgeSpec(t.id, t.title, profile = "D", widthTop = 1.5f, widthBottom = 1.5f, thickTop = 1.3f, thickBottom = 1.3f) },
            "dome-ring" to { t -> ForgeSpec(t.id, t.title, profile = "COURT", widthTop = 8f, widthBottom = 4f, thickTop = 3f, thickBottom = 1.6f) },
            "prong-setting" to { t -> ForgeSpec(t.id, t.title, metal = "14k yellow", stone = s("Diamond", "round", 6.5f, 1f, "PRONGS")) },
            "ring-head-assembly" to { t -> ForgeSpec(t.id, t.title, metal = "18k white", stone = s("Diamond", "round", 6.5f, 1f, "PRONGS")) },
            "platinum-setting" to { t -> ForgeSpec(t.id, t.title, metal = "Platinum 950", stone = s("Diamond", "round", 6.5f, 1f, "PRONGS")) },
            "halo-setting" to { t -> ForgeSpec(t.id, t.title, metal = "18k white", stone = s("Diamond", "round", 6f, 1f, "PRONGS")) },
            "v-prong-setting" to { t -> ForgeSpec(t.id, t.title, metal = "18k white", stone = s("Diamond", "pear", 6f, 1.5f, "PRONGS")) },
            "fancy-shape-setting" to { t -> ForgeSpec(t.id, t.title, metal = "18k yellow", stone = s("Sapphire", "marquise", 5f, 2f, "PRONGS")) },
            "cabochon-claw-setting" to { t -> ForgeSpec(t.id, t.title, stone = s("Moonstone", "cabochon", 8f, 1.33f, "PRONGS")) },
            "bezel-setting" to { t -> ForgeSpec(t.id, t.title, stone = s("Garnet", "cabochon", 8f, 1f, "BEZEL")) },
            "faceted-bezel" to { t -> ForgeSpec(t.id, t.title, metal = "14k yellow", stone = s("Amethyst", "oval", 7f, 1.4f, "BEZEL")) },
            "tube-setting" to { t -> ForgeSpec(t.id, t.title, stone = s("Topaz", "round", 4f, 1f, "BEZEL")) },
            "tension-setting" to { t -> ForgeSpec(t.id, t.title, profile = "FLAT", widthTop = 4f, widthBottom = 3f, thickTop = 3f, thickBottom = 2f, metal = "Titanium", stone = s("Diamond", "round", 5f, 1f, "NONE")) },
        )

        /** The starting piece for a guide, or null if the guide doesn't make a ring. */
        fun forTechnique(t: Technique): ForgeSpec? = presets[t.id]?.invoke(t)
        val techniqueIds get() = presets.keys
    }
}

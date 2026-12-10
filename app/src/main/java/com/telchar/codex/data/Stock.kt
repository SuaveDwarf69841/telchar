package com.telchar.codex.data

/** Something kept at the bench: a consumable or a tool, how much is left, and when to buy more. */
data class StockItem(
    val id: Long,
    val name: String,
    val category: String,
    val qty: Double,
    val unit: String = "",
    val low: Double = 0.0,        // reorder when qty is at or below this
)

object Stock {
    val CATEGORIES = listOf("Metal", "Solder", "Consumables", "Abrasives", "Blades & burs", "Stones", "Findings", "Tools")

    /** A bench worth of the usual consumables, to start a list from instead of typing it all. */
    val STARTER = listOf(
        Triple("Sterling sheet 0.8 mm", "Metal", "g" to 50.0), Triple("Sterling round wire 1 mm", "Metal", "g" to 20.0),
        Triple("Hard silver solder", "Solder", "g" to 2.0), Triple("Medium silver solder", "Solder", "g" to 2.0),
        Triple("Easy silver solder", "Solder", "g" to 2.0), Triple("Borax / paste flux", "Consumables", "pot" to 1.0),
        Triple("Pickle (safety pickle)", "Consumables", "g" to 100.0), Triple("Butane for torch", "Consumables", "can" to 1.0),
        Triple("Wet and dry paper 400–1200", "Abrasives", "sheet" to 4.0), Triple("Polishing compound (tripoli, rouge)", "Abrasives", "bar" to 1.0),
        Triple("Saw blades 2/0", "Blades & burs", "blade" to 12.0), Triple("Saw blades 4/0", "Blades & burs", "blade" to 12.0),
        Triple("Setting burs (assorted)", "Blades & burs", "bur" to 3.0), Triple("Jump rings 5 mm", "Findings", "pc" to 20.0),
        Triple("Earring posts and backs", "Findings", "pair" to 5.0),
    ).mapIndexed { i, (name, cat, unitLow) -> StockItem(i.toLong() + 1, name, cat, 0.0, unitLow.first, unitLow.second) }

    fun isLow(i: StockItem) = i.qty <= i.low

    /** What to buy: everything at or under its reorder level, emptiest first. */
    fun shopping(items: List<StockItem>) = items.filter(::isLow).sortedWith(compareBy({ it.qty > 0 }, { it.category }, { it.name }))

    /** Items grouped by category, in the order of [CATEGORIES] with any other categories after. */
    fun grouped(items: List<StockItem>): List<Pair<String, List<StockItem>>> =
        items.groupBy { it.category }.toList()
            .sortedBy { (c, _) -> CATEGORIES.indexOf(c).let { if (it < 0) 99 else it } }
            .map { (c, l) -> c to l.sortedBy { it.name.lowercase() } }

    fun adjust(i: StockItem, by: Double) = i.copy(qty = (i.qty + by).coerceAtLeast(0.0))

    /** Starter items whose names are not already on the list. */
    fun missingStarters(items: List<StockItem>, nextId: Long): List<StockItem> {
        val have = items.map { it.name.lowercase() }.toSet()
        return STARTER.filter { it.name.lowercase() !in have }.mapIndexed { k, s -> s.copy(id = nextId + k) }
    }

    fun qty(d: Double) = if (d == Math.floor(d)) d.toLong().toString() else "%.1f".format(d)

    fun shoppingText(items: List<StockItem>) = "Bench shopping list\n" +
        shopping(items).joinToString("\n") { "• ${it.name}" + if (it.unit.isNotBlank()) " (have ${qty(it.qty)} ${it.unit})" else "" }
}

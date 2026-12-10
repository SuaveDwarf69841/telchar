package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockTest {
    private val items = listOf(
        StockItem(1, "Saw blades 2/0", "Blades & burs", 3.0, "blade", 6.0),
        StockItem(2, "Easy solder", "Solder", 0.0, "g", 1.0),
        StockItem(3, "Flux", "Consumables", 1.0, "pot", 0.0),
        StockItem(4, "Ring mandrel", "Tools", 1.0),
    )

    @Test fun shoppingListsLowItemsEmptiestFirst() =
        assertEquals(listOf("Easy solder", "Saw blades 2/0"), Stock.shopping(items).map { it.name })

    @Test fun groupsFollowTheCategoryOrder() =
        assertEquals(listOf("Solder", "Consumables", "Blades & burs", "Tools"), Stock.grouped(items).map { it.first })

    @Test fun cannotGoBelowZero() = assertEquals(0.0, Stock.adjust(items[1], -1.0).qty, 0.0)

    @Test fun startersSkipWhatYouHave() {
        val have = listOf(StockItem(9, "saw blades 2/0", "x", 1.0))
        val add = Stock.missingStarters(have, 100)
        assertEquals(Stock.STARTER.size - 1, add.size)
        assertTrue(add.none { it.name == "Saw blades 2/0" })
        assertEquals((100L until 100L + add.size).toList(), add.map { it.id })
    }

    @Test fun startersAllStartOnTheShoppingList() = assertEquals(Stock.STARTER.size, Stock.shopping(Stock.STARTER).size)

    @Test fun shoppingTextNamesWhatIsLeft() = assertTrue(Stock.shoppingText(items).contains("• Saw blades 2/0 (have 3 blade)"))
}

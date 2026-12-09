package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checked against published trade charts and hand arithmetic. */
class BenchMathTest {
    @Test fun usSevenIsSeventeenPointThreeMillimetres() = assertEquals(17.32, BenchMath.usToId(7.0), 0.01)

    @Test fun ukLettersMatchTheTradeChart() {
        assertEquals("L½", BenchMath.usToUk(6.0))
        assertEquals("N½", BenchMath.usToUk(7.0))
        assertEquals("P½", BenchMath.usToUk(8.0))
        assertEquals("T½", BenchMath.usToUk(10.0))
        assertEquals("H½", BenchMath.usToUk(4.0))
        assertEquals(7.0, BenchMath.ukToUs("N½")!!, 1e-9)
        assertEquals(7.0, BenchMath.ukToUs("n 1/2")!!, 1e-9)
    }

    @Test fun isoSizeIsTheCircumference() = assertEquals(54.4, BenchMath.idToIso(BenchMath.usToId(7.0)), 0.1)

    @Test fun japaneseSizes() {
        assertEquals(9, BenchMath.idToJp(BenchMath.usToId(5.0)))
        assertEquals(14, BenchMath.idToJp(BenchMath.usToId(7.0)))
    }

    @Test fun blankForSizeSevenTwoMillimetreBand() = assertEquals(60.7, BenchMath.blankLength(BenchMath.usToId(7.0), 2.0), 0.05)

    @Test fun awgMatchesTheTable() {
        assertEquals(1.024, BenchMath.awgToMm(18.0), 0.005)
        assertEquals(0.511, BenchMath.awgToMm(24.0), 0.005)
        assertEquals(18.0, BenchMath.mmToAwg(1.024), 0.01)
    }

    @Test fun sterlingSheetWeight() {
        // 50 × 20 × 1 mm of sterling = 1000 mm³ = 10.36 g
        assertEquals(10.36, BenchMath.grams(BenchMath.sheetMm3(50.0, 20.0, 1.0), 10.36), 1e-9)
    }

    @Test fun tubeIsWireMinusTheBore() {
        val t = BenchMath.tubeMm3(4.0, 0.5, 10.0)
        assertEquals(BenchMath.roundWireMm3(4.0, 10.0) - BenchMath.roundWireMm3(3.0, 10.0), t, 1e-9)
    }

    @Test fun roundBezelIsPiTimesCentreline() = assertEquals(Math.PI * 6.4 + 0.2, BenchMath.bezelLength(6.0, 6.0, 0.4), 1e-6)

    @Test fun chainOfFiveMillimetreRings() {
        val c = BenchMath.chain(450.0, 5.0, 1.0, 10.36)
        assertEquals(113, c.rings) // 4 mm per ring
        assertTrue(c.grams > 10 && c.grams < 25)
    }

    @Test fun meltValueOfEighteenKarat() = assertEquals(75.0, BenchMath.meltValue(10.0, BenchMath.fineness("18k yellow"), 10.0), 1e-9)

    @Test fun quoteAddsMarkupThenTax() {
        val q = BenchMath.quote(5.0, 100.0, 10.0, 200.0, 3.0, 50.0, 0.0, 100.0, 10.0)
        assertEquals(550.0, q.metal, 1e-9); assertEquals(150.0, q.labour, 1e-9)
        assertEquals(900.0, q.cost, 1e-9); assertEquals(1800.0, q.price, 1e-9); assertEquals(1980.0, q.total, 1e-9)
    }
}

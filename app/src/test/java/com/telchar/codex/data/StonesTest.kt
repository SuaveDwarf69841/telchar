package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StonesTest {
    @Test fun oneCaratRoundIsAboutSixAndAHalfMillimetres() = assertEquals(6.5, Stones.sizeForCarats("round", 1.0, 0), 0.15)

    @Test fun heavierGemsAreSmallerForTheSameWeight() =
        assertTrue(Stones.sizeForCarats("round", 1.0, GEMS.indexOfFirst { it.name == "Sapphire" }) < Stones.sizeForCarats("round", 1.0, 0))

    @Test fun everyCutWeighsSomething() = Stones.CUTS.forEach { c -> assertTrue(c, Stones.carats(c, 8.0, 0) in 0.2..6.0) }

    @Test fun sizeAndWeightRoundTrip() = Stones.CUTS.forEach { c -> assertTrue(c, kotlin.math.abs(Stones.carats(c, Stones.sizeForCarats(c, 2.0, 4), 4) - 2.0) < 1e-6) }
}

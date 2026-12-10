package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotosTest {
    @Test fun smallPicturesAreNotShrunk() = assertEquals(1, Photos.sample(800, 600, 1600))
    @Test fun sampleKeepsTheLongSideAboveTheTarget() {
        assertEquals(2, Photos.sample(4032, 3024, 1600))
        assertEquals(16, Photos.sample(4032, 3024, 200))
        assertEquals(4, Photos.sample(3000, 4000, 1000))
    }
}

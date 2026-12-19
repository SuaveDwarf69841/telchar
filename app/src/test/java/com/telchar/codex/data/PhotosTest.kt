package com.telchar.codex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Real photographs: bundled, credited, and joined to their guides whichever way the content lists them. */
class PhotosTest {
    private val dir = listOf("src/main/assets/codex", "app/src/main/assets/codex").map(::File).first { it.isDirectory }
    private val codex: Codex by lazy {
        CodexRepository.parse(dir.listFiles()!!.filter { it.name.endsWith(".json") }.sortedBy { it.name }.map { it.readText() })
    }

    private val sources = listOf("https://commons.wikimedia.org/wiki/File:", "https://www.metmuseum.org/art/collection/", "https://clevelandart.org/art/")

    @Test fun everyPhotoIsBundledAndCredited() {
        val photos = codex.techniques.flatMap { it.photos }
        assertTrue("guides carry real photos", photos.size >= 40)
        photos.forEach { p ->
            assertTrue("${p.src} is bundled", File(dir.parentFile, p.src).isFile)
            assertTrue("${p.src} has a caption", p.cap.isNotBlank())
            assertTrue("${p.src} credits its author", p.credit.isNotBlank())
            assertTrue("${p.src} names its licence", p.lic.isNotBlank())
            assertTrue("${p.src} links its source", sources.any { p.url.startsWith(it) })
        }
    }

    @Test fun photosJoinTheirGuideFromEitherPlace() {
        val guide = """{"techniques":[{"id":"a","discipline":"silver","title":"A","photos":[{"src":"photos/one.jpg","cap":"One","credit":"X","lic":"CC0","url":"u1"}]}]}"""
        val map = """{"photos":{"a":[{"src":"photos/two.jpg","cap":"Two","credit":"Y","lic":"CC BY 4.0","url":"u2"},{"src":"photos/one.jpg","cap":"dup","credit":"X","lic":"CC0","url":"u1"}]}}"""
        val c = CodexRepository.parse(listOf(map, guide))
        assertEquals(listOf("photos/one.jpg", "photos/two.jpg"), c.technique("a")!!.photos.map { it.src })
        assertEquals("Photo: Y · CC BY 4.0", c.technique("a")!!.photos[1].let { listOf("Photo: ${it.credit}", it.lic).joinToString(" · ") })
    }
}

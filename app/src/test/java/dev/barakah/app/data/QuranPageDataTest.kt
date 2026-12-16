package dev.barakah.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuranPageDataTest {

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `bundled page boundaries cover the whole Madani mushaf`() {
        val metaJson = app.assets.open("quran/metadata.json").bufferedReader().use { it.readText() }
        val counts = mutableMapOf<Int, Int>()
        val metadata = org.json.JSONArray(metaJson)
        for (i in 0 until metadata.length()) {
            val entry = metadata.getJSONObject(i)
            counts[entry.getInt("id")] = entry.getInt("versesCount")
        }

        val json = app.assets.open("quran/pages.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val surahs = root.getJSONArray("surahs")
        assertEquals(114, surahs.length())
        val pages = mutableSetOf<Int>()
        var ayahs = 0
        for (s in 0 until surahs.length()) {
            val spans = surahs.getJSONArray(s)
            var expectedStart = 1
            var previousPage = 0
            for (i in 0 until spans.length()) {
                val span = spans.getJSONArray(i)
                val page = span.getInt(0)
                val start = span.getInt(1)
                val end = span.getInt(2)
                assertEquals("surah ${s + 1} span gap", expectedStart, start)
                assertTrue("surah ${s + 1} span backwards", end >= start)
                assertTrue("surah ${s + 1} page backwards", page > previousPage)
                expectedStart = end + 1
                previousPage = page
                pages.add(page)
                ayahs += end - start + 1
            }
            assertEquals("surah ${s + 1} verse count", counts[s + 1], expectedStart - 1)
        }
        assertEquals(6236, ayahs)
        assertEquals(604, pages.size)
        assertEquals(1, pages.min())
        assertEquals(604, pages.max())
    }

    @Test
    fun `short and long surahs split onto expected pages`() {
        val fatihah = pages(1)
        assertEquals(listOf(1), fatihah.map { it.pageNumber })
        assertEquals((1..7).toList(), fatihah.flatMap { it.verses }.map { it.index })

        val baqarah = pages(2)
        assertEquals(48, baqarah.size)
        assertEquals(2, baqarah.first().pageNumber)
        assertEquals(49, baqarah.last().pageNumber)
        assertEquals((1..286).toList(), baqarah.flatMap { it.verses }.map { it.index })
        assertTrue(baqarah.all { it.verses.isNotEmpty() })

        val nas = pages(114)
        assertEquals(listOf(604), nas.map { it.pageNumber })
        assertEquals((1..6).toList(), nas.flatMap { it.verses }.map { it.index })
    }

    @Test
    fun `bundled juz and hizb divisions cover every surah`() {
        val metaJson = app.assets.open("quran/metadata.json").bufferedReader().use { it.readText() }
        val metadata = org.json.JSONArray(metaJson)
        for (i in 0 until metadata.length()) {
            val entry = metadata.getJSONObject(i)
            val surahId = entry.getInt("id")
            val verseCount = entry.getInt("versesCount")
            val divisions = QuranData.loadDivisionsForSurah(app, surahId)
            assertTrue("surah $surahId has no divisions", divisions.isNotEmpty())
            assertEquals("surah $surahId starts at ayah 1", 1, divisions.first().startAyah)
            var previousAyah = 0
            var previousJuz = 0
            var previousHizb = 0
            for (division in divisions) {
                assertTrue("surah $surahId ayah order", division.startAyah > previousAyah)
                assertTrue("surah $surahId juz order", division.juz >= previousJuz)
                assertTrue("surah $surahId hizb order", division.hizb >= previousHizb)
                assertTrue("surah $surahId juz range", division.juz in 1..30)
                assertTrue("surah $surahId hizb range", division.hizb in 1..60)
                previousAyah = division.startAyah
                previousJuz = division.juz
                previousHizb = division.hizb
            }
            assertTrue("surah $surahId ayah exists", divisions.last().startAyah <= verseCount)
        }

        assertEquals(listOf(VerseDivision(1, 1, 1)), QuranData.loadDivisionsForSurah(app, 1))
        val baqarah = QuranData.loadDivisionsForSurah(app, 2)
        assertEquals(VerseDivision(1, 1, 1), baqarah.first())
        assertEquals(VerseDivision(75, 1, 2), baqarah[1])
        assertEquals(VerseDivision(142, 2, 3), baqarah[2])
        assertEquals(VerseDivision(253, 3, 5), baqarah.last())
    }

    @Test
    fun `missing page data falls back to one page`() {
        val verses = QuranData.loadVersesForSurah(app, 1)
        val fallback = QuranData.pagesFromSpans(verses, emptyList())
        assertEquals(1, fallback.size)
        assertEquals(verses, fallback.first().verses)
    }

    private fun pages(surahId: Int): List<MushafPage> =
        QuranData.loadPagesForSurah(app, surahId, QuranData.loadVersesForSurah(app, surahId))
}

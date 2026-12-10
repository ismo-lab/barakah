package dev.barakah.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SurahSearchTest {

    @Test
    fun `hyphens and spaces are ignored in surah names`() {
        assertTrue(surahNameMatches("Ya-Sin", "Yasin"))
        assertTrue(surahNameMatches("Ya-Sin", "Ya Sin"))
        assertTrue(surahNameMatches("Ya-Sin", "ya-sin"))
        assertTrue(surahNameMatches("Al-Fatihah", "AlFatihah"))
        assertTrue(surahNameMatches("Al-Fatihah", "fatihah"))
        assertFalse(surahNameMatches("Ya-Sin", "Yusuf"))
    }
}

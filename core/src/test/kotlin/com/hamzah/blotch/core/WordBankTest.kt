package com.hamzah.blotch.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordBankTest {
    @Test
    fun hasWordsInBothLanguages() {
        val bank = WordBank()
        assertTrue(bank.count(WordLanguage.ENGLISH) >= 100)
        assertTrue(bank.count(WordLanguage.ARABIC) >= 100)
    }

    @Test
    fun optionsAreUniqueAndRespectTheLanguage() {
        val bank = WordBank()
        val options = bank.options(WordLanguage.ARABIC, Random(3), emptySet(), 3)
        assertEquals(3, options.size)
        assertTrue(options.all { it.language == WordLanguage.ARABIC })
        assertEquals(3, options.map { it.key }.toSet().size)
    }

    @Test
    fun usedWordsAreAvoidedUntilThePoolIsExhausted() {
        val bank = WordBank()
        val first = bank.options(WordLanguage.ENGLISH, Random(4), emptySet(), 3)
        val used = first.map { it.key }.toSet()
        val second = bank.options(WordLanguage.ENGLISH, Random(5), used, 3)
        assertTrue(second.none { used.contains(it.key) })
    }

    @Test
    fun findsWordsByNormalizedForm() {
        val bank = WordBank()
        assertEquals("cat", bank.find(WordLanguage.ENGLISH, "CAT")?.word)
        assertEquals("قطة", bank.find(WordLanguage.ARABIC, "قطه")?.word)
    }
}

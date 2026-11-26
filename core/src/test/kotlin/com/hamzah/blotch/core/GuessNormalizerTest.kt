package com.hamzah.blotch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuessNormalizerTest {
    @Test
    fun normalizesCasePunctuationAndSpacing() {
        assertEquals("hot dog", GuessNormalizer.normalize("  HOT   dog!! "))
        assertEquals("ice cream", GuessNormalizer.normalize("ice-cream"))
    }

    @Test
    fun normalizesArabicLettersAndDiacritics() {
        assertEquals("احمد", GuessNormalizer.normalize("أَحْمَد"))
        assertEquals("مدرسه", GuessNormalizer.normalize("مدرسة"))
        assertEquals("علي", GuessNormalizer.normalize("على"))
    }

    @Test
    fun convertsArabicIndicDigits() {
        assertEquals("123", GuessNormalizer.normalize("١٢٣"))
        assertEquals("456", GuessNormalizer.normalize("۴۵۶"))
    }

    @Test
    fun acceptsAliases() {
        val entry = WordEntry(
            word = "أرنب",
            category = "animals",
            language = WordLanguage.ARABIC,
            aliases = listOf("ارنب")
        )
        assertTrue(entry.accepts("أَرْنَب"))
        assertTrue(entry.accepts("ارنب!"))
        assertFalse(entry.accepts("قطة"))
    }

    @Test
    fun detectsCloseGuesses() {
        assertTrue(GuessNormalizer.isClose("elephnat", "elephant"))
        assertTrue(GuessNormalizer.isClose("dolphinn", "dolphin"))
        assertFalse(GuessNormalizer.isClose("cat", "dog"))
    }
}

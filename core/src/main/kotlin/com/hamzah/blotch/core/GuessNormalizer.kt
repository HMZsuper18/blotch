package com.hamzah.blotch.core

import java.util.Locale

object GuessNormalizer {
    private val diacritics = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val allowed = Regex("[^\\p{L}\\p{N}\\s]")

    fun normalize(input: String): String {
        var text = input.lowercase(Locale.ROOT)
        text = text.replace(diacritics, "")
        text = buildString(text.length) {
            for (char in text) {
                append(
                    when (char) {
                        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                        'ى' -> 'ي'
                        'ة' -> 'ه'
                        'ؤ' -> 'و'
                        'ئ' -> 'ي'
                        in '\u0660'..'\u0669' -> '0' + (char - '\u0660')
                        in '\u06F0'..'\u06F9' -> '0' + (char - '\u06F0')
                        else -> char
                    }
                )
            }
        }
        text = allowed.replace(text, " ")
        return text.trim().replace(Regex("\\s+"), " ")
    }

    fun isClose(guess: String, answer: String): Boolean {
        val a = normalize(guess)
        val b = normalize(answer)
        if (a.isEmpty() || b.isEmpty() || a == b) return false
        val distance = levenshtein(a, b)
        val allowance = when {
            b.length >= 10 -> 2
            b.length >= 5 -> 1
            else -> 0
        }
        return distance in 1..allowance
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var twoBack = IntArray(b.length + 1) { it }
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                var value = minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + cost
                )
                if (i > 0 && j > 0 && a[i] == b[j - 1] && a[i - 1] == b[j]) {
                    value = minOf(value, twoBack[j - 1] + 1)
                }
                current[j + 1] = value
            }
            val swap = twoBack
            twoBack = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }
}

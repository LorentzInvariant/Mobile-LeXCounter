package com.example

import com.example.domain.HyphenStrategy
import com.example.domain.LexicalEngine
import com.example.domain.LexicalOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class LexicalEngineTest {

    @Test
    fun `case-insensitive tokenisation merges Physics, PHYSICS, and physics`() {
        val text = "Physics is the study of physics; PHYSICS governs energy."
        val result = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true, caseSensitive = false)
        )
        val physicsEntry = result.entries.find { it.word == "physics" }
        assertNotNull(physicsEntry)
        assertEquals(3, physicsEntry!!.frequency)
        assertEquals(1, physicsEntry.rank)
    }

    @Test
    fun `alphabetical tie-breaking for words with identical frequencies`() {
        val text = "zeta alpha beta alpha beta zeta gamma"
        val result = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )
        assertEquals("alpha", result.entries[0].word)
        assertEquals(2, result.entries[0].frequency)
        assertEquals("beta", result.entries[1].word)
        assertEquals(2, result.entries[1].frequency)
        assertEquals("zeta", result.entries[2].word)
        assertEquals(2, result.entries[2].frequency)
        assertEquals("gamma", result.entries[3].word)
        assertEquals(1, result.entries[3].frequency)
    }

    @Test
    fun `excludes punctuation and numerical tokens by default while handling hyphens consistently`() {
        val text = "In 1905, twenty-first century wave-particle duality (section 42) — remarkable!"
        val tokensPreserve = LexicalEngine.tokenizeText(
            text,
            LexicalOptions(hyphenStrategy = HyphenStrategy.PRESERVE, includeNumbers = false)
        )
        assertTrue(tokensPreserve.contains("twenty-first"))
        assertTrue(tokensPreserve.contains("wave-particle"))
        assertFalse(tokensPreserve.contains("1905"))
        assertFalse(tokensPreserve.contains("42"))

        val tokensSplit = LexicalEngine.tokenizeText(
            text,
            LexicalOptions(hyphenStrategy = HyphenStrategy.SPLIT, includeNumbers = false)
        )
        assertTrue(tokensSplit.contains("twenty"))
        assertTrue(tokensSplit.contains("first"))
        assertFalse(tokensSplit.contains("twenty-first"))
    }

    @Test
    fun `stop-word toggle excludes stop words from displayed list while tracking excluded count`() {
        val text = "The observation of the telescope and the prism reveals the spectrum."
        val withStops = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )
        val withoutStops = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = false)
        )

        assertEquals(11, withStops.totalWords)
        assertEquals("the", withStops.entries[0].word)
        assertEquals(4, withStops.entries[0].frequency)

        assertEquals(11, withoutStops.totalWords)
        assertEquals(6, withoutStops.excludedStopWordsCount)
        assertFalse(withoutStops.entries.any { it.word == "the" })
        assertEquals(5, withoutStops.displayedTotalWords)
    }

    @Test
    fun `calculates frequency distribution statistics Hapax legomena and Type-Token Ratio`() {
        val text = "light light light wave wave prism lens mirror"
        val result = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )

        assertEquals(8, result.totalWords)
        assertEquals(5, result.uniqueWords)
        assertEquals(3, result.hapaxLegomenaCount)
        assertEquals(1, result.disLegomenaCount)
        assertEquals(1, result.trisLegomenaCount)
        assertEquals((3.0 / 5.0) * 100.0, result.hapaxPercentageOfVocabulary, 0.001)
        assertEquals(5.0 / 8.0, result.typeTokenRatio, 0.001)
    }

    @Test
    fun `flags uncertain OCR markers and strips synthetic page divider headers`() {
        val text = "--- Page 1 ---\nThe manuscript mentions [illegible] and [refraction?] in paragraph two [?]."
        val flags = LexicalEngine.countUncertainFlags(text)
        assertEquals(3, flags)

        val result = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )
        assertFalse(result.entries.any { it.word == "illegible" })
        assertFalse(result.entries.any { it.word == "page" })
        assertTrue(result.entries.any { it.word == "refraction" })
    }

    @Test
    fun `compares two documents and computes vocabulary overlap and Jaccard similarity`() {
        val docA = LexicalEngine.analyzeTextFrequency(
            "optics prism spectrum photon photon",
            LexicalOptions(includeStopWords = false)
        )
        val docB = LexicalEngine.analyzeTextFrequency(
            "optics lens spectrum wave wave",
            LexicalOptions(includeStopWords = false)
        )

        val comparison = LexicalEngine.compareDocuments(docA, docB)
        assertEquals(2, comparison.sharedVocabularyCount)
        assertEquals(2, comparison.onlyInACount)
        assertEquals(2, comparison.onlyInBCount)
        assertEquals(33, comparison.jaccardSimilarity.roundToInt())
    }

    @Test
    fun `generates well-formed CSV output`() {
        val analysis = LexicalEngine.analyzeTextFrequency(
            "apple banana apple",
            LexicalOptions(includeStopWords = false)
        )
        val csv = LexicalEngine.generateFrequencyCsv(analysis, "Test Monograph")
        assertTrue(csv.contains("Rank,Word,Frequency"))
        assertTrue(csv.contains("1,\"apple\",2,66.67,No"))
    }

    @Test
    fun `prompt example sentence produces exact expected frequencies and satisfies sum identity`() {
        val text = "The book is interesting. The book is useful."
        val withStops = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )
        assertEquals(8, withStops.totalWords)
        assertEquals(5, withStops.uniqueWords)
        assertEquals(withStops.totalWords, withStops.allEntries.sumOf { it.frequency })
        assertEquals(withStops.displayedTotalWords, withStops.entries.sumOf { it.frequency })

        val map = withStops.entries.associate { it.word to it.frequency }
        assertEquals(2, map["the"])
        assertEquals(2, map["book"])
        assertEquals(2, map["is"])
        assertEquals(1, map["interesting"])
        assertEquals(1, map["useful"])

        // Alphabetical tie-breaking for freq=2: book, is, the
        assertEquals(listOf("book", "is", "the"), withStops.entries.take(3).map { it.word })

        val withoutStops = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = false)
        )
        assertEquals(8, withoutStops.totalWords)
        assertEquals(4, withoutStops.displayedTotalWords)
        assertEquals(withoutStops.displayedTotalWords, withoutStops.entries.sumOf { it.frequency })
        assertEquals(listOf("book", "interesting", "useful"), withoutStops.entries.map { it.word })
    }

    @Test
    fun `apostrophes in contractions are preserved as single tokens`() {
        val text = "Don't stop when you're reading; don't rush!"
        val result = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true)
        )
        val map = result.entries.associate { it.word to it.frequency }
        assertEquals(2, map["don't"])
        assertEquals(1, map["you're"])
        assertEquals(result.totalWords, result.entries.sumOf { it.frequency })
    }

    @Test
    fun `numbers are excluded by default and included when enabled`() {
        val text = "Chapter 12 has 450 words on page 3."
        val defaultRes = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true, includeNumbers = false)
        )
        assertFalse(defaultRes.entries.any { it.word == "12" || it.word == "450" || it.word == "3" })

        val withNumbers = LexicalEngine.analyzeTextFrequency(
            text,
            LexicalOptions(includeStopWords = true, includeNumbers = true)
        )
        assertTrue(withNumbers.entries.any { it.word == "12" })
        assertTrue(withNumbers.entries.any { it.word == "450" })
        assertTrue(withNumbers.entries.any { it.word == "3" })
    }
}

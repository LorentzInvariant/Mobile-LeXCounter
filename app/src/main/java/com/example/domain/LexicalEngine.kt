package com.example.domain

import java.util.Locale

val ENGLISH_STOP_WORDS: Set<String> = setOf(
    "a", "about", "above", "after", "again", "against", "all", "am", "an", "and",
    "any", "are", "aren", "as", "at", "be", "because", "been", "before", "being",
    "below", "between", "both", "but", "by", "can", "cannot", "could", "couldn",
    "did", "didn", "do", "does", "doesn", "doing", "don", "down", "during", "each",
    "even", "every", "few", "for", "from", "further", "had", "hadn", "has", "hasn",
    "have", "haven", "having", "he", "her", "here", "hers", "herself", "him",
    "himself", "his", "how", "however", "i", "if", "in", "into", "is", "isn", "it",
    "its", "itself", "just", "let", "like", "may", "me", "might", "more", "most",
    "must", "my", "myself", "neither", "no", "nor", "not", "now", "of", "off", "on",
    "once", "only", "or", "other", "ought", "our", "ours", "ourselves", "out",
    "over", "own", "quite", "rather", "really", "s", "same", "shall", "shan", "she",
    "should", "shouldn", "since", "so", "some", "such", "t", "than", "that", "the",
    "their", "theirs", "them", "themselves", "then", "there", "therefore", "these",
    "they", "this", "those", "through", "thus", "to", "too", "under", "until", "up",
    "upon", "us", "very", "was", "wasn", "we", "were", "weren", "what", "whatever",
    "when", "where", "whether", "which", "while", "who", "whom", "whose", "why",
    "will", "with", "within", "without", "won", "would", "wouldn", "yet", "you",
    "your", "yours", "yourself", "yourselves"
)

enum class HyphenStrategy(val label: String) {
    PRESERVE("Keep together (e.g. well-known)"),
    SPLIT("Split into two words")
}

enum class DisplayLimit(val label: String, val limitValue: Int?) {
    TOP_10("10", 10),
    TOP_25("25", 25),
    TOP_50("50", 50),
    TOP_100("100", 100),
    ALL("All", null)
}

data class LexicalOptions(
    val caseSensitive: Boolean = false,
    val includeStopWords: Boolean = false,
    val includeNumbers: Boolean = false,
    val hyphenStrategy: HyphenStrategy = HyphenStrategy.PRESERVE
)

data class WordFrequencyEntry(
    val rank: Int,
    val word: String,
    val frequency: Int,
    val percentageOfTotal: Double,
    val percentageOfDisplayed: Double,
    val isStopWord: Boolean
)

data class FrequencyDistributionBucket(
    val occurrences: String,
    val label: String,
    val wordCount: Int,
    val percentageOfVocabulary: Double,
    val examples: List<String>
)

data class LexicalAnalysisResult(
    val entries: List<WordFrequencyEntry>,
    val allEntries: List<WordFrequencyEntry>,
    val totalWords: Int,
    val displayedTotalWords: Int,
    val uniqueWords: Int,
    val displayedUniqueWords: Int,
    val excludedStopWordsCount: Int,
    val excludedStopWordsUnique: Int,
    val mostFrequentWord: WordFrequencyEntry?,
    val hapaxLegomenaCount: Int,
    val disLegomenaCount: Int,
    val trisLegomenaCount: Int,
    val hapaxPercentageOfVocabulary: Double,
    val typeTokenRatio: Double,
    val distributionBuckets: List<FrequencyDistributionBucket>,
    val uncertainFlagsCount: Int
)

enum class WordPresence {
    BOTH,
    ONLY_A,
    ONLY_B
}

data class ComparisonWordEntry(
    val word: String,
    val freqA: Int,
    val freqB: Int,
    val pctA: Double,
    val pctB: Double,
    val deltaPct: Double,
    val presence: WordPresence
)

data class DocumentComparisonResult(
    val sharedVocabularyCount: Int,
    val onlyInACount: Int,
    val onlyInBCount: Int,
    val jaccardSimilarity: Double,
    val overlapCoefficient: Double,
    val entries: List<ComparisonWordEntry>,
    val topDivergentA: List<ComparisonWordEntry>,
    val topDivergentB: List<ComparisonWordEntry>,
    val topShared: List<ComparisonWordEntry>
)

object LexicalEngine {
    private val UNCERTAIN_FLAGS_REGEX =
        Regex("""\[[^\]]*\?[^\]]*\]|\[illegible\]|\[uncertain:[^\]]+\]""", RegexOption.IGNORE_CASE)
    private val PAGE_HEADER_REGEX =
        Regex("""---\s*Page\s+\d+\s*---""", RegexOption.IGNORE_CASE)
    private val ILLEGIBLE_MARKER_REGEX =
        Regex("""\[(?:\?|illegible|unreadable)\]""", RegexOption.IGNORE_CASE)
    private val UNCERTAIN_COLON_REGEX =
        Regex("""\[uncertain:\s*([^\]]+)\]""", RegexOption.IGNORE_CASE)
    private val UNCERTAIN_WORD_REGEX =
        Regex("""\[([a-zA-Z0-9'-]+)\?\]""")
    private val CURLY_APOSTROPHE_REGEX =
        Regex("""[\u2018\u2019\u201B`]""")
    private val DASH_SEPARATOR_REGEX =
        Regex("""[\u2013\u2014]|--+""")
    private val TOKEN_MATCH_REGEX =
        Regex("""[\p{L}\p{N}]+(?:['-][\p{L}\p{N}]+)*""")
    private val LEADING_TRAILING_PUNCT_REGEX =
        Regex("""^['-]+|['-]+$""")
    private val PURELY_NUMERIC_REGEX =
        Regex("""^\d+(?:['-]\d+)*$""")
    private val CONTAINS_DIGIT_REGEX =
        Regex("""\d""")

    /**
     * Counts uncertain OCR segments flagged in square brackets like [?], [illegible], or [word?].
     */
    fun countUncertainFlags(text: String): Int {
        if (text.isBlank()) return 0
        return UNCERTAIN_FLAGS_REGEX.findAll(text).count()
    }

    /**
     * Deterministic tokeniser that extracts lexical words without LLM intervention.
     * Strips OCR status annotations like [illegible] or [?] before counting words,
     * normalises typographic apostrophes/dashes, handles hyphenated compounds consistently,
     * and filters punctuation and numerical tokens according to options.
     */
    fun tokenizeText(rawText: String, options: LexicalOptions = LexicalOptions()): List<String> {
        if (rawText.isBlank()) return emptyList()

        var cleaned = rawText
            .replace(PAGE_HEADER_REGEX, " ")
            .replace(ILLEGIBLE_MARKER_REGEX, " ")
            .replace(UNCERTAIN_COLON_REGEX, "$1")
            .replace(UNCERTAIN_WORD_REGEX, "$1")

        cleaned = cleaned.replace(CURLY_APOSTROPHE_REGEX, "'")
        cleaned = cleaned.replace(DASH_SEPARATOR_REGEX, " ")

        if (options.hyphenStrategy == HyphenStrategy.SPLIT) {
            cleaned = cleaned.replace("-", " ")
        }

        val rawTokens = TOKEN_MATCH_REGEX.findAll(cleaned).map { it.value }
        val tokens = mutableListOf<String>()

        for (raw in rawTokens) {
            var token = raw.replace(LEADING_TRAILING_PUNCT_REGEX, "")
            if (token.isEmpty()) continue

            val isPurelyNumeric = PURELY_NUMERIC_REGEX.matches(token)
            val containsDigit = CONTAINS_DIGIT_REGEX.containsMatchIn(token)

            if (!options.includeNumbers && (isPurelyNumeric || containsDigit)) {
                continue
            }

            if (!options.caseSensitive) {
                token = token.lowercase(Locale.ROOT)
            }

            tokens.add(token)
        }

        return tokens
    }

    /**
     * Deterministic word-frequency analyser.
     * Ranks words by descending frequency, breaking ties alphabetically.
     */
    fun analyzeTextFrequency(
        rawText: String,
        options: LexicalOptions = LexicalOptions()
    ): LexicalAnalysisResult {
        val uncertainFlagsCount = countUncertainFlags(rawText)
        val tokens = tokenizeText(rawText, options)
        val totalWords = tokens.size

        val freqMap = HashMap<String, Int>()
        var excludedStopWordsCount = 0
        val stopWordsFound = HashSet<String>()

        for (token in tokens) {
            val lower = token.lowercase(Locale.ROOT)
            val isStop = ENGLISH_STOP_WORDS.contains(lower)
            if (isStop) {
                stopWordsFound.add(token)
                if (!options.includeStopWords) {
                    excludedStopWordsCount++
                }
            }
            freqMap[token] = (freqMap[token] ?: 0) + 1
        }

        val allSortedPairs = freqMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })

        val uniqueWords = allSortedPairs.size

        val allEntries = allSortedPairs.mapIndexed { index, (word, frequency) ->
            val isStopWord = ENGLISH_STOP_WORDS.contains(word.lowercase(Locale.ROOT))
            val pct = if (totalWords > 0) (frequency.toDouble() / totalWords) * 100.0 else 0.0
            WordFrequencyEntry(
                rank = index + 1,
                word = word,
                frequency = frequency,
                percentageOfTotal = pct,
                percentageOfDisplayed = pct,
                isStopWord = isStopWord
            )
        }

        val filteredPairs = if (options.includeStopWords) {
            allSortedPairs
        } else {
            allSortedPairs.filter { (word, _) ->
                !ENGLISH_STOP_WORDS.contains(word.lowercase(Locale.ROOT))
            }
        }

        val displayedTotalWords = filteredPairs.sumOf { it.value }
        val displayedUniqueWords = filteredPairs.size

        val entries = filteredPairs.mapIndexed { index, (word, frequency) ->
            val isStopWord = ENGLISH_STOP_WORDS.contains(word.lowercase(Locale.ROOT))
            WordFrequencyEntry(
                rank = index + 1,
                word = word,
                frequency = frequency,
                percentageOfTotal = if (totalWords > 0) (frequency.toDouble() / totalWords) * 100.0 else 0.0,
                percentageOfDisplayed = if (displayedTotalWords > 0) (frequency.toDouble() / displayedTotalWords) * 100.0 else 0.0,
                isStopWord = isStopWord
            )
        }

        var hapaxLegomenaCount = 0
        var disLegomenaCount = 0
        var trisLegomenaCount = 0

        data class BucketDef(
            val label: String,
            val occurrences: String,
            val match: (Int) -> Boolean,
            val words: MutableList<String> = mutableListOf()
        )

        val bucketDefs = listOf(
            BucketDef("1 occurrence (Hapax legomena)", "1", { it == 1 }),
            BucketDef("2 occurrences (Dis legomena)", "2", { it == 2 }),
            BucketDef("3 occurrences (Tris legomena)", "3", { it == 3 }),
            BucketDef("4–5 occurrences", "4–5", { it in 4..5 }),
            BucketDef("6–10 occurrences", "6–10", { it in 6..10 }),
            BucketDef("11+ occurrences", "11+", { it >= 11 })
        )

        for (entry in entries) {
            if (entry.frequency == 1) hapaxLegomenaCount++
            if (entry.frequency == 2) disLegomenaCount++
            if (entry.frequency == 3) trisLegomenaCount++

            for (b in bucketDefs) {
                if (b.match(entry.frequency)) {
                    b.words.add(entry.word)
                    break
                }
            }
        }

        val distributionBuckets = bucketDefs.map { b ->
            FrequencyDistributionBucket(
                occurrences = b.occurrences,
                label = b.label,
                wordCount = b.words.size,
                percentageOfVocabulary = if (displayedUniqueWords > 0) {
                    (b.words.size.toDouble() / displayedUniqueWords) * 100.0
                } else 0.0,
                examples = b.words.take(6)
            )
        }

        val hapaxPercentageOfVocabulary = if (displayedUniqueWords > 0) {
            (hapaxLegomenaCount.toDouble() / displayedUniqueWords) * 100.0
        } else 0.0

        val typeTokenRatio = if (totalWords > 0) {
            uniqueWords.toDouble() / totalWords.toDouble()
        } else 0.0

        return LexicalAnalysisResult(
            entries = entries,
            allEntries = allEntries,
            totalWords = totalWords,
            displayedTotalWords = displayedTotalWords,
            uniqueWords = uniqueWords,
            displayedUniqueWords = displayedUniqueWords,
            excludedStopWordsCount = if (options.includeStopWords) 0 else excludedStopWordsCount,
            excludedStopWordsUnique = stopWordsFound.size,
            mostFrequentWord = entries.firstOrNull(),
            hapaxLegomenaCount = hapaxLegomenaCount,
            disLegomenaCount = disLegomenaCount,
            trisLegomenaCount = trisLegomenaCount,
            hapaxPercentageOfVocabulary = hapaxPercentageOfVocabulary,
            typeTokenRatio = typeTokenRatio,
            distributionBuckets = distributionBuckets,
            uncertainFlagsCount = uncertainFlagsCount
        )
    }

    /**
     * Compares the vocabulary and word-frequency distributions of two documents deterministically.
     */
    fun compareDocuments(
        analysisA: LexicalAnalysisResult,
        analysisB: LexicalAnalysisResult
    ): DocumentComparisonResult {
        val mapA = analysisA.entries.associateBy { it.word }
        val mapB = analysisB.entries.associateBy { it.word }
        val allWords = (mapA.keys + mapB.keys).toSet()

        var sharedVocabularyCount = 0
        var onlyInACount = 0
        var onlyInBCount = 0

        val entries = mutableListOf<ComparisonWordEntry>()

        for (word in allWords) {
            val eA = mapA[word]
            val eB = mapB[word]

            val freqA = eA?.frequency ?: 0
            val freqB = eB?.frequency ?: 0
            val pctA = eA?.percentageOfTotal ?: 0.0
            val pctB = eB?.percentageOfTotal ?: 0.0

            val presence = when {
                freqA > 0 && freqB > 0 -> {
                    sharedVocabularyCount++
                    WordPresence.BOTH
                }
                freqA > 0 -> {
                    onlyInACount++
                    WordPresence.ONLY_A
                }
                else -> {
                    onlyInBCount++
                    WordPresence.ONLY_B
                }
            }

            entries.add(
                ComparisonWordEntry(
                    word = word,
                    freqA = freqA,
                    freqB = freqB,
                    pctA = pctA,
                    pctB = pctB,
                    deltaPct = pctA - pctB,
                    presence = presence
                )
            )
        }

        val sortedEntries = entries.sortedWith(
            compareByDescending<ComparisonWordEntry> { it.freqA + it.freqB }
                .thenBy { it.word }
        )

        val unionSize = allWords.size
        val minUnique = minOf(mapA.size, mapB.size)

        val jaccardSimilarity = if (unionSize > 0) {
            (sharedVocabularyCount.toDouble() / unionSize) * 100.0
        } else 0.0

        val overlapCoefficient = if (minUnique > 0) {
            (sharedVocabularyCount.toDouble() / minUnique) * 100.0
        } else 0.0

        val topShared = sortedEntries
            .filter { it.presence == WordPresence.BOTH }
            .take(10)

        val topDivergentA = sortedEntries
            .filter { it.freqA > 0 }
            .sortedWith(compareByDescending<ComparisonWordEntry> { it.deltaPct }.thenBy { it.word })
            .take(8)

        val topDivergentB = sortedEntries
            .filter { it.freqB > 0 }
            .sortedWith(compareBy<ComparisonWordEntry> { it.deltaPct }.thenBy { it.word })
            .take(8)

        return DocumentComparisonResult(
            sharedVocabularyCount = sharedVocabularyCount,
            onlyInACount = onlyInACount,
            onlyInBCount = onlyInBCount,
            jaccardSimilarity = jaccardSimilarity,
            overlapCoefficient = overlapCoefficient,
            entries = sortedEntries,
            topDivergentA = topDivergentA,
            topDivergentB = topDivergentB,
            topShared = topShared
        )
    }

    /**
     * Generates clean CSV text from the active frequency analysis result.
     */
    fun generateFrequencyCsv(
        analysis: LexicalAnalysisResult,
        documentTitle: String
    ): String {
        val header = "Rank,Word,Frequency,Percentage of Total Words (%),Stop Word"
        val rows = analysis.entries.map { entry ->
            val escapedWord = "\"${entry.word.replace("\"", "\"\"")}\""
            val pctFormatted = String.format(Locale.US, "%.2f", entry.percentageOfTotal)
            val stopStr = if (entry.isStopWord) "Yes" else "No"
            "${entry.rank},$escapedWord,${entry.frequency},$pctFormatted,$stopStr"
        }
        val metaComment =
            "# Lexcount Frequency Analysis — $documentTitle (Total Words: ${analysis.totalWords}, Unique Words: ${analysis.uniqueWords})\n"
        return metaComment + (listOf(header) + rows).joinToString("\n")
    }

    /**
     * Formats frequency table as TSV for copying to clipboard.
     */
    fun formatFrequencyTableClipboard(
        analysis: LexicalAnalysisResult,
        limit: DisplayLimit
    ): String {
        val rows = limit.limitValue?.let { analysis.entries.take(it) } ?: analysis.entries
        val header = listOf("Rank", "Word", "Frequency", "Percentage (%)").joinToString("\t")
        val lines = rows.map { r ->
            val pct = String.format(Locale.US, "%.2f%%", r.percentageOfTotal)
            "${r.rank}\t${r.word}\t${r.frequency}\t$pct"
        }
        return (listOf(header) + lines).joinToString("\n")
    }
}

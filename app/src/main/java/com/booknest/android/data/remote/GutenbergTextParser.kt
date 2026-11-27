package com.booknest.android.data.remote

import com.booknest.android.data.model.BookChapter
import com.booknest.android.data.model.BookParagraph
import com.booknest.android.data.model.ParsedBookText
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Pure-Kotlin Project Gutenberg plain-text parser mirroring Spine's pipeline:
 * - Decodes UTF-8 with Windows-1252 fallback
 * - Strips Gutenberg header & footer boilerplate
 * - Splits chapters (Roman/Arabic numerals, Parts, Prologue/Epilogue)
 * - Chunks oversized chapters so mobile pagination stays instant & smooth
 * - Computes word counts & book-wide progress fractions
 */
object GutenbergTextParser {

    private val startMarkerRegex = Regex(
        """\*{3}\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*\*{3}""",
        RegexOption.IGNORE_CASE
    )
    private val endMarkerRegex = Regex(
        """\*{3}\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\n]*\*{3}""",
        RegexOption.IGNORE_CASE
    )
    private val altEndRegex = Regex(
        """^\s*End of (?:the )?Project Gutenberg(?:'s)?\b""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
    )

    private val chapterHeaderRegex = Regex(
        """^(?:CHAPTER|BOOK|PART|LETTER|ACT|CANTO|SECTION|VOLUME|STAVE)\s+(?:[IVXLCDM]+|\d+|ONE|TWO|THREE|FOUR|FIVE|SIX|SEVEN|EIGHT|NINE|TEN|ELEVEN|TWELVE|[A-Z][a-z]+)\b[.:—–\-\s]*(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val specialSectionRegex = Regex(
        """^(?:PROLOGUE|EPILOGUE|INTRODUCTION|PREFACE|FOREWORD|AFTERWORD|CONCLUSION)\b[.:—–\-\s]*(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val romanOnlyRegex = Regex("""^[IVXLCDM]{1,7}\.?$""")
    private val sceneBreakRegex = Regex("""^[\*\-—–~·•\s]{3,}$""")

    private const val MAX_WORDS_PER_CHAPTER = 4500

    fun decodeBytes(bytes: ByteArray): String {
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            String(bytes, Charset.forName("windows-1252"))
        }
    }

    fun parse(gutenbergId: String, rawText: String): ParsedBookText {
        val cleaned = stripBoilerplate(rawText)
        val rawBlocks = cleaned
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split(Regex("\n\\s*\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        data class MutableChapter(
            val label: String,
            val subtitle: String?,
            val paragraphs: MutableList<BookParagraph> = mutableListOf()
        )

        val rawChapters = mutableListOf<MutableChapter>()
        var current = MutableChapter(label = "Opening", subtitle = null)

        var idx = 0
        while (idx < rawBlocks.size) {
            val block = rawBlocks[idx]
            val singleLine = block.replace(Regex("\\s+"), " ").trim()

            val headerMatch = detectChapterHeading(block, singleLine)
            if (headerMatch != null) {
                if (current.paragraphs.isNotEmpty()) {
                    rawChapters += current
                }
                var subtitle = headerMatch.second
                // Look ahead for short subtitle line right under "CHAPTER I"
                if (subtitle.isNullOrBlank() && idx + 1 < rawBlocks.size) {
                    val nextBlock = rawBlocks[idx + 1].replace(Regex("\\s+"), " ").trim()
                    if (nextBlock.length in 3..80 &&
                        !nextBlock.endsWith(".") &&
                        detectChapterHeading(rawBlocks[idx + 1], nextBlock) == null &&
                        !sceneBreakRegex.matches(nextBlock)
                    ) {
                        subtitle = nextBlock
                        idx++
                    }
                }
                current = MutableChapter(label = headerMatch.first, subtitle = subtitle?.takeIf { it.isNotBlank() })
                idx++
                continue
            }

            if (sceneBreakRegex.matches(singleLine)) {
                current.paragraphs += BookParagraph(
                    index = current.paragraphs.size,
                    text = "·  ·  ·",
                    isSceneBreak = true
                )
            } else {
                val lines = block.lines()
                val isVerse = lines.size >= 3 && lines.all { it.trim().length in 1..62 } &&
                    lines.count { it.startsWith("  ") || it.startsWith("\t") } >= 2
                val formatted = if (isVerse) {
                    lines.joinToString("\n") { it.trim() }
                } else {
                    normalizeProse(block)
                }
                if (formatted.isNotBlank()) {
                    val isOpening = current.paragraphs.none { it.isOpeningDropCap } &&
                        !isVerse && formatted.length >= 100
                    current.paragraphs += BookParagraph(
                        index = current.paragraphs.size,
                        text = formatted,
                        isVerse = isVerse,
                        isOpeningDropCap = isOpening
                    )
                }
            }
            idx++
        }

        if (current.paragraphs.isNotEmpty()) {
            rawChapters += current
        }

        // Filter out tiny Table of Contents stub chapters if real chapters exist
        val meaningful = if (rawChapters.size > 3) {
            rawChapters.filterNot { ch ->
                ch.label.equals("Opening", ignoreCase = true) &&
                    ch.paragraphs.sumOf { countWords(it.text) } < 40
            }.ifEmpty { rawChapters }
        } else {
            rawChapters
        }

        // Split overly long chapters into smooth chunks
        val chunked = mutableListOf<Triple<String, String?, List<BookParagraph>>>()
        meaningful.forEach { ch ->
            var partIndex = 1
            var bucket = mutableListOf<BookParagraph>()
            var bucketWords = 0
            ch.paragraphs.forEach { para ->
                val wc = countWords(para.text)
                if (bucket.isNotEmpty() && bucketWords + wc > MAX_WORDS_PER_CHAPTER) {
                    val sub = if (partIndex == 1) ch.subtitle else listOfNotNull(ch.subtitle, "continued").joinToString(" · ")
                    chunked += Triple(ch.label, sub.takeIf { !it.isNullOrBlank() }, bucket.mapIndexed { i, p -> p.copy(index = i) })
                    partIndex++
                    bucket = mutableListOf()
                    bucketWords = 0
                }
                bucket += para
                bucketWords += wc
            }
            if (bucket.isNotEmpty()) {
                val sub = if (partIndex == 1) ch.subtitle else listOfNotNull(ch.subtitle, "continued").joinToString(" · ")
                chunked += Triple(ch.label, sub.takeIf { !it.isNullOrBlank() }, bucket.mapIndexed { i, p -> p.copy(index = i) })
            }
        }

        val wordCounts = chunked.map { (_, _, paras) -> paras.sumOf { countWords(it.text) }.coerceAtLeast(1) }
        val totalWords = wordCounts.sum().coerceAtLeast(1)

        var running = 0
        val chapters = chunked.mapIndexed { index, (label, sub, paras) ->
            val words = wordCounts[index]
            val startFrac = running.toFloat() / totalWords.toFloat()
            val shareFrac = words.toFloat() / totalWords.toFloat()
            running += words
            BookChapter(
                index = index,
                label = label,
                subtitle = sub,
                paragraphs = paras,
                wordCount = words,
                startFraction = startFrac,
                shareFraction = shareFrac
            )
        }

        return ParsedBookText(
            gutenbergId = gutenbergId,
            chapters = chapters,
            totalWords = totalWords
        )
    }

    internal fun stripBoilerplate(raw: String): String {
        val startMatch = startMarkerRegex.find(raw)
        val afterStart = if (startMatch != null) {
            raw.substring(startMatch.range.last + 1)
        } else {
            raw
        }
        val endMatch = endMarkerRegex.find(afterStart) ?: altEndRegex.find(afterStart)
        val body = if (endMatch != null) {
            afterStart.substring(0, endMatch.range.first)
        } else {
            afterStart
        }
        return body.trim()
    }

    private fun detectChapterHeading(rawBlock: String, singleLine: String): Pair<String, String?>? {
        if (singleLine.length > 110 || rawBlock.lines().size > 3) return null

        val m1 = chapterHeaderRegex.find(singleLine)
        if (m1 != null) {
            val rest = m1.groupValues.getOrNull(1)?.trim().orEmpty()
            val labelPart = if (rest.isNotEmpty()) {
                singleLine.removeSuffix(rest).trimEnd('.', ':', '—', '–', '-', ' ')
            } else {
                singleLine.trimEnd('.', ':', '—', '–', '-', ' ')
            }
            return labelPart to rest.takeIf { it.isNotBlank() }
        }

        val m2 = specialSectionRegex.find(singleLine)
        if (m2 != null && singleLine.length <= 50) {
            val rest = m2.groupValues.getOrNull(1)?.trim().orEmpty()
            val labelPart = singleLine.removeSuffix(rest).trimEnd('.', ':', '—', '–', '-', ' ')
            return labelPart to rest.takeIf { it.isNotBlank() }
        }

        if (romanOnlyRegex.matches(singleLine)) {
            return "Chapter ${singleLine.trimEnd('.')}" to null
        }

        return null
    }

    private fun normalizeProse(block: String): String {
        return block
            .replace(Regex("\\s*\n\\s*"), " ")
            .replace(Regex(" {2,}"), " ")
            .replace("--", "—")
            .trim()
    }

    internal fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.trim().split(Regex("\\s+")).size
    }
}

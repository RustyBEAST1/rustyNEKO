package com.rustyneko.app.ui.screens.details

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Lightweight, allocation-conscious formatter that turns provider HTML synopses
 * (`<br>`, `<p>`, `<b>`/`<strong>`, `<i>`/`<em>`, and named/numeric HTML entities)
 * into a clean Compose [AnnotatedString] without any WebView or external parser.
 */
object SynopsisFormatter {

    fun format(raw: String): AnnotatedString {
        if (raw.isBlank()) return AnnotatedString("")
        val normalized = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("""(?i)<br\s*/?>"""), "\n")
            .replace(Regex("""(?i)</p>\s*<p[^>]*>"""), "\n\n")
            .replace(Regex("""(?i)<p[^>]*>"""), "")
            .replace(Regex("""(?i)</p>"""), "\n\n")

        val rawResult = buildAnnotatedString {
            var boldDepth = 0
            var italicDepth = 0
            var index = 0
            val length = normalized.length

            while (index < length) {
                val ch = normalized[index]
                if (ch == '<') {
                    val closeIdx = normalized.indexOf('>', startIndex = index + 1)
                    if (closeIdx != -1) {
                        val tagContent = normalized.substring(index + 1, closeIdx).trim().lowercase()
                        val tagName = tagContent.removePrefix("/").substringBefore(' ').substringBefore('/')
                        val isClosing = tagContent.startsWith("/")
                        when (tagName) {
                            "b", "strong" -> {
                                if (!isClosing) boldDepth++ else if (boldDepth > 0) boldDepth--
                            }
                            "i", "em" -> {
                                if (!isClosing) italicDepth++ else if (italicDepth > 0) italicDepth--
                            }
                        }
                        index = closeIdx + 1
                        continue
                    }
                }

                val nextTag = normalized.indexOf('<', startIndex = index + 1)
                val end = if (nextTag == -1) length else nextTag
                val chunk = decodeHtmlEntities(normalized.substring(index, end))
                if (chunk.isNotEmpty()) {
                    val style = if (boldDepth > 0 || italicDepth > 0) {
                        SpanStyle(
                            fontWeight = if (boldDepth > 0) FontWeight.SemiBold else null,
                            fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
                        )
                    } else {
                        null
                    }
                    if (style != null) {
                        pushStyle(style)
                        append(chunk)
                        pop()
                    } else {
                        append(chunk)
                    }
                }
                index = end
            }
        }

        return collapseWhitespace(rawResult)
    }

    private fun collapseWhitespace(source: AnnotatedString): AnnotatedString {
        val text = source.text
        if (text.isBlank()) return AnnotatedString("")
        var start = 0
        while (start < text.length && text[start].isWhitespace()) start++
        var end = text.length
        while (end > start && text[end - 1].isWhitespace()) end--

        val trimmed = source.subSequence(start, end)
        val rawText = trimmed.text
        val multiNewline = Regex("""\n{3,}""")
        val matches = multiNewline.findAll(rawText).toList()
        if (matches.isEmpty()) return trimmed

        return buildAnnotatedString {
            var cursor = 0
            for (match in matches) {
                if (match.range.first > cursor) {
                    append(trimmed.subSequence(cursor, match.range.first))
                }
                append("\n\n")
                cursor = match.range.last + 1
            }
            if (cursor < rawText.length) {
                append(trimmed.subSequence(cursor, rawText.length))
            }
        }
    }

    internal fun decodeHtmlEntities(input: String): String {
        if ('&' !in input) return input
        return ENTITY_REGEX.replace(input) { match ->
            val entity = match.groupValues[1]
            when {
                entity.startsWith("#x", ignoreCase = true) -> {
                    val code = entity.substring(2).toIntOrNull(16)
                    if (code != null && Character.isValidCodePoint(code)) {
                        String(Character.toChars(code))
                    } else {
                        match.value
                    }
                }
                entity.startsWith("#") -> {
                    val code = entity.substring(1).toIntOrNull()
                    if (code != null && Character.isValidCodePoint(code)) {
                        String(Character.toChars(code))
                    } else {
                        match.value
                    }
                }
                else -> NAMED_ENTITIES[entity] ?: NAMED_ENTITIES[entity.lowercase()] ?: match.value
            }
        }
    }

    private val ENTITY_REGEX = Regex("""&([#a-zA-Z0-9]+);""")

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "rsquo" to "\u2019",
        "lsquo" to "\u2018",
        "rdquo" to "\u201D",
        "ldquo" to "\u201C",
        "mdash" to "\u2014",
        "ndash" to "\u2013",
        "hellip" to "\u2026",
        "times" to "\u00D7",
        "deg" to "\u00B0",
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
        "eacute" to "\u00E9",
        "Eacute" to "\u00C9",
        "ouml" to "\u00F6",
        "uuml" to "\u00FC",
        "auml" to "\u00E4",
        "szlig" to "\u00DF",
        "heart" to "\u2665",
    )
}

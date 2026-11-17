package com.emberr.domain.code

private const val MAX_HIGHLIGHTED_CODE_LENGTH = 20_000

enum class CodeTokenKind { COMMENT, STRING, NUMBER, KEYWORD, FUNCTION, TYPE, TAG, ATTRIBUTE, PROPERTY }

data class CodeToken(val start: Int, val end: Int, val kind: CodeTokenKind)

fun codeTokensFor(code: String, savedLanguage: String): List<CodeToken> {
    if (code.length > MAX_HIGHLIGHTED_CODE_LENGTH) return emptyList()
    val language = codeLanguageFor(savedLanguage) ?: return emptyList()
    val rules = CodeLanguageRulesById[language.id] ?: return emptyList()
    return if (rules.isMarkup) MarkupScanner(code).tokens() else CodeScanner(code, rules).tokens()
}

private class CodeScanner(private val code: String, private val rules: CodeLanguageRules) {
    private val tokens = mutableListOf<CodeToken>()
    private val keywords = if (rules.keywordsIgnoreCase) rules.keywords.map { it.lowercase() }.toSet() else rules.keywords

    fun tokens(): List<CodeToken> {
        var index = 0
        while (index < code.length) {
            index = scanTokenAt(index) ?: (index + 1)
        }
        return tokens
    }

    private fun scanTokenAt(index: Int): Int? {
        val character = code[index]
        val blockComment = rules.blockComments.firstOrNull { (open, _) -> code.startsWith(open, index) }
        if (blockComment != null) {
            val closeAt = code.indexOf(blockComment.second, index + blockComment.first.length)
            return add(index, if (closeAt == -1) code.length else closeAt + blockComment.second.length, CodeTokenKind.COMMENT)
        }
        if (rules.lineComments.any { code.startsWith(it, index) } && !isShellCountVariable(index)) {
            return add(index, lineEndFrom(index), CodeTokenKind.COMMENT)
        }
        val stringRule = rules.strings.firstOrNull { code.startsWith(it.open, index) }
        if (stringRule != null) {
            val end = stringEnd(stringRule, index)
            val kind = if (rules.propertyMarker != null && nextVisibleCharacterFrom(end) == rules.propertyMarker) CodeTokenKind.PROPERTY else CodeTokenKind.STRING
            return add(index, end, kind)
        }
        if (rules.hashStartsDirective && character == '#' && isFirstOnLine(index)) {
            return add(index, wordEnd(index + 1), CodeTokenKind.KEYWORD)
        }
        if (character == rules.variablePrefix && startsWordAt(index + 1)) {
            return add(index, wordEnd(index + 1), CodeTokenKind.PROPERTY)
        }
        if (rules.atStartsAnnotation && character == '@' && startsWordAt(index + 1)) {
            return add(index, wordEnd(index + 1), CodeTokenKind.KEYWORD)
        }
        if (character.isDigit() && (index == 0 || !isWordPart(code[index - 1]))) {
            return add(index, numberEnd(index), CodeTokenKind.NUMBER)
        }
        if (startsWordAt(index)) {
            val end = wordEnd(index)
            val kind = kindOfWord(code.substring(index, end), end) ?: return end
            return add(index, end, kind)
        }
        return null
    }

    private fun kindOfWord(word: String, end: Int): CodeTokenKind? {
        val comparedWord = if (rules.keywordsIgnoreCase) word.lowercase() else word
        val nextCharacter = nextVisibleCharacterFrom(end)
        return when {
            comparedWord in keywords -> CodeTokenKind.KEYWORD
            comparedWord in rules.constants -> CodeTokenKind.NUMBER
            isPropertyName(end) -> CodeTokenKind.PROPERTY
            nextCharacter == '(' -> CodeTokenKind.FUNCTION
            rules.capitalizedWordsAreTypes && word.first().isUpperCase() -> CodeTokenKind.TYPE
            else -> null
        }
    }

    private fun isPropertyName(wordEnd: Int): Boolean {
        val marker = rules.propertyMarker ?: return false
        var markerAt = wordEnd
        while (markerAt < code.length && (code[markerAt] == ' ' || code[markerAt] == '\t')) markerAt++
        if (markerAt >= code.length || code[markerAt] != marker) return false
        if (marker != ':') return true
        val afterMarker = markerAt + 1
        return afterMarker >= code.length || code[afterMarker].isWhitespace()
    }

    private fun stringEnd(rule: StringRule, start: Int): Int {
        var index = start + rule.open.length
        while (index < code.length) {
            when {
                rule.usesBackslashEscapes && code[index] == '\\' -> index += 2
                code.startsWith(rule.close, index) -> return index + rule.close.length
                code[index] == '\n' && !rule.spansLines -> return index
                else -> index++
            }
        }
        return code.length
    }

    private fun numberEnd(start: Int): Int {
        var index = start
        while (index < code.length) {
            val character = code[index]
            val continuesNumber = character.isLetterOrDigit() || character == '_' ||
                (character == '.' && index + 1 < code.length && code[index + 1].isDigit())
            if (!continuesNumber) break
            index++
        }
        return index
    }

    private fun wordEnd(start: Int): Int {
        var index = start
        while (index < code.length && (isWordPart(code[index]) || (rules.dashesInWords && code[index] == '-'))) index++
        return index
    }

    private fun startsWordAt(index: Int): Boolean = index < code.length && (code[index].isLetter() || code[index] == '_')

    private fun isWordPart(character: Char): Boolean = character.isLetterOrDigit() || character == '_'

    private fun isShellCountVariable(index: Int): Boolean = code[index] == '#' && index > 0 && code[index - 1] == '$'

    private fun isFirstOnLine(index: Int): Boolean {
        var before = index - 1
        while (before >= 0 && (code[before] == ' ' || code[before] == '\t')) before--
        return before < 0 || code[before] == '\n'
    }

    private fun lineEndFrom(index: Int): Int = code.indexOf('\n', index).let { if (it == -1) code.length else it }

    private fun nextVisibleCharacterFrom(index: Int): Char? {
        var next = index
        while (next < code.length && (code[next] == ' ' || code[next] == '\t')) next++
        return code.getOrNull(next)
    }

    private fun add(start: Int, end: Int, kind: CodeTokenKind): Int {
        val clampedEnd = end.coerceAtMost(code.length)
        if (clampedEnd > start) tokens += CodeToken(start, clampedEnd, kind)
        return clampedEnd.coerceAtLeast(start + 1)
    }
}

private class MarkupScanner(private val code: String) {
    private val tokens = mutableListOf<CodeToken>()

    fun tokens(): List<CodeToken> {
        var index = 0
        while (index < code.length) {
            index = when {
                code.startsWith("<!--", index) -> {
                    val closeAt = code.indexOf("-->", index + 4)
                    add(index, if (closeAt == -1) code.length else closeAt + 3, CodeTokenKind.COMMENT)
                }
                code[index] == '<' && startsTagNameAt(index + 1) -> scanTag(index)
                else -> index + 1
            }
        }
        return tokens
    }

    private fun startsTagNameAt(index: Int): Boolean {
        val character = code.getOrNull(index) ?: return false
        return character.isLetter() || character == '/' || character == '!' || character == '?'
    }

    private fun scanTag(tagStart: Int): Int {
        var nameStart = tagStart + 1
        if (code[nameStart] == '/' || code[nameStart] == '!' || code[nameStart] == '?') nameStart++
        val nameEnd = nameEndFrom(nameStart)
        add(nameStart, nameEnd, CodeTokenKind.TAG)
        var index = nameEnd
        while (index < code.length && code[index] != '>' && code[index] != '<') {
            val character = code[index]
            index = when {
                character == '"' || character == '\'' -> {
                    val closeAt = code.indexOf(character, index + 1)
                    add(index, if (closeAt == -1) code.length else closeAt + 1, CodeTokenKind.STRING)
                }
                character.isLetter() -> add(index, nameEndFrom(index), CodeTokenKind.ATTRIBUTE)
                else -> index + 1
            }
        }
        return index
    }

    private fun nameEndFrom(start: Int): Int {
        var index = start
        while (index < code.length && (code[index].isLetterOrDigit() || code[index] in "-:_.")) index++
        return index
    }

    private fun add(start: Int, end: Int, kind: CodeTokenKind): Int {
        val clampedEnd = end.coerceAtMost(code.length)
        if (clampedEnd > start) tokens += CodeToken(start, clampedEnd, kind)
        return clampedEnd.coerceAtLeast(start + 1)
    }
}

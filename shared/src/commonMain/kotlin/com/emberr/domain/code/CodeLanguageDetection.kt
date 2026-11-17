package com.emberr.domain.code

import kotlinx.serialization.json.Json
import kotlin.math.abs

private const val MIN_PASTED_LENGTH = 20
private const val DETECTION_SAMPLE_LENGTH = 5_000
private const val MIN_CONFIDENT_SCORE = 2.0
private const val WINNING_MARGIN = 1.25

private val LanguagesThatMayTie = listOf(setOf("javascript", "typescript"), setOf("c", "cpp"))

private val HtmlTagHints = listOf("<!doctype html", "<html", "<head", "<body", "<div", "<span", "<p>", "<a ", "<img", "<ul", "<li", "<button", "<script", "<style")

private val CodeDeclarationStart = Regex("""^\s*(export\s+)?(abstract\s+)?(interface|class|struct|enum|type|record)\b""", RegexOption.MULTILINE)
private val SqlStatement = Regex(
    """^\s*(select\s[\s\S]+?\sfrom\s|insert\s+into\s|update\s+\S+\s+set\s|delete\s+from\s|(create|alter|drop)\s+(table|index|view|database|schema|trigger)\s|with\s+\S+\s+as\s*\()""",
    setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE)
)
private val CssDeclaration = Regex("""^\s*-{0,2}[a-z][a-z-]*\s*:\s*[^;=(){}]+;\s*$""", RegexOption.MULTILINE)
private val TomlSection = Regex("""^\s*\[\[?[\w.\-"]+]]?\s*$""", RegexOption.MULTILINE)
private val TomlKeyValue = Regex("""^\s*[\w.\-"]+\s*=\s*\S.*$""", RegexOption.MULTILINE)
private val YamlLine = Regex("""^\s*(-\s+)?([\w.\-"']+:(\s.*)?|-\s.*)$""")

private val JavaScriptHints = listOf("console.log(" to 2.0, "document." to 1.5, "require(" to 1.5, "module.exports" to 2.0, "=> " to 0.5, "===" to 1.0)

private val LanguageHints: Map<String, List<Pair<String, Double>>> = mapOf(
    "bash" to listOf("echo " to 1.0, "\nfi" to 1.5, "esac" to 2.0, "$(" to 1.0),
    "c" to listOf("#include <stdio.h>" to 3.0, "printf(" to 1.0, "int main(" to 1.0, "malloc(" to 1.5),
    "cpp" to listOf("std::" to 2.0, "#include <iostream>" to 3.0, "cout <<" to 2.0, "template<" to 1.5),
    "csharp" to listOf("Console.Write" to 2.0, "using System" to 2.0, "{ get; set; }" to 2.0),
    "dart" to listOf("Widget build(" to 3.0, "import 'package:" to 3.0, "setState(" to 1.5, "void main()" to 1.0),
    "go" to listOf("package main" to 3.0, "fmt." to 2.0, ":= " to 1.5, "func (" to 1.5, "err != nil" to 2.0),
    "java" to listOf("System.out.print" to 3.0, "public static void main" to 3.0, "import java." to 3.0, "@Override" to 1.0),
    "javascript" to JavaScriptHints,
    "kotlin" to listOf("fun " to 1.5, "val " to 1.0, "?.let" to 2.0, "import kotlinx." to 3.0, "import androidx." to 2.0, "@Composable" to 3.0),
    "lua" to listOf("local function" to 3.0, "local " to 1.0, "~=" to 1.5),
    "php" to listOf("\$this->" to 3.0, "->" to 0.5),
    "powershell" to listOf("Write-Host" to 3.0, "Get-" to 1.5, "\$_" to 1.0, " -eq " to 1.5),
    "python" to listOf("def " to 1.0, "):\n" to 1.0, "elif " to 1.5, "self." to 1.0, "__init__" to 2.0, "print(" to 0.5, "None" to 0.5),
    "ruby" to listOf("puts " to 2.0, "\nend" to 1.0, "require '" to 1.5, ".each do" to 2.0),
    "rust" to listOf("fn main()" to 3.0, "let mut " to 3.0, "println!(" to 3.0, "&str" to 1.5, "::new(" to 1.0),
    "swift" to listOf("import SwiftUI" to 3.0, "import UIKit" to 3.0, "import Foundation" to 2.0, "guard let" to 3.0, "some View" to 3.0),
    "typescript" to JavaScriptHints + listOf(": string" to 1.5, ": number" to 1.5, ": boolean" to 1.5, "export type " to 1.5)
)

private val KeywordWeights: Map<String, Double> by lazy {
    CodeLanguageRulesById.values
        .flatMap { rules -> comparedKeywords(rules) }
        .groupingBy { it }
        .eachCount()
        .mapValues { (_, languageCount) -> 1.0 / languageCount }
}

fun languageAfterCodeEdit(codeBefore: String, codeAfter: String, savedLanguage: String): String {
    val looksPasted = codeBefore.isEmpty() && (codeAfter.contains('\n') || codeAfter.length >= MIN_PASTED_LENGTH)
    if (!looksPasted || !isPlainTextCodeLanguage(savedLanguage)) return savedLanguage
    return detectedCodeLanguage(codeAfter) ?: savedLanguage
}

fun detectedCodeLanguage(code: String): String? {
    val sample = code.take(DETECTION_SAMPLE_LENGTH).trim()
    if (sample.isEmpty()) return null
    return languageFromShape(sample) ?: bestScoringLanguage(sample)
}

private fun languageFromShape(code: String): String? {
    val firstLine = code.substringBefore('\n')
    if (firstLine.startsWith("#!")) {
        return when {
            "python" in firstLine -> "python"
            "node" in firstLine -> "javascript"
            "ruby" in firstLine -> "ruby"
            "php" in firstLine -> "php"
            else -> "bash"
        }
    }
    return when {
        "<?php" in code -> "php"
        code.startsWith("<?xml") -> "xml"
        code.startsWith("<") -> if (HtmlTagHints.any { code.contains(it, ignoreCase = true) }) "html" else "xml"
        (code.startsWith("{") || code.startsWith("[")) && parsesAsJson(code) -> "json"
        looksLikeCss(code) -> "css"
        TomlSection.containsMatchIn(code) && TomlKeyValue.containsMatchIn(code) -> "toml"
        looksLikeYaml(code) -> "yaml"
        else -> null
    }
}

private fun parsesAsJson(code: String): Boolean = runCatching { Json.parseToJsonElement(code) }.isSuccess

private fun looksLikeCss(code: String): Boolean {
    val selector = code.substringBefore('{', missingDelimiterValue = "")
    if (selector.isBlank() || selector.any { it in "()=;" } || CodeDeclarationStart.containsMatchIn(selector)) return false
    return CssDeclaration.containsMatchIn(code)
}

private fun looksLikeYaml(code: String): Boolean {
    val meaningfulLines = code.lines().map { it.trimEnd() }.filter { it.isNotBlank() && !it.trimStart().startsWith("#") }
    if (meaningfulLines.size < 2 || meaningfulLines.any { it.endsWith(";") || it.endsWith("{") }) return false
    return meaningfulLines.count { YamlLine.matches(it) } >= meaningfulLines.size * 0.7
}

private fun bestScoringLanguage(code: String): String? {
    val scores = CodeLanguages.mapNotNull { language -> scoreOf(language.id, code)?.let { language.id to it } }
    val best = scores.maxByOrNull { it.second } ?: return null
    if (best.second < MIN_CONFIDENT_SCORE) return null
    val tiedLanguages = scores.filter { abs(it.second - best.second) < 1e-9 }.map { it.first }.toSet()
    if (tiedLanguages.size > 1 && tiedLanguages !in LanguagesThatMayTie) return null
    val runnerUp = scores.filter { it.first !in tiedLanguages }.maxOfOrNull { it.second } ?: 0.0
    return if (best.second >= runnerUp * WINNING_MARGIN) best.first else null
}

private fun scoreOf(languageId: String, code: String): Double? {
    val rules = CodeLanguageRulesById[languageId] ?: return null
    if (rules.keywords.isEmpty()) return null
    if (languageId == "sql" && !SqlStatement.containsMatchIn(code)) return null
    val keywordScore = codeTokensFor(code, languageId)
        .filter { it.kind == CodeTokenKind.KEYWORD }
        .sumOf { token ->
            val word = code.substring(token.start, token.end)
            KeywordWeights[if (rules.keywordsIgnoreCase) word.lowercase() else word] ?: 0.0
        }
    val hintScore = LanguageHints[languageId].orEmpty().filter { (hint, _) -> hint in code }.sumOf { (_, weight) -> weight }
    return keywordScore + hintScore
}

private fun comparedKeywords(rules: CodeLanguageRules): Set<String> =
    if (rules.keywordsIgnoreCase) rules.keywords.map { it.lowercase() }.toSet() else rules.keywords

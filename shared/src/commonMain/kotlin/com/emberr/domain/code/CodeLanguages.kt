package com.emberr.domain.code

const val PLAIN_TEXT_CODE_LANGUAGE = "plaintext"

data class CodeLanguage(
    val id: String,
    val displayName: String,
    val otherNames: Set<String> = emptySet()
)

val CodeLanguages: List<CodeLanguage> = listOf(
    CodeLanguage("bash", "Bash", setOf("sh", "shell", "zsh")),
    CodeLanguage("c", "C", setOf("h")),
    CodeLanguage("cpp", "C++", setOf("c++", "cc", "cxx", "hpp")),
    CodeLanguage("csharp", "C#", setOf("c#", "cs")),
    CodeLanguage("css", "CSS"),
    CodeLanguage("dart", "Dart"),
    CodeLanguage("go", "Go", setOf("golang")),
    CodeLanguage("html", "HTML", setOf("htm")),
    CodeLanguage("java", "Java"),
    CodeLanguage("javascript", "JavaScript", setOf("js", "jsx", "mjs")),
    CodeLanguage("json", "JSON"),
    CodeLanguage("kotlin", "Kotlin", setOf("kt", "kts")),
    CodeLanguage("lua", "Lua"),
    CodeLanguage("markdown", "Markdown", setOf("md")),
    CodeLanguage("php", "PHP"),
    CodeLanguage("powershell", "PowerShell", setOf("ps1", "pwsh")),
    CodeLanguage("python", "Python", setOf("py")),
    CodeLanguage("ruby", "Ruby", setOf("rb")),
    CodeLanguage("rust", "Rust", setOf("rs")),
    CodeLanguage("sql", "SQL"),
    CodeLanguage("swift", "Swift"),
    CodeLanguage("toml", "TOML"),
    CodeLanguage("typescript", "TypeScript", setOf("ts", "tsx")),
    CodeLanguage("xml", "XML", setOf("svg")),
    CodeLanguage("yaml", "YAML", setOf("yml"))
)

fun codeLanguageFor(savedLanguage: String): CodeLanguage? {
    val name = savedLanguage.trim().lowercase()
    return CodeLanguages.firstOrNull { it.id == name || name in it.otherNames }
}

fun CodeLanguage.hasShortNameStartingWith(text: String): Boolean =
    id.startsWith(text, ignoreCase = true) || otherNames.any { it.startsWith(text, ignoreCase = true) }

private val PlainTextLanguageNames = setOf(PLAIN_TEXT_CODE_LANGUAGE, "text", "txt", "plain")

fun isPlainTextCodeLanguage(savedLanguage: String): Boolean =
    savedLanguage.isBlank() || savedLanguage.trim().lowercase() in PlainTextLanguageNames

package com.emberr.domain.code

internal class StringRule(val open: String, val close: String, val spansLines: Boolean, val usesBackslashEscapes: Boolean = true)

internal class CodeLanguageRules(
    val keywords: Set<String> = emptySet(),
    val constants: Set<String> = setOf("true", "false", "null"),
    val lineComments: List<String> = emptyList(),
    val blockComments: List<Pair<String, String>> = emptyList(),
    val strings: List<StringRule> = QuoteStrings,
    val keywordsIgnoreCase: Boolean = false,
    val capitalizedWordsAreTypes: Boolean = false,
    val variablePrefix: Char? = null,
    val propertyMarker: Char? = null,
    val hashStartsDirective: Boolean = false,
    val atStartsAnnotation: Boolean = false,
    val dashesInWords: Boolean = false,
    val isMarkup: Boolean = false
)

private fun singleLine(quote: String) = StringRule(quote, quote, spansLines = false)
private fun multiLine(quote: String) = StringRule(quote, quote, spansLines = true)
private fun rawSingleLine(quote: String) = StringRule(quote, quote, spansLines = false, usesBackslashEscapes = false)
private fun rawMultiLine(quote: String) = StringRule(quote, quote, spansLines = true, usesBackslashEscapes = false)

private val QuoteStrings = listOf(singleLine("\""), singleLine("'"))
private val RawSingleQuoteStrings = listOf(singleLine("\""), rawSingleLine("'"))
private val SlashComments = listOf("//")
private val CStyleBlockComments = listOf("/*" to "*/")
private val HashComments = listOf("#")

private val CKeywords = setOf(
    "auto", "break", "case", "char", "const", "continue", "default", "do", "double", "else", "enum", "extern",
    "float", "for", "goto", "if", "inline", "int", "long", "register", "restrict", "return", "short", "signed",
    "sizeof", "static", "struct", "switch", "typedef", "union", "unsigned", "void", "volatile", "while", "bool"
)

private val JavaScriptKeywords = setOf(
    "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete", "do", "else", "export",
    "extends", "finally", "for", "function", "if", "import", "in", "instanceof", "let", "new", "return", "super",
    "switch", "this", "throw", "try", "typeof", "var", "void", "while", "with", "yield", "async", "await", "of",
    "static", "get", "set", "from", "as"
)

internal val CodeLanguageRulesById: Map<String, CodeLanguageRules> = mapOf(
    "bash" to CodeLanguageRules(
        keywords = setOf(
            "if", "then", "else", "elif", "fi", "case", "esac", "for", "select", "while", "until", "do", "done", "in",
            "function", "time", "return", "exit", "break", "continue", "local", "export", "readonly", "declare",
            "unset", "shift", "source", "alias"
        ),
        constants = setOf("true", "false"),
        lineComments = HashComments,
        strings = RawSingleQuoteStrings,
        variablePrefix = '$'
    ),
    "c" to CodeLanguageRules(
        keywords = CKeywords,
        constants = setOf("NULL", "true", "false"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        hashStartsDirective = true
    ),
    "cpp" to CodeLanguageRules(
        keywords = CKeywords + setOf(
            "alignas", "alignof", "and", "asm", "catch", "class", "constexpr", "const_cast", "decltype", "delete",
            "dynamic_cast", "explicit", "export", "friend", "mutable", "namespace", "new", "noexcept", "not", "operator",
            "or", "private", "protected", "public", "reinterpret_cast", "static_assert", "static_cast", "template",
            "this", "thread_local", "throw", "try", "typeid", "typename", "using", "virtual", "wchar_t", "override",
            "final", "concept", "requires", "co_await", "co_return", "co_yield"
        ),
        constants = setOf("nullptr", "NULL", "true", "false"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        capitalizedWordsAreTypes = true,
        hashStartsDirective = true
    ),
    "csharp" to CodeLanguageRules(
        keywords = setOf(
            "abstract", "as", "base", "bool", "break", "byte", "case", "catch", "char", "checked", "class", "const",
            "continue", "decimal", "default", "delegate", "do", "double", "else", "enum", "event", "explicit", "extern",
            "finally", "fixed", "float", "for", "foreach", "goto", "if", "implicit", "in", "int", "interface",
            "internal", "is", "lock", "long", "namespace", "new", "object", "operator", "out", "override", "params",
            "private", "protected", "public", "readonly", "ref", "return", "sbyte", "sealed", "short", "sizeof",
            "stackalloc", "static", "string", "struct", "switch", "this", "throw", "try", "typeof", "uint", "ulong",
            "unchecked", "unsafe", "ushort", "using", "virtual", "void", "volatile", "while", "var", "async", "await",
            "get", "set", "value", "record", "init", "yield"
        ),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(StringRule("@\"", "\"", spansLines = true, usesBackslashEscapes = false)) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        hashStartsDirective = true
    ),
    "css" to CodeLanguageRules(
        constants = emptySet(),
        blockComments = CStyleBlockComments,
        propertyMarker = ':',
        atStartsAnnotation = true,
        dashesInWords = true
    ),
    "dart" to CodeLanguageRules(
        keywords = setOf(
            "abstract", "as", "assert", "async", "await", "break", "case", "catch", "class", "const", "continue",
            "covariant", "default", "deferred", "do", "dynamic", "else", "enum", "export", "extends", "extension",
            "external", "factory", "final", "finally", "for", "get", "if", "implements", "import", "in", "interface",
            "is", "late", "library", "mixin", "new", "on", "operator", "part", "required", "rethrow", "return",
            "sealed", "set", "show", "static", "super", "switch", "sync", "this", "throw", "try", "typedef", "var",
            "void", "when", "while", "with", "yield"
        ),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("\"\"\""), multiLine("'''")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "go" to CodeLanguageRules(
        keywords = setOf(
            "break", "case", "chan", "const", "continue", "default", "defer", "else", "fallthrough", "for", "func", "go",
            "goto", "if", "import", "interface", "map", "package", "range", "return", "select", "struct", "switch",
            "type", "var"
        ),
        constants = setOf("true", "false", "nil", "iota"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(rawMultiLine("`")) + QuoteStrings,
        capitalizedWordsAreTypes = true
    ),
    "html" to CodeLanguageRules(isMarkup = true),
    "java" to CodeLanguageRules(
        keywords = setOf(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private",
            "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "var", "record", "yield", "sealed",
            "permits"
        ),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("\"\"\"")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "javascript" to CodeLanguageRules(
        keywords = JavaScriptKeywords,
        constants = setOf("true", "false", "null", "undefined", "NaN", "Infinity"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("`")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "json" to CodeLanguageRules(
        strings = listOf(singleLine("\"")),
        propertyMarker = ':'
    ),
    "kotlin" to CodeLanguageRules(
        keywords = setOf(
            "package", "import", "class", "interface", "object", "fun", "val", "var", "if", "else", "when", "for",
            "while", "do", "return", "break", "continue", "try", "catch", "finally", "throw", "in", "is", "as",
            "typealias", "this", "super", "private", "public", "protected", "internal", "override", "open", "abstract",
            "sealed", "data", "enum", "companion", "inline", "suspend", "lateinit", "const", "vararg", "reified",
            "crossinline", "noinline", "operator", "infix", "external", "annotation", "inner", "out", "by", "init",
            "constructor", "where"
        ),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(rawMultiLine("\"\"\"")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "lua" to CodeLanguageRules(
        keywords = setOf(
            "and", "break", "do", "else", "elseif", "end", "for", "function", "goto", "if", "in", "local", "not", "or",
            "repeat", "return", "then", "until", "while"
        ),
        constants = setOf("true", "false", "nil"),
        lineComments = listOf("--"),
        blockComments = listOf("--[[" to "]]"),
        strings = listOf(StringRule("[[", "]]", spansLines = true, usesBackslashEscapes = false)) + QuoteStrings
    ),
    "php" to CodeLanguageRules(
        keywords = setOf(
            "abstract", "and", "array", "as", "break", "callable", "case", "catch", "class", "clone", "const",
            "continue", "declare", "default", "do", "echo", "else", "elseif", "empty", "endfor", "endforeach", "endif",
            "endswitch", "endwhile", "extends", "final", "finally", "fn", "for", "foreach", "function", "global",
            "goto", "if", "implements", "include", "include_once", "instanceof", "insteadof", "interface", "isset",
            "list", "match", "namespace", "new", "or", "print", "private", "protected", "public", "readonly",
            "require", "require_once", "return", "static", "switch", "throw", "trait", "try", "unset", "use", "var",
            "while", "xor", "yield", "php"
        ),
        constants = setOf("true", "false", "null", "TRUE", "FALSE", "NULL"),
        lineComments = SlashComments + HashComments,
        blockComments = CStyleBlockComments,
        capitalizedWordsAreTypes = true,
        variablePrefix = '$'
    ),
    "powershell" to CodeLanguageRules(
        keywords = setOf(
            "begin", "break", "catch", "class", "continue", "data", "define", "do", "dynamicparam", "else", "elseif",
            "end", "exit", "filter", "finally", "for", "foreach", "from", "function", "if", "in", "param", "process",
            "return", "switch", "throw", "trap", "try", "until", "using", "var", "while", "workflow"
        ),
        constants = emptySet(),
        lineComments = HashComments,
        blockComments = listOf("<#" to "#>"),
        strings = listOf(rawSingleLine("\""), rawSingleLine("'")),
        keywordsIgnoreCase = true,
        variablePrefix = '$'
    ),
    "python" to CodeLanguageRules(
        keywords = setOf(
            "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif", "else",
            "except", "finally", "for", "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not", "or",
            "pass", "raise", "return", "try", "while", "with", "yield", "match", "case", "self"
        ),
        constants = setOf("True", "False", "None"),
        lineComments = HashComments,
        strings = listOf(multiLine("\"\"\""), multiLine("'''")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "ruby" to CodeLanguageRules(
        keywords = setOf(
            "alias", "and", "begin", "break", "case", "class", "def", "do", "else", "elsif", "end", "ensure", "for",
            "if", "in", "module", "next", "not", "or", "redo", "rescue", "retry", "return", "self", "super", "then",
            "undef", "unless", "until", "when", "while", "yield", "require", "attr_accessor", "attr_reader"
        ),
        constants = setOf("true", "false", "nil"),
        lineComments = HashComments,
        capitalizedWordsAreTypes = true,
        variablePrefix = '@'
    ),
    "rust" to CodeLanguageRules(
        keywords = setOf(
            "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum", "extern", "fn", "for",
            "if", "impl", "in", "let", "loop", "match", "mod", "move", "mut", "pub", "ref", "return", "self", "Self",
            "static", "struct", "super", "trait", "type", "unsafe", "use", "where", "while"
        ),
        constants = setOf("true", "false", "None"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("\"")),
        capitalizedWordsAreTypes = true
    ),
    "sql" to CodeLanguageRules(
        keywords = setOf(
            "select", "from", "where", "insert", "into", "values", "update", "set", "delete", "create", "table", "drop",
            "alter", "add", "column", "index", "primary", "key", "foreign", "references", "join", "inner", "left",
            "right", "outer", "full", "on", "group", "by", "order", "having", "limit", "offset", "as", "and", "or",
            "not", "is", "in", "between", "like", "distinct", "union", "all", "case", "when", "then", "else", "end",
            "exists", "default", "unique", "check", "view", "begin", "commit", "rollback", "transaction", "with",
            "returning", "asc", "desc", "if", "replace", "integer", "text", "varchar", "boolean", "real"
        ),
        lineComments = listOf("--"),
        blockComments = CStyleBlockComments,
        strings = listOf(rawSingleLine("\""), rawSingleLine("'")),
        keywordsIgnoreCase = true
    ),
    "swift" to CodeLanguageRules(
        keywords = setOf(
            "associatedtype", "class", "deinit", "enum", "extension", "fileprivate", "func", "import", "init", "inout",
            "internal", "let", "open", "operator", "private", "protocol", "public", "rethrows", "static", "struct",
            "subscript", "typealias", "var", "break", "case", "continue", "default", "defer", "do", "else",
            "fallthrough", "for", "guard", "if", "in", "repeat", "return", "switch", "where", "while", "as", "catch",
            "is", "super", "self", "Self", "throw", "throws", "try", "async", "await", "some", "any"
        ),
        constants = setOf("true", "false", "nil"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("\"\"\""), singleLine("\"")),
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "toml" to CodeLanguageRules(
        constants = setOf("true", "false"),
        lineComments = HashComments,
        strings = listOf(multiLine("\"\"\""), rawMultiLine("'''")) + RawSingleQuoteStrings,
        propertyMarker = '=',
        dashesInWords = true
    ),
    "typescript" to CodeLanguageRules(
        keywords = JavaScriptKeywords + setOf(
            "interface", "type", "enum", "implements", "private", "protected", "public", "readonly", "abstract",
            "declare", "namespace", "module", "keyof", "infer", "is", "never", "unknown", "any", "string", "number",
            "boolean", "symbol", "bigint", "object", "satisfies"
        ),
        constants = setOf("true", "false", "null", "undefined", "NaN", "Infinity"),
        lineComments = SlashComments,
        blockComments = CStyleBlockComments,
        strings = listOf(multiLine("`")) + QuoteStrings,
        capitalizedWordsAreTypes = true,
        atStartsAnnotation = true
    ),
    "xml" to CodeLanguageRules(isMarkup = true),
    "yaml" to CodeLanguageRules(
        constants = setOf("true", "false", "null", "yes", "no", "on", "off"),
        lineComments = HashComments,
        strings = RawSingleQuoteStrings,
        propertyMarker = ':',
        dashesInWords = true
    )
)

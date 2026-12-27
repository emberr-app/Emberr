// The patterns that tell what a line of Markdown is.
package com.emberr.presentation.markdownfile.preview

private const val LINK_NAME = """\[((?!\^)[^\[\]]*[^\[\]\s])]:"""
private const val LINK_ADDRESS = """<[^<>]+>|\S+"""
private const val LINK_TITLE = """"[^"]*"|'[^']*'|\([^()]*\)"""

/** A footnote's place in the text, such as "[^1]"; its note starts with the same and a ":". */
internal const val FOOTNOTE_REFERENCE = """\[\^([^\[\]\s]+)]"""

/** The address of a picture inside its round brackets, with any title; "<" and ">" around it allow brackets in the address. */
internal const val PICTURE_DESTINATION = """(?:<[^<>]+>[^()]*|[^()]+)"""

/** The address of a link around a picture. */
internal const val DESTINATION_AROUND_PICTURE = """(?:<[^<>]+>|[^()\s]+)"""

internal val headingPrefix = Regex("""^(#{1,6})[ \t]+""")
internal val calloutPrefix = Regex("""^>[ \t]?\[!([A-Za-z][A-Za-z0-9_-]*)][+-]?[ \t]*""")
internal val quotePrefix = Regex("""^(?:>[ \t]?)+""")
internal val checkboxPrefix = Regex("""^([ \t]*)[-*+] \[([ xX])] """)
internal val bulletPrefix = Regex("""^([ \t]*)[-*+] """)
internal val dividerLine = Regex("""^(-{3,}|\*{3,}|_{3,})[ \t]*$""")
internal val numberedMarker = Regex("""^([ \t]*)(\d{1,9})([.)] )""")
internal val codeFenceStart = Regex("""^[ \t]*(`{3,}|~{3,})([^`]*)$""")
internal val tableDelimiterLine = Regex("""^[ \t]*\|?[ \t]*:?-+:?[ \t]*(\|[ \t]*:?-+:?[ \t]*)*\|?[ \t]*$""")
internal val headingUnderline = Regex("""^ {0,3}(={3,}|-{3,})[ \t]*$""")
internal val linkDefinitionLine =
    Regex("""^( {0,3}${LINK_NAME}[ \t]*)(${LINK_ADDRESS})(?:[ \t]+(?:${LINK_TITLE}))?[ \t]*$""")
internal val footnoteMarker = Regex("""^ {0,3}${FOOTNOTE_REFERENCE}:[ \t]*""")
internal val indentedText = Regex("""^(\t| {4})""")

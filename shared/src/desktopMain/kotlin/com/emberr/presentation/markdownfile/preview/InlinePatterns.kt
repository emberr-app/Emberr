// The patterns that find formatting inside a line of Markdown.
package com.emberr.presentation.markdownfile.preview

private const val IMAGE_ADDRESS = """\((?:${PICTURE_DESTINATION})?\)"""
private const val LINKED_IMAGE = """\[!\[([^\[\]]+)](?:${IMAGE_ADDRESS}|\[[^\[\]]*])?]"""

internal val escapePattern = Regex("""\\([!-/:-@\[-`{-~])""")
internal val doubleBacktickCodePattern = Regex("""(?<!`)``(?!`)(.+?)(?<!`)``(?!`)""")
internal val codePattern = Regex("""(?<!`)`([^`]+)`(?!`)""")
internal val linkedImagePattern = Regex("""${LINKED_IMAGE}\((${DESTINATION_AROUND_PICTURE})\)""")
internal val referenceLinkedImagePattern = Regex("""${LINKED_IMAGE}\[([^\[\]]+)]""")
internal val namedImagePattern = Regex("""!\[([^\[\]]+)]${IMAGE_ADDRESS}""")
internal val unnamedImagePattern = Regex("""!\[]\(<?(?:[^()<>]*/)?([^()<>/]+)>?\)""")
internal val referenceImagePattern = Regex("""!\[([^\[\]]+)](?:\[([^\[\]]*)]|(?![\[(]))""")
internal val unnamedReferenceImagePattern = Regex("""!\[]\[([^\[\]]+)]""")
internal val linkPattern =
    Regex("""\[([^\[\]]+)]\((<[^<>]*>|[^()\s]*(?:\([^()\s]*\)[^()\s]*)*)(?:\s+"[^"]*")?\)""")
internal val footnotePattern = Regex(FOOTNOTE_REFERENCE)
internal val referenceLinkPattern = Regex("""(?<![!\]])\[([^\[\]]+)](?:\[([^\[\]]*)]|(?![\[(]))""")
internal val namedWikiLinkPattern = Regex("""!?\[\[[^\[\]|]+\|([^\[\]|]+)]]""")
internal val wikiLinkPattern = Regex("""!?\[\[([^\[\]|]+)]]""")
internal val bracketedAddressPattern = Regex("""<(https?://[^\s<>]+)>""")
internal val addressPattern = Regex("""https?://[^\s<>()\[\]]*[^\s<>()\[\].,;:!?'"*_~=]""")
internal val textColorPattern = Regex("""<span style="color:\s*(#[0-9A-Fa-f]{6});?">(.+?)</span>""")
internal val coloredHighlightPattern = Regex("""<mark class="([^"]+)"[^<>]*>(.+?)</mark>""")
internal val underlinePattern = Regex("""<u>(.+?)</u>""")
internal val htmlPattern = Regex("""<!--.*?-->|</?[A-Za-z][^<>]*>""")
internal val boldItalicPattern = Regex("""\*\*\*(?=[^\s*])(.+?)(?<=\S)\*\*\*""")
internal val boldPattern = Regex("""\*\*(?=[^\s*])(.+?)(?<=\S)\*\*(?!\*(?!\*))""")
internal val italicPattern = Regex("""(?<!\*)\*(?=[^\s*])([^*]+?)(?<=\S)\*(?!\*)""")
internal val underscoreBoldPattern = Regex("""(?<![\w])__(?=[^\s_])(.+?)(?<=\S)__(?![\w])""")
internal val underscoreItalicPattern = Regex("""(?<![\w])_(?=[^\s_])([^_]+?)(?<=\S)_(?![\w])""")
internal val strikethroughPattern = Regex("""~~(?=\S)(.+?)(?<=\S)~~""")
internal val highlightPattern = Regex("""==(?=\S)(.+?)(?<=\S)==""")

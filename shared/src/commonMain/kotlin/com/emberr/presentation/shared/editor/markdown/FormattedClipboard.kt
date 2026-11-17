package com.emberr.presentation.shared.editor.markdown

expect object FormattedClipboard {
    fun holdsText(): Boolean
    fun plainText(): String?
    fun markdownOfFormattedText(): String?
    fun copy(plainText: String, html: String): Boolean
}

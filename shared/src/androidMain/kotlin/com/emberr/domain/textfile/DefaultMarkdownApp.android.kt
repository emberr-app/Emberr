// Leaves the default app for .md files to Android's own settings.
package com.emberr.domain.textfile

/** Returns null, because Android asks the user itself when a file is opened. */
actual fun defaultMarkdownAppOrNull(): DefaultMarkdownApp? = null

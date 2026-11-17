package com.emberr.domain.icons

private const val PACK_ICON_PREFIX = "reicon:"
private const val IMAGE_ICON_PREFIX = "image:"

enum class PackIconWeight(val savedName: String) {
    OUTLINE("outline"),
    FILLED("filled")
}

sealed interface NoteIconValue {
    val savedText: String

    data class Emoji(val emoji: String) : NoteIconValue {
        override val savedText: String get() = emoji
    }

    data class PackIcon(val name: String, val weight: PackIconWeight) : NoteIconValue {
        override val savedText: String get() = "$PACK_ICON_PREFIX${weight.savedName}:$name"
    }

    data class ImageIcon(val fileName: String) : NoteIconValue {
        override val savedText: String get() = "$IMAGE_ICON_PREFIX$fileName"
    }

    companion object {
        fun fromSaved(savedIcon: String?): NoteIconValue? {
            if (savedIcon.isNullOrBlank()) return null
            if (savedIcon.startsWith(PACK_ICON_PREFIX)) {
                val packText = savedIcon.removePrefix(PACK_ICON_PREFIX)
                val weightName = packText.substringBefore(':')
                val name = packText.substringAfter(':', missingDelimiterValue = "")
                val weight = PackIconWeight.entries.firstOrNull { it.savedName == weightName }
                if (weight != null && name.isNotEmpty()) return PackIcon(name, weight)
            }
            if (savedIcon.startsWith(IMAGE_ICON_PREFIX) && savedIcon.length > IMAGE_ICON_PREFIX.length) {
                return ImageIcon(savedIcon.removePrefix(IMAGE_ICON_PREFIX))
            }
            return Emoji(savedIcon)
        }
    }
}

fun iconImageFileNameOf(savedIcon: String?): String? =
    (NoteIconValue.fromSaved(savedIcon) as? NoteIconValue.ImageIcon)?.fileName

fun emojiIconOrNull(savedIcon: String?): String? =
    (NoteIconValue.fromSaved(savedIcon) as? NoteIconValue.Emoji)?.emoji

// Picks a few clear genres out of the many subjects Open Library lists for a book.
package com.emberr.domain.book

private const val MOST_GENRES = 3
private const val GENRE_SUBJECT_PREFIX = "genre:"
private val subjectSeparators = charArrayOf(',', '/', '&')

/** Each genre with the subjects that mean it; on a tie the earlier genre comes first. */
private val subjectsByGenre = linkedMapOf(
    "Science fiction" to setOf("science fiction", "american science fiction", "english science fiction"),
    "Fantasy" to setOf("fantasy", "fantasy fiction", "english fantasy fiction", "american fantasy fiction"),
    "Mystery" to setOf("mystery", "mystery fiction", "detective and mystery stories", "mystery and detective stories", "mystery & detective"),
    "Thriller" to setOf("thriller", "thrillers", "suspense", "suspense fiction"),
    "Horror" to setOf("horror", "horror fiction", "horror stories", "horror tales"),
    "Romance" to setOf("romance", "romance fiction", "love stories"),
    "Historical fiction" to setOf("historical fiction"),
    "Classics" to setOf("classics", "classic literature"),
    "Comics" to setOf("comics", "graphic novels", "comic books", "comics & graphic novels"),
    "Poetry" to setOf("poetry", "poems"),
    "Drama" to setOf("drama", "plays"),
    "Short stories" to setOf("short stories"),
    "Young adult" to setOf("young adult", "young adult fiction"),
    "Children's" to setOf("children's fiction", "children's stories", "juvenile fiction", "picture books"),
    "Biography" to setOf("biography", "autobiography", "biography & autobiography", "memoir", "memoirs"),
    "Self-help" to setOf("self-help", "self-actualization (psychology)"),
    "Business" to setOf("business", "economics", "business & economics"),
    "Psychology" to setOf("psychology"),
    "Philosophy" to setOf("philosophy"),
    "Religion" to setOf("religion"),
    "Science" to setOf("science"),
    "Technology" to setOf("technology", "computers", "computer programming"),
    "Art" to setOf("art"),
    "Cooking" to setOf("cooking", "cookbooks"),
    "Travel" to setOf("travel"),
    "History" to setOf("history")
)

/** Returns up to three English genre names, the most mentioned first; a genre mentioned less than half as often as the top one is left out. */
internal fun bookGenresFrom(subjects: List<String>): List<String> {
    val namesOfEachSubject = subjects.map(::namesInSubject)
    val mentionsByGenre = subjectsByGenre
        .mapValues { (_, genreSubjects) -> namesOfEachSubject.count { names -> names.any { it in genreSubjects } } }
        .filterValues { mentions -> mentions > 0 }
    val mostMentions = mentionsByGenre.values.maxOrNull() ?: return emptyList()
    return mentionsByGenre.entries
        .filter { (_, mentions) -> mentions * 2 >= mostMentions }
        .sortedByDescending { (_, mentions) -> mentions }
        .take(MOST_GENRES)
        .map { (genre, _) -> genre }
}

/** Splits a subject such as "Fiction, fantasy, general" into its parts, keeping the whole subject too. */
private fun namesInSubject(subject: String): List<String> {
    val wholeSubject = subject.lowercase().removePrefix(GENRE_SUBJECT_PREFIX).trim()
    return wholeSubject.split(*subjectSeparators).map { it.trim() } + wholeSubject
}

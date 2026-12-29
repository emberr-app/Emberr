// Sample blocks for tests: one of every block type, with values that differ from the defaults.
package com.emberr.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** Holds the sample blocks. */
object TestNoteBlocks {

    val everyInlineStyle = InlineSpan(
        start = 0,
        end = 3,
        bold = true,
        italic = true,
        strikeThrough = true,
        underline = true,
        highlight = true
    )

    /** Returns one block of every type. */
    fun oneOfEveryBlockType(): List<NoteBlock> = listOf(
        TextBlock(
            id = "text-1",
            text = "hello",
            indentationLevel = 2,
            textAlignment = TextAlignment.CENTER,
            inlineSpans = listOf(everyInlineStyle),
            isBold = true,
            isItalic = true,
            isStrikeThrough = true,
            isUnderlined = true,
            isDeleted = true,
            isPinned = true,
            updatedAt = 101L
        ),
        HeadingBlock(
            id = "heading-1",
            text = "Title",
            level = 3,
            indentationLevel = 1,
            textAlignment = TextAlignment.RIGHT,
            inlineSpans = listOf(everyInlineStyle),
            isBold = true,
            isPinned = true,
            updatedAt = 102L
        ),
        QuoteBlock(
            id = "quote-1",
            text = "Quoted",
            indentationLevel = 1,
            textAlignment = TextAlignment.JUSTIFY,
            inlineSpans = listOf(everyInlineStyle),
            isItalic = true,
            updatedAt = 103L
        ),
        CheckboxBlock(
            id = "checkbox-1",
            text = "Call the plumber",
            isChecked = true,
            indentationLevel = 2,
            textAlignment = TextAlignment.CENTER,
            inlineSpans = listOf(everyInlineStyle),
            isBold = true,
            reminderTimestamp = 1_700_000_000_000L,
            completedAt = 1_700_000_500_000L,
            categoryId = "category-1",
            durationMinutes = 45,
            url = "https://example.com",
            description = "Bring the receipt",
            recurrenceRule = RecurrenceRule(
                frequency = RecurrenceFrequency.WEEKLY,
                interval = 2,
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
                untilDateString = "2026-12-31"
            ),
            personNoteIds = listOf("person-1", "person-2"),
            isDeleted = true,
            isPinned = true,
            updatedAt = 104L
        ),
        BulletedListBlock(
            id = "bullet-1",
            text = "First",
            indentationLevel = 3,
            inlineSpans = listOf(everyInlineStyle),
            updatedAt = 105L
        ),
        NumberedListBlock(
            id = "number-1",
            text = "Step",
            number = 7,
            indentationLevel = 1,
            inlineSpans = listOf(everyInlineStyle),
            updatedAt = 106L
        ),
        ToggleBlock(
            id = "toggle-1",
            text = "Details",
            isExpanded = false,
            indentationLevel = 1,
            inlineSpans = listOf(everyInlineStyle),
            updatedAt = 107L
        ),
        CalloutBlock(
            id = "callout-1",
            text = "Remember this",
            calloutTypeName = CalloutType.WARNING.name,
            isFoldable = true,
            isExpanded = false,
            indentationLevel = 1,
            textAlignment = TextAlignment.CENTER,
            inlineSpans = listOf(everyInlineStyle),
            isBold = true,
            isHighlighted = true,
            highlightColorName = "blue",
            isPinned = true,
            updatedAt = 120L
        ),
        CalloutBoxBlock(
            id = "callout-box-1",
            icon = "💡",
            backgroundColorName = "green",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 121L
        ),
        CodeBlock(
            id = "code-1",
            code = "val answer = 42",
            language = "kotlin",
            indentationLevel = 1,
            textAlignment = TextAlignment.LEFT,
            isBold = true,
            updatedAt = 108L
        ),
        BookmarkBlock(
            id = "bookmark-1",
            url = "https://example.com/article",
            title = "An article",
            description = "Worth reading",
            previewImageUrl = "https://example.com/preview.png",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 109L
        ),
        LinkedNoteBlock(
            id = "linked-1",
            linkedNoteId = "note-42",
            showIcon = false,
            showCoverImage = true,
            indentationLevel = 1,
            updatedAt = 110L
        ),
        ImageBlock(
            id = "image-1",
            localFilePath = "stored-image.png",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 111L
        ),
        DocumentBlock(
            id = "document-1",
            localFilePath = "stored-document.pdf",
            fileName = "invoice.pdf",
            mimeType = "application/pdf",
            fileSizeString = "1.2 MB",
            indentationLevel = 1,
            updatedAt = 112L
        ),
        TableBlock(
            id = "table-1",
            rows = listOf(listOf("Header A", "Header B"), listOf("Cell A", "Cell B")),
            cellStyles = mapOf(
                "0:0" to TableCellStyle(
                    backgroundColorHex = "#FFEEEEEE",
                    textColorHex = "#FF111111",
                    isBold = true,
                    isItalic = true,
                    isUnderlined = true,
                    isStrikeThrough = true,
                    isCode = true,
                    contentType = TableCellContentType.EMAIL,
                    alignment = TextAlignment.CENTER
                )
            ),
            rowStyles = mapOf("0" to TableCellStyle(isBold = true)),
            columnStyles = mapOf("1" to TableCellStyle(contentType = TableCellContentType.LINK)),
            columnWidths = mapOf("0" to 180, "1" to 240),
            indentationLevel = 1,
            updatedAt = 113L
        ),
        VoiceBlock(
            id = "voice-1",
            localFilePath = "stored-voice.m4a",
            durationSeconds = 42,
            indentationLevel = 1,
            updatedAt = 114L
        ),
        CanvasBlock(
            id = "canvas-1",
            canvasNoteId = "canvas-note-7",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 115L
        ),
        PropertyBlock(
            id = "property-1",
            propertyType = PropertyType.DUE_DATE,
            date = LocalDate(2026, 9, 27),
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 118L
        ),
        DatabaseBlock(
            id = "database-1",
            databaseId = "database-id-3",
            title = "Reading list",
            columns = listOf(
                DatabaseColumnTarget.Property(PropertyType.STATUS),
                DatabaseColumnTarget.Property(PropertyType.DUE_DATE),
                DatabaseColumnTarget.Property(PropertyType.TAGS),
                DatabaseColumnTarget.CustomProperty("client-id")
            ),
            customProperties = listOf(
                DatabaseCustomProperty(id = "client-id", name = "Client", valueType = PropertyValueType.SINGLE_CHOICE),
                DatabaseCustomProperty(id = "kickoff-id", name = "Kickoff", valueType = PropertyValueType.DATE)
            ),
            columnWidths = mapOf(NOTES_COLUMN_KEY to 240, PropertyType.STATUS.name to 160, "client-id" to 200),
            views = listOf(
                DatabaseView(
                    id = DEFAULT_VIEW_ID,
                    name = "Table",
                    type = DatabaseViewType.TABLE,
                    filters = listOf(
                        DatabaseFilter(
                            id = "filter-1",
                            target = DatabaseColumnTarget.Property(PropertyType.STATUS),
                            condition = DatabaseFilterCondition.IS,
                            tagName = "Reading"
                        ),
                        DatabaseFilter(
                            id = "filter-2",
                            target = DatabaseColumnTarget.Property(PropertyType.DUE_DATE),
                            condition = DatabaseFilterCondition.IS_BEFORE,
                            date = LocalDate(2026, 12, 31)
                        ),
                        DatabaseFilter(
                            id = "filter-3",
                            target = DatabaseColumnTarget.NotesTitle,
                            condition = DatabaseFilterCondition.CONTAINS,
                            text = "dune"
                        ),
                        DatabaseFilter(
                            id = "filter-4",
                            target = DatabaseColumnTarget.CustomProperty("client-id"),
                            condition = DatabaseFilterCondition.IS,
                            tagName = "Acme"
                        )
                    ),
                    sorts = listOf(DatabaseSort(target = DatabaseColumnTarget.NotesTitle, isDescending = true))
                )
            ),
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 119L
        ),
        MovieBlock(
            id = "movie-1",
            details = MovieDetails(
                tmdbId = 1396,
                kind = MovieKind.SHOW,
                title = "Breaking Bad",
                yearText = "2008–2013",
                tagline = "Chemistry is the study of change.",
                overview = "A chemistry teacher starts cooking.",
                runtimeMinutes = 47,
                seasonCount = 5,
                episodeCount = 62,
                ageRating = "TV-MA",
                tmdbRating = 9.5,
                genres = listOf("Crime", "Drama"),
                creditLabel = "Created by",
                creditNames = listOf("Vince Gilligan"),
                language = "English",
                countries = listOf("United States"),
                releaseDate = LocalDate(2008, 1, 20),
                posterUrl = "https://example.com/poster.jpg",
                posterFilePath = "/media/poster.jpg",
                cast = listOf(
                    MovieCastMember(
                        name = "Bryan Cranston",
                        character = "Walter White",
                        photoUrl = "https://example.com/bryan.jpg",
                        photoFilePath = "/media/bryan.jpg"
                    )
                )
            ),
            watchStatus = WatchStatus.WATCHING,
            ratingHalfStars = 9,
            watchStateChangedAt = 1_700_000_100_000L,
            addedAt = 1_700_000_000_000L,
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 120L
        ),
        WatchlistBlock(
            id = "watchlist-1",
            watchlistNoteId = "watchlist-note-1",
            title = "To watch",
            views = listOf(
                WatchlistViewSettings(id = "watchlist-view-1", name = "List", layout = WatchlistView.LIST),
                WatchlistViewSettings(
                    id = "watchlist-view-2",
                    name = "Board 2",
                    layout = WatchlistView.BOARD,
                    sortKey = WatchlistSortKey.YOUR_RATING,
                    sortsDescending = true,
                    filters = listOf(
                        WatchlistFilter(
                            id = "watchlist-filter-1",
                            field = WatchlistFilterField.STATUS,
                            condition = WatchlistFilterCondition.IS_ANY_OF,
                            picks = listOf(WatchStatus.WATCHING.name, WatchStatus.WATCHED.name)
                        ),
                        WatchlistFilter(
                            id = "watchlist-filter-2",
                            field = WatchlistFilterField.RELEASE_DATE,
                            condition = WatchlistFilterCondition.BETWEEN,
                            date = LocalDate(2000, 1, 1),
                            endDate = LocalDate(2010, 12, 31)
                        ),
                        WatchlistFilter(
                            id = "watchlist-filter-3",
                            field = WatchlistFilterField.YOUR_RATING,
                            condition = WatchlistFilterCondition.AT_LEAST,
                            number = 3.5
                        )
                    )
                )
            ),
            indentationLevel = 1,
            updatedAt = 121L
        ),
        BookBlock(
            id = "book-1",
            details = BookDetails(
                openLibraryId = "OL20893680W",
                title = "Piranesi",
                authors = listOf("Susanna Clarke"),
                firstPublishYear = 2020,
                pageCount = 272,
                genres = listOf("Fantasy"),
                description = "A man lives alone in an endless house.",
                isDescriptionLoaded = true,
                openLibraryRating = 4.3,
                coverUrl = "https://example.com/cover.jpg",
                coverFilePath = "/media/cover.jpg",
                subtitle = "A novel",
                seriesName = "The House",
                seriesNumber = "1",
                openLibraryRatingCount = 71,
                mainAuthorId = "OL1387961A",
                mainAuthor = BookAuthor(
                    name = "Susanna Clarke",
                    biography = "An English author.",
                    birthYear = 1959,
                    deathYear = 2059,
                    photoUrl = "https://example.com/author.jpg",
                    photoFilePath = "/media/author.jpg"
                )
            ),
            readingStatus = ReadingStatus.FINISHED,
            ratingHalfStars = 8,
            readingStateChangedAt = 1_700_000_100_000L,
            addedAt = 1_700_000_000_000L,
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 124L
        ),
        ReadingListBlock(
            id = "reading-list-1",
            readingListNoteId = "reading-list-note-1",
            title = "To read",
            views = listOf(
                ReadingListViewSettings(
                    id = "reading-list-view-1",
                    name = "Board",
                    layout = WatchlistView.BOARD,
                    sortKey = ReadingListSortKey.AUTHOR,
                    sortsDescending = true,
                    filters = listOf(
                        ReadingListFilter(
                            id = "reading-list-filter-1",
                            field = ReadingListFilterField.STATUS,
                            condition = WatchlistFilterCondition.IS_ANY_OF,
                            picks = listOf(ReadingStatus.READING.name)
                        ),
                        ReadingListFilter(
                            id = "reading-list-filter-2",
                            field = ReadingListFilterField.DATE_ADDED,
                            condition = WatchlistFilterCondition.BETWEEN,
                            date = LocalDate(2026, 1, 1),
                            endDate = LocalDate(2026, 12, 31)
                        ),
                        ReadingListFilter(
                            id = "reading-list-filter-3",
                            field = ReadingListFilterField.PAGES,
                            condition = WatchlistFilterCondition.SHORTER_THAN,
                            number = 300.0
                        )
                    ),
                    loadLimit = 10
                )
            ),
            indentationLevel = 1,
            updatedAt = 125L
        ),
        CredentialsBlock(
            id = "credentials-1",
            serviceName = "GitHub",
            loginUrl = "https://github.com/login",
            fields = listOf(
                CredentialField(id = "credential-field-1", kind = CredentialFieldKind.USERNAME, label = "Username", plainValue = "octocat"),
                CredentialField(
                    id = "credential-field-2",
                    kind = CredentialFieldKind.PASSWORD,
                    label = "Password",
                    encryptedValue = "c2VhbGVkLXBhc3N3b3Jk",
                    keyId = "credential-key-1"
                )
            ),
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 122L
        ),
        PersonDetailBlock(
            id = "person-detail-1",
            kind = PersonDetailKind.PHONE,
            label = "Mobile",
            value = "+1 617 555 0142",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 123L
        ),
        SolidDividerBlock(
            id = "solid-divider-1",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 116L
        ),
        ThreeDotDividerBlock(
            id = "dot-divider-1",
            indentationLevel = 1,
            updatedAt = 117L
        ),
        ColumnsBlock(
            id = "columns-1",
            indentationLevel = 1,
            isPinned = true,
            updatedAt = 124L
        ),
        ColumnBlock(
            id = "column-1",
            widthShare = 0.6f,
            indentationLevel = 2,
            updatedAt = 125L
        )
    )
}

package com.plusmobileapps.chefmate.admin

/** One editable highlight. [id] is a stable key for the editor list while items are reordered. */
data class ReleaseNoteItemDraft(val id: Int, val title: String = "", val body: String = "")

/**
 * Editable form of a [AdminReleaseNotes] row. Pure, so validation and conversion are unit tested
 * without Compose (see ReleaseNotesDraftTest).
 */
data class ReleaseNotesDraft(
    val version: String = "",
    val items: List<ReleaseNoteItemDraft> = listOf(ReleaseNoteItemDraft(id = 0)),
    val platforms: Set<String> = emptySet(),
    val published: Boolean = false,
    /** `YYYY-MM-DD`, or blank for "now" on a new row / "unchanged" on an existing one. */
    val releaseDate: String = "",
    /** The row's full `released_at` when loaded, kept so an untouched date isn't truncated. */
    val originalReleasedAt: String? = null,
    val isNew: Boolean = true,
) {
    fun addItem(): ReleaseNotesDraft =
        copy(items = items + ReleaseNoteItemDraft(id = (items.maxOfOrNull { it.id } ?: -1) + 1))

    fun updateItem(
        id: Int,
        transform: (ReleaseNoteItemDraft) -> ReleaseNoteItemDraft,
    ): ReleaseNotesDraft = copy(items = items.map { if (it.id == id) transform(it) else it })

    fun removeItem(id: Int): ReleaseNotesDraft = copy(items = items.filterNot { it.id == id })

    /** Moves the item [offset] places (negative = up), clamped to the list. */
    fun moveItem(id: Int, offset: Int): ReleaseNotesDraft {
        val from = items.indexOfFirst { it.id == id }
        if (from < 0) return this
        val to = (from + offset).coerceIn(0, items.lastIndex)
        if (to == from) return this
        val reordered = items.toMutableList().apply { add(to, removeAt(from)) }
        return copy(items = reordered)
    }

    companion object {
        /** A blank draft dated [today] (`YYYY-MM-DD`), which is what most new releases want. */
        fun new(today: String): ReleaseNotesDraft = ReleaseNotesDraft(releaseDate = today)

        fun from(notes: AdminReleaseNotes): ReleaseNotesDraft =
            ReleaseNotesDraft(
                version = notes.version,
                items =
                    notes.items.mapIndexed { index, item ->
                        ReleaseNoteItemDraft(
                            id = index,
                            title = item.title,
                            body = item.body.orEmpty(),
                        )
                    },
                platforms = notes.platforms?.map { it.lowercase() }?.toSet() ?: emptySet(),
                published = notes.published,
                releaseDate = notes.releasedAt?.let(::datePart).orEmpty(),
                originalReleasedAt = notes.releasedAt,
                isNew = false,
            )

        /** `2026-12-03T17:04:00+00:00` → `2026-12-03`. */
        fun datePart(timestamp: String): String = timestamp.take(10)
    }
}

data class ReleaseNotesValidation(
    val versionError: String? = null,
    val releaseDateError: String? = null,
    val itemsError: String? = null,
    /** Per-item title errors, keyed by [ReleaseNoteItemDraft.id]. */
    val itemTitleErrors: Map<Int, String> = emptyMap(),
) {
    val isValid: Boolean
        get() =
            versionError == null &&
                releaseDateError == null &&
                itemsError == null &&
                itemTitleErrors.isEmpty()
}

object ReleaseNotesDraftValidator {
    // Matches the app's versionName (e.g. 1.10.6), which the launch check compares exactly.
    private val VERSION_REGEX = Regex("^\\d+(\\.\\d+)*$")
    private val DATE_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])$")

    fun validate(draft: ReleaseNotesDraft): ReleaseNotesValidation =
        ReleaseNotesValidation(
            versionError =
                when {
                    draft.version.isBlank() -> "Version is required"
                    !VERSION_REGEX.matches(draft.version.trim()) ->
                        "Use the app's version name, like 1.10.6"
                    else -> null
                },
            releaseDateError =
                draft.releaseDate
                    .trim()
                    .takeIf { it.isNotEmpty() && !DATE_REGEX.matches(it) }
                    ?.let { "Use YYYY-MM-DD" },
            // A published row with nothing in it would show users an empty sheet; drafts may be
            // saved empty while they're being written.
            itemsError =
                if (draft.published && draft.items.isEmpty()) {
                    "Add at least one item before publishing"
                } else null,
            itemTitleErrors =
                draft.items
                    .filter { it.title.isBlank() }
                    .associate { it.id to "Title is required" },
        )
}

fun ReleaseNotesDraft.toNotes(): AdminReleaseNotes {
    val date = releaseDate.trim()
    val releasedAt =
        when {
            // Unchanged date on an existing row: keep its exact timestamp so same-day releases
            // don't all collapse to midnight and reshuffle in the history.
            originalReleasedAt != null &&
                (date.isEmpty() || date == ReleaseNotesDraft.datePart(originalReleasedAt)) ->
                originalReleasedAt
            date.isEmpty() -> null
            else -> date
        }
    return AdminReleaseNotes(
        version = version.trim(),
        items =
            items.map { item ->
                AdminReleaseNoteItem(
                    title = item.title.trim(),
                    body = item.body.trim().ifBlank { null },
                )
            },
        platforms = platforms.takeIf { it.isNotEmpty() }?.sorted(),
        published = published,
        releasedAt = releasedAt,
    )
}

package com.plusmobileapps.chefmate.admin

import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull

class ReleaseNotesDraftTest {

    private val valid =
        ReleaseNotesDraft(
            version = "1.10.6",
            items = listOf(ReleaseNoteItemDraft(id = 0, title = "Cook Mode")),
        )

    @Test
    fun validDraftPasses() {
        ReleaseNotesDraftValidator.validate(valid).isValid shouldBe true
    }

    @Test
    fun versionMustLookLikeVersionName() {
        ReleaseNotesDraftValidator.validate(valid.copy(version = "")).versionError.shouldNotBeNull()
        ReleaseNotesDraftValidator.validate(valid.copy(version = "v1.10"))
            .versionError
            .shouldNotBeNull()
    }

    @Test
    fun releaseDateMustBeIsoDateWhenPresent() {
        ReleaseNotesDraftValidator.validate(valid.copy(releaseDate = "")).isValid shouldBe true
        ReleaseNotesDraftValidator.validate(valid.copy(releaseDate = "12/03/2026"))
            .releaseDateError
            .shouldNotBeNull()
        ReleaseNotesDraftValidator.validate(valid.copy(releaseDate = "2026-13-01"))
            .releaseDateError
            .shouldNotBeNull()
    }

    @Test
    fun blankItemTitleIsAnError() {
        val draft = valid.copy(items = listOf(ReleaseNoteItemDraft(id = 7, body = "Body only")))
        ReleaseNotesDraftValidator.validate(draft).itemTitleErrors shouldContainKey 7
    }

    @Test
    fun publishingWithNoItemsFailsButDraftsMayBeEmpty() {
        val empty = valid.copy(items = emptyList())
        ReleaseNotesDraftValidator.validate(empty).isValid shouldBe true
        ReleaseNotesDraftValidator.validate(empty.copy(published = true))
            .itemsError
            .shouldNotBeNull()
    }

    @Test
    fun addMoveAndRemoveItems() {
        val draft = valid.addItem().updateItem(1) { it.copy(title = "Second") }.addItem()
        draft.items.map { it.id } shouldBe listOf(0, 1, 2)

        val moved = draft.moveItem(2, -2)
        moved.items.map { it.id } shouldBe listOf(2, 0, 1)
        // Clamped at the ends.
        moved.moveItem(2, -1) shouldBe moved
        moved.moveItem(1, 5) shouldBe moved

        moved.removeItem(0).items.map { it.id } shouldBe listOf(2, 1)
        // New ids never collide with existing ones after a removal.
        moved.removeItem(1).addItem().items.map { it.id } shouldBe listOf(2, 0, 3)
    }

    @Test
    fun roundTripTrimsAndDropsBlankBodies() {
        val notes =
            ReleaseNotesDraft(
                    version = " 1.10.6 ",
                    items =
                        listOf(
                            ReleaseNoteItemDraft(0, " Search ", "  "),
                            ReleaseNoteItemDraft(1, "Cook Mode", " Landscape fix "),
                        ),
                    platforms = setOf("ios", "android"),
                    published = true,
                )
                .toNotes()

        notes.version shouldBe "1.10.6"
        notes.items shouldBe
            listOf(
                AdminReleaseNoteItem("Search", null),
                AdminReleaseNoteItem("Cook Mode", "Landscape fix"),
            )
        notes.platforms shouldBe listOf("android", "ios")
        notes.published shouldBe true
    }

    @Test
    fun noPlatformsMeansEveryPlatform() {
        valid.toNotes().platforms shouldBe null
    }

    @Test
    fun newDraftWithBlankDateLetsDatabaseFillNow() {
        valid.copy(releaseDate = "").toNotes().releasedAt shouldBe null
        valid.copy(releaseDate = "2026-12-03").toNotes().releasedAt shouldBe "2026-12-03"
    }

    @Test
    fun existingRowKeepsExactTimestampWhenDateUntouched() {
        val row =
            AdminReleaseNotes(
                version = "1.10.6",
                items = listOf(AdminReleaseNoteItem("Search")),
                releasedAt = "2026-12-03T17:04:00+00:00",
            )
        val draft = ReleaseNotesDraft.from(row)
        draft.releaseDate shouldBe "2026-12-03"
        draft.isNew shouldBe false

        draft.toNotes() shouldBe row
        draft.copy(releaseDate = "").toNotes().releasedAt shouldBe "2026-12-03T17:04:00+00:00"
        draft.copy(releaseDate = "2026-12-05").toNotes().releasedAt shouldBe "2026-12-05"
    }

    @Test
    fun payloadOmitsMissingBodyAndReleasedAtAndSendsNullPlatforms() {
        val payload =
            AdminReleaseNotes(
                    version = "1.10.6",
                    items = listOf(AdminReleaseNoteItem("Search")),
                    published = true,
                )
                .toPayload()

        payload.containsKey("released_at") shouldBe false
        payload["platforms"] shouldBe JsonNull
        payload["items"].toString() shouldBe """[{"title":"Search"}]"""
    }

    @Test
    fun payloadDecodesBackIntoTheRow() {
        val row =
            AdminReleaseNotes(
                version = "1.10.6",
                items = listOf(AdminReleaseNoteItem("Search", "Faster")),
                platforms = listOf("ios"),
                published = false,
                releasedAt = "2026-12-03",
            )
        Json.decodeFromJsonElement(AdminReleaseNotes.serializer(), row.toPayload()) shouldBe row
    }
}

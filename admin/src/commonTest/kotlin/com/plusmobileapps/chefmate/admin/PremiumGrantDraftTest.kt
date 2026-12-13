@file:OptIn(ExperimentalTime::class)

package com.plusmobileapps.chefmate.admin

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.test.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class PremiumGrantDraftTest {

    private val today = "2026-12-12"

    @Test
    fun blank_user_is_invalid() {
        val validation = PremiumGrantDraft(user = "  ").validate(today)
        validation.userError shouldNotBe null
        validation.isValid shouldBe false
    }

    @Test
    fun user_with_no_expiry_is_valid_and_never_expires() {
        val draft = PremiumGrantDraft(user = "cook@example.com")
        draft.validate(today).isValid shouldBe true
        draft.expiresAt() shouldBe null
    }

    @Test
    fun malformed_expiry_is_invalid() {
        PremiumGrantDraft(user = "u", expiresOn = "12/31/2026")
            .validate(today)
            .expiresOnError shouldNotBe null
        PremiumGrantDraft(user = "u", expiresOn = "2026-13-01")
            .validate(today)
            .expiresOnError shouldNotBe null
    }

    @Test
    fun past_expiry_is_invalid_but_today_is_allowed() {
        PremiumGrantDraft(user = "u", expiresOn = "2026-12-11").validate(today).isValid shouldBe
            false
        PremiumGrantDraft(user = "u", expiresOn = "2026-12-12").validate(today).isValid shouldBe
            true
    }

    @Test
    fun expiry_is_the_end_of_the_chosen_utc_day() {
        PremiumGrantDraft(user = "u", expiresOn = " 2027-01-31 ").expiresAt() shouldBe
            "2027-01-31T23:59:59Z"
    }

    @Test
    fun blank_reason_is_omitted() {
        PremiumGrantDraft(reason = "   ").reasonOrNull() shouldBe null
        PremiumGrantDraft(reason = " beta tester ").reasonOrNull() shouldBe "beta tester"
    }

    @Test
    fun grant_activity_follows_expiry() {
        val now = Instant.parse("2026-12-12T12:00:00Z")
        grant(expiresAt = null).isActive(now) shouldBe true
        grant(expiresAt = "2026-12-12T23:59:59+00:00").isActive(now) shouldBe true
        grant(expiresAt = "2026-12-01T23:59:59+00:00").isActive(now) shouldBe false
        grant(expiresAt = "not a date").isActive(now) shouldBe true
    }

    @Test
    fun anonymous_grantee_is_labelled_by_user_id() {
        grant(expiresAt = null).userLabel shouldBe "uid-1"
        grant(expiresAt = null).copy(userEmail = "cook@example.com").userLabel shouldBe
            "cook@example.com"
    }

    private fun grant(expiresAt: String?) =
        AdminPremiumGrant(
            id = "g1",
            userId = "uid-1",
            expiresAt = expiresAt,
            createdAt = "2026-12-01T00:00:00+00:00",
        )
}

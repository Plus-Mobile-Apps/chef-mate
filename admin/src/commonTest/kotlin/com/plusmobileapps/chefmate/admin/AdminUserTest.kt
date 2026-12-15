package com.plusmobileapps.chefmate.admin

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class AdminUserTest {

    private fun user(
        id: String = "u1",
        email: String? = "cook@example.com",
        premiumActive: Boolean = false,
        premiumExpiresAt: String? = null,
        totalCount: Long = 0,
    ) =
        AdminUser(
            id = id,
            email = email,
            createdAt = "2026-12-01T00:00:00Z",
            premiumActive = premiumActive,
            premiumExpiresAt = premiumExpiresAt,
            totalCount = totalCount,
        )

    @Test
    fun label_is_email_when_present() {
        user().label shouldBe "cook@example.com"
    }

    @Test
    fun label_falls_back_to_uid_for_anonymous_users() {
        user(email = null).label shouldBe "u1"
        user(email = " ").label shouldBe "u1"
    }

    @Test
    fun premium_label_reflects_grant() {
        user().premiumLabel shouldBe null
        user(premiumActive = true).premiumLabel shouldBe "Premium"
        user(premiumActive = true, premiumExpiresAt = "2027-01-31T23:59:59+00:00")
            .premiumLabel shouldBe "Premium until 2027-01-31"
    }

    @Test
    fun page_total_comes_from_rows_and_drives_has_more() {
        val page =
            AdminUserPage.of(listOf(user(id = "a", totalCount = 3), user(id = "b", totalCount = 3)))
        page.total shouldBe 3
        page.hasMore(loaded = 2) shouldBe true
        page.hasMore(loaded = 3) shouldBe false
    }

    @Test
    fun empty_page_has_no_more() {
        val page = AdminUserPage.of(emptyList())
        page.total shouldBe 0
        page.hasMore(loaded = 0) shouldBe false
    }
}

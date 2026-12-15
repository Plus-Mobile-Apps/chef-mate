package com.plusmobileapps.chefmate.admin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An auth user as `admin_list_users()` returns it, with their current premium grant if any. */
@Serializable
data class AdminUser(
    val id: String,
    val email: String? = null,
    @SerialName("is_anonymous") val isAnonymous: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("last_sign_in_at") val lastSignInAt: String? = null,
    /** Whether the user holds a grant in effect right now, by the server's clock. */
    @SerialName("premium_active") val premiumActive: Boolean = false,
    /** The active grant's expiry (ISO-8601); `null` with [premiumActive] means it never expires. */
    @SerialName("premium_expires_at") val premiumExpiresAt: String? = null,
    /** Every user matching the search, not just this page. Repeated on each row. */
    @SerialName("total_count") val totalCount: Long = 0,
) {
    /** Their email, or the bare uid for an anonymous user. */
    val label: String
        get() = email?.takeIf { it.isNotBlank() } ?: id

    val hasEmail: Boolean
        get() = !email.isNullOrBlank()

    /** The premium pill text, or `null` when the user has no active grant. */
    val premiumLabel: String?
        get() =
            when {
                !premiumActive -> null
                premiumExpiresAt == null -> "Premium"
                else -> "Premium until ${premiumExpiresAt.take(10)}"
            }
}

/** One page of [AdminUser]s plus the total number matching the search. */
data class AdminUserPage(val users: List<AdminUser>, val total: Long) {
    /** Whether rows beyond [loaded] remain to be fetched. */
    fun hasMore(loaded: Int): Boolean = loaded < total

    companion object {
        fun of(users: List<AdminUser>): AdminUserPage =
            AdminUserPage(users, users.firstOrNull()?.totalCount ?: 0)
    }
}

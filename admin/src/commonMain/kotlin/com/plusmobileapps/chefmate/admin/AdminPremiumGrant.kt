@file:OptIn(ExperimentalTime::class)

package com.plusmobileapps.chefmate.admin

import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A `premium_grants` row as `admin_list_premium_grants()` returns it: the grant plus the grantee's
 * and granter's emails (anonymous users have none).
 */
@Serializable
data class AdminPremiumGrant(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("user_email") val userEmail: String? = null,
    val entitlement: String = "premium",
    /** ISO-8601 as Postgres returns it; `null` never expires. */
    @SerialName("expires_at") val expiresAt: String? = null,
    val reason: String? = null,
    @SerialName("granted_by_email") val grantedByEmail: String? = null,
    @SerialName("created_at") val createdAt: String,
) {
    /** Who the grant is for: their email, or the bare uid for an anonymous user. */
    val userLabel: String
        get() = userEmail?.takeIf { it.isNotBlank() } ?: userId

    /**
     * Whether the grant is in effect at [now]. The app asks the server, which uses its own clock;
     * this is only for the dashboard's Active / Expired badge. An unparseable timestamp counts as
     * active so a grant is never shown as lapsed when it may not be.
     */
    fun isActive(now: Instant): Boolean {
        val expiry = expiresAt ?: return true
        val instant = runCatching { Instant.parse(expiry) }.getOrNull() ?: return true
        return instant > now
    }
}

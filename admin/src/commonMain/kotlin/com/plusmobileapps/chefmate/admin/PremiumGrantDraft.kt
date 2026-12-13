package com.plusmobileapps.chefmate.admin

/**
 * The "Grant premium" form. Pure, so validation and conversion are unit tested without Compose (see
 * PremiumGrantDraftTest).
 */
data class PremiumGrantDraft(
    /** An email address or a user uuid; resolved server-side by `admin_resolve_user`. */
    val user: String = "",
    /** `YYYY-MM-DD` (UTC), or blank for a grant that never expires. */
    val expiresOn: String = "",
    val reason: String = "",
) {
    data class Validation(val userError: String? = null, val expiresOnError: String? = null) {
        val isValid: Boolean
            get() = userError == null && expiresOnError == null
    }

    /** [today] is `YYYY-MM-DD` (UTC); an expiry date must be today or later. */
    fun validate(today: String): Validation {
        val userError = if (user.isBlank()) "Enter the user's email or user id" else null
        val date = expiresOn.trim()
        val expiresOnError =
            when {
                date.isEmpty() -> null
                !DATE_REGEX.matches(date) -> "Use YYYY-MM-DD, or leave blank for no expiry"
                date < today -> "Expiry date is in the past"
                else -> null
            }
        return Validation(userError = userError, expiresOnError = expiresOnError)
    }

    /**
     * The `expires_at` to store: the end of the chosen UTC day, so "expires on Jan 31" keeps the
     * grant through all of Jan 31. `null` for no expiry.
     */
    fun expiresAt(): String? =
        expiresOn.trim().takeIf { it.isNotEmpty() }?.let { "${it}T23:59:59Z" }

    fun reasonOrNull(): String? = reason.trim().takeIf { it.isNotEmpty() }

    private companion object {
        val DATE_REGEX = Regex("^\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])$")
    }
}

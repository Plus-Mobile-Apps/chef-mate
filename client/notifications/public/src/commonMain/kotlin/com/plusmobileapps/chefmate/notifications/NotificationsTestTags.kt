package com.plusmobileapps.chefmate.notifications

object NotificationsTestTags {
    const val SCREEN = "notifications_screen"
    const val EMPTY = "notifications_empty"
    const val SIGN_IN_BUTTON = "notifications_sign_in_button"
    const val SIGN_UP_BUTTON = "notifications_sign_up_button"

    /** Per-row tags are suffixed with the notification's [AppNotification.key]. */
    const val ACCEPT_PREFIX = "notifications_accept_"
    const val DECLINE_PREFIX = "notifications_decline_"

    const val DEFAULT_LIST_DIALOG = "notifications_default_list_dialog"
    const val DEFAULT_LIST_KEEP = "notifications_default_list_keep"

    /** Suffixed with the grocery list's id. */
    const val DEFAULT_LIST_OPTION_PREFIX = "notifications_default_list_option_"
}

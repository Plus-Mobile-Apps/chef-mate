package com.plusmobileapps.chefmate.subscription

import kotlinx.coroutines.flow.StateFlow

/**
 * Source of truth for whether the user has an active ChefMate Premium subscription.
 *
 * Deliberately read-only: entitlement comes from the store (App Store / Play via RevenueCat) or
 * from a premium grant an admin issued in the admin dashboard (the Supabase `premium_grants`
 * table), never from the app itself — purchases happen in `PremiumRequiredDialog`'s paywall and
 * surface here through the SDK's customer-info updates. See `RevenueCatSubscriptionRepository`,
 * which also honors the Developer Settings override in debug builds.
 */
interface SubscriptionRepository {
    /**
     * `true` while the user is entitled to premium features. Callers should treat this as live — it
     * can flip at any time (purchase, restore, expiry, or a developer toggling the override).
     */
    val isSubscribed: StateFlow<Boolean>

    /**
     * Re-checks server-side entitlement (admin-issued premium grants) for the signed-in user.
     * Called by the root on launch, on every return to the foreground, and when the signed-in user
     * changes. Failures are swallowed: [isSubscribed] keeps its last known value.
     */
    suspend fun refresh() {}
}

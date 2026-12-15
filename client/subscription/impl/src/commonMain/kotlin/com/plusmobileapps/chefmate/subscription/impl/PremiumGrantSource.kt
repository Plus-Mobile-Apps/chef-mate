package com.plusmobileapps.chefmate.subscription.impl

import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest

/**
 * Asks the server whether the signed-in user holds an active admin-issued premium grant (the
 * `premium_grants` table, managed from the admin dashboard).
 */
interface PremiumGrantSource {
    /** Throws on network / server failure so the caller can keep its last known answer. */
    suspend fun hasActiveGrant(): Boolean
}

/**
 * Calls the `has_active_premium_grant()` RPC, which judges expiry by the server clock and reads
 * through the caller's own RLS, so it can only ever see the signed-in user's grants.
 */
@Inject
@ContributesBinding(AppScope::class)
class SupabasePremiumGrantSource(private val client: SupabaseClient) : PremiumGrantSource {
    override suspend fun hasActiveGrant(): Boolean =
        client.postgrest.rpc("has_active_premium_grant").decodeAs<Boolean>()
}

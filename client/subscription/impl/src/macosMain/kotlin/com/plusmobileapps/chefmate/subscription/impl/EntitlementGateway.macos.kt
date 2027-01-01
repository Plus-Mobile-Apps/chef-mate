package com.plusmobileapps.chefmate.subscription.impl

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * purchases-kmp has no macOS artifact, so the store never entitles anyone here. Premium granted by
 * an admin is resolved separately and still applies.
 */
internal actual fun createEntitlementGateway(): EntitlementGateway = NoOpEntitlementGateway

private object NoOpEntitlementGateway : EntitlementGateway {
    override fun entitlementUpdates(): Flow<Boolean> = emptyFlow()

    override suspend fun identify(userId: String): Boolean = false

    override suspend fun reset(): Boolean = false
}

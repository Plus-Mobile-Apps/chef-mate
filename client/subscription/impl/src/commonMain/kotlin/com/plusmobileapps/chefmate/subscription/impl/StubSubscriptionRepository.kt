package com.plusmobileapps.chefmate.subscription.impl

import co.touchlab.kermit.Logger
import com.plusmobileapps.chefmate.auth.data.AuthState
import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.combineStates
import com.plusmobileapps.chefmate.devsettings.DeveloperPreferences
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.mapState
import com.plusmobileapps.chefmate.subscription.SubscriptionRepository
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Entitlement = store subscription **OR** an admin-issued premium grant.
 *
 * The store half is still a stand-in: it comes straight from the Developer Settings override rather
 * than from a billing SDK. The override defaults to `false`, so a build with no one touching
 * Developer Settings and no grant behaves like a free user — the state the gates need to be correct
 * in.
 *
 * The grant half asks the server ([PremiumGrantSource]) on [refresh] and remembers which user the
 * last positive answer was for, persisted in [Settings] so a granted user stays premium offline and
 * across launches. The answer is keyed to that user id so signing out or switching accounts never
 * carries another user's grant over; a failed refresh leaves the last known answer in place.
 *
 * TODO: replace the Developer Settings half with a store-backed entitlement (App Store / Play via a
 *   billing SDK). Keep both the developer override and the grant OR-ed over it.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class StubSubscriptionRepository(
    preferences: DeveloperPreferences,
    private val authenticationRepository: AuthenticationRepository,
    private val grantSource: PremiumGrantSource,
    private val settings: Settings,
) : SubscriptionRepository {

    private val log = Logger.withTag("Subscription")

    /** User id whose last server check found an active grant, or null. */
    private val grantedUserId = MutableStateFlow(settings.getStringOrNull(GRANTED_USER_KEY))

    private val currentUserId: StateFlow<String?> =
        authenticationRepository.state.mapState { (it as? AuthState.Authenticated)?.user?.userId }

    override val isSubscribed: StateFlow<Boolean> =
        combineStates(preferences.isSubscribed, grantedUserId, currentUserId) {
            developerOverride,
            granted,
            current ->
            developerOverride || (current != null && granted == current)
        }

    override suspend fun refresh() {
        val userId = currentUserId.value
        if (userId == null) {
            // No session means no grant can apply; nothing to ask the server.
            return
        }
        try {
            val active = grantSource.hasActiveGrant()
            // The user may have changed while the request was in flight; only record an answer
            // for the user it was asked about.
            if (currentUserId.value != userId) return
            when {
                active -> setGrantedUser(userId)
                grantedUserId.value == userId -> setGrantedUser(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w(e) { "Failed to check premium grants; keeping the last known entitlement." }
        }
    }

    private fun setGrantedUser(userId: String?) {
        grantedUserId.value = userId
        if (userId == null) settings.remove(GRANTED_USER_KEY)
        else settings.putString(GRANTED_USER_KEY, userId)
    }

    private companion object {
        const val GRANTED_USER_KEY = "subscription.premium_grant_user.v1"
    }
}

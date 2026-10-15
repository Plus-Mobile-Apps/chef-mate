package com.plusmobileapps.chefmate.subscription.impl

import co.touchlab.kermit.Logger
import com.plusmobileapps.chefmate.auth.data.AuthState
import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.devsettings.DeveloperPreferences
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.IO
import com.plusmobileapps.chefmate.isDebugBuild
import com.plusmobileapps.chefmate.mapState
import com.plusmobileapps.chefmate.subscription.SubscriptionRepository
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Entitlement = store subscription **OR** an admin-issued premium grant (**OR** the Developer
 * Settings override, in debug builds only).
 *
 * The store half is RevenueCat's `premium` entitlement, kept live by the SDK's customer-info
 * updates and re-resolved whenever the signed-in ChefMate user changes.
 *
 * The grant half asks the server ([PremiumGrantSource]) on [refresh] and remembers which user the
 * last positive answer was for, persisted in [Settings] so a granted user stays premium offline and
 * across launches. The answer is keyed to that user id so signing out or switching accounts never
 * carries another user's grant over; a failed refresh leaves the last known answer in place.
 *
 * In debug builds the Developer Settings override is OR-ed over the real entitlement so QA can
 * reach premium surfaces without a sandbox purchase. Release builds ignore it entirely, so a stale
 * persisted override can never unlock premium for a real user.
 *
 * The primary constructor takes the [EntitlementGateway] so `commonTest` can inject a fake; the
 * [Inject]-annotated secondary constructor is the one Metro uses and builds the platform gateway
 * itself, keeping the gateway internal to this module.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class RevenueCatSubscriptionRepository
internal constructor(
    private val gateway: EntitlementGateway,
    authenticationRepository: AuthenticationRepository,
    preferences: DeveloperPreferences,
    private val grantSource: PremiumGrantSource,
    private val settings: Settings,
    ioContext: CoroutineContext,
    includeDeveloperOverride: Boolean,
) : SubscriptionRepository {

    @Inject
    constructor(
        authenticationRepository: AuthenticationRepository,
        preferences: DeveloperPreferences,
        grantSource: PremiumGrantSource,
        settings: Settings,
        @IO ioContext: CoroutineContext,
    ) : this(
        gateway = createEntitlementGateway(),
        authenticationRepository = authenticationRepository,
        preferences = preferences,
        grantSource = grantSource,
        settings = settings,
        ioContext = ioContext,
        includeDeveloperOverride = isDebugBuild,
    )

    private val scope = CoroutineScope(ioContext + SupervisorJob())

    private val entitled = MutableStateFlow(false)

    private val developerOverride: StateFlow<Boolean> =
        if (includeDeveloperOverride) preferences.isSubscribed else MutableStateFlow(false)

    /** User id whose last server check found an active admin grant, or null. */
    private val grantedUserId = MutableStateFlow(settings.getStringOrNull(GRANTED_USER_KEY))

    private val currentUserId: StateFlow<String?> =
        authenticationRepository.state.mapState { (it as? AuthState.Authenticated)?.user?.userId }

    override val isSubscribed: StateFlow<Boolean> =
        combine(entitled, developerOverride, grantedUserId, currentUserId) {
                store,
                override,
                granted,
                current ->
                entitlementOf(store, override, granted, current)
            }
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                entitlementOf(
                    entitled.value,
                    developerOverride.value,
                    grantedUserId.value,
                    currentUserId.value,
                ),
            )

    init {
        scope.launch { gateway.entitlementUpdates().collect { entitled.value = it } }
        scope.launch { currentUserId.distinctUntilChanged().collect { userId -> syncIdentity(userId) } }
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
            Logger.w(e) { "Failed to check premium grants; keeping the last known entitlement." }
        }
    }

    private fun setGrantedUser(userId: String?) {
        grantedUserId.value = userId
        if (userId == null) settings.remove(GRANTED_USER_KEY)
        else settings.putString(GRANTED_USER_KEY, userId)
    }

    private fun entitlementOf(
        store: Boolean,
        override: Boolean,
        granted: String?,
        current: String?,
    ): Boolean = store || override || (current != null && granted == current)

    private suspend fun syncIdentity(userId: String?) {
        try {
            entitled.value = if (userId != null) gateway.identify(userId) else gateway.reset()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or a store hiccup: keep the last known entitlement rather than locking a
            // paying user out. The SDK pushes a fresh value through entitlementUpdates() once it
            // can reach RevenueCat again.
            Logger.w(e) { "Failed to sync RevenueCat identity" }
        }
    }

    private companion object {
        const val GRANTED_USER_KEY = "subscription.premium_grant_user.v1"
    }
}

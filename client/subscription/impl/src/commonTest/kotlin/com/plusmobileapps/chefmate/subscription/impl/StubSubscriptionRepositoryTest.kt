package com.plusmobileapps.chefmate.subscription.impl

import com.plusmobileapps.chefmate.Environment
import com.plusmobileapps.chefmate.auth.data.AuthState
import com.plusmobileapps.chefmate.auth.data.testing.FakeAuthenticationRepository
import com.plusmobileapps.chefmate.devsettings.DeveloperPreferences
import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest

class StubSubscriptionRepositoryTest {

    private val preferences = FakeDeveloperPreferences()
    private val auth = FakeAuthenticationRepository()
    private val grants = FakePremiumGrantSource()
    private val settings = MapSettings()

    private fun repository() =
        StubSubscriptionRepository(
            preferences = preferences,
            authenticationRepository = auth,
            grantSource = grants,
            settings = settings,
        )

    @Test
    fun Given_no_override_and_no_grant_Then_not_subscribed() = runTest {
        auth.setAuthenticated()
        val repo = repository()
        repo.refresh()
        repo.isSubscribed.value shouldBe false
    }

    @Test
    fun Given_developer_override_Then_subscribed_without_a_grant() {
        preferences.setSubscribed(true)
        repository().isSubscribed.value shouldBe true
    }

    @Test
    fun Given_active_grant_When_refreshed_Then_subscribed() = runTest {
        auth.setAuthenticated()
        grants.active = true
        val repo = repository()
        repo.isSubscribed.value shouldBe false

        repo.refresh()

        repo.isSubscribed.value shouldBe true
    }

    @Test
    fun Given_grant_revoked_When_refreshed_Then_no_longer_subscribed() = runTest {
        auth.setAuthenticated()
        grants.active = true
        val repo = repository()
        repo.refresh()

        grants.active = false
        repo.refresh()

        repo.isSubscribed.value shouldBe false
    }

    @Test
    fun Given_granted_user_When_refresh_fails_Then_keeps_last_known_entitlement() = runTest {
        auth.setAuthenticated()
        grants.active = true
        val repo = repository()
        repo.refresh()

        grants.error = IllegalStateException("offline")
        repo.refresh()

        repo.isSubscribed.value shouldBe true
    }

    @Test
    fun Given_granted_user_When_app_relaunches_Then_subscribed_before_refresh() = runTest {
        auth.setAuthenticated()
        grants.active = true
        repository().refresh()

        // A fresh instance over the same persisted settings, as on the next launch offline.
        grants.error = IllegalStateException("offline")
        repository().isSubscribed.value shouldBe true
    }

    @Test
    fun Given_granted_user_When_signed_out_Then_not_subscribed() = runTest {
        auth.setAuthenticated()
        grants.active = true
        val repo = repository()
        repo.refresh()

        auth.setState(AuthState.Unauthenticated)

        repo.isSubscribed.value shouldBe false
    }

    @Test
    fun Given_granted_user_When_another_user_signs_in_Then_grant_does_not_carry_over() = runTest {
        auth.setAuthenticated()
        grants.active = true
        val repo = repository()
        repo.refresh()

        auth.setAnonymous(userId = "someone-else")

        repo.isSubscribed.value shouldBe false
    }

    @Test
    fun Given_signed_out_When_refreshed_Then_server_is_not_asked() = runTest {
        repository().refresh()
        grants.calls shouldBe 0
    }
}

private class FakePremiumGrantSource : PremiumGrantSource {
    var active = false
    var error: Throwable? = null
    var calls = 0
        private set

    override suspend fun hasActiveGrant(): Boolean {
        calls++
        error?.let { throw it }
        return active
    }
}

private class FakeDeveloperPreferences : DeveloperPreferences {
    override val environment: StateFlow<Environment> = MutableStateFlow(Environment.PROD)
    override val selectedUserIndex: StateFlow<Int?> = MutableStateFlow(null)
    private val subscribed = MutableStateFlow(false)
    override val isSubscribed: StateFlow<Boolean> = subscribed

    override fun setEnvironment(environment: Environment) = Unit

    override fun setSelectedUserIndex(index: Int?) = Unit

    override fun setSubscribed(subscribed: Boolean) {
        this.subscribed.value = subscribed
    }
}

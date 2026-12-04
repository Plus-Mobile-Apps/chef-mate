package com.plusmobileapps.chefmate.devsettings.impl

import androidx.compose.material3.SnackbarDuration
import chefmate.client.developer_settings.public.generated.resources.Res
import chefmate.client.developer_settings.public.generated.resources.dev_whats_new_failed
import chefmate.client.developer_settings.public.generated.resources.dev_whats_new_no_notes
import com.plusmobileapps.chefmate.Environment
import com.plusmobileapps.chefmate.ViewModel
import com.plusmobileapps.chefmate.auth.data.AuthState
import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.auth.usecase.SignOutUseCase
import com.plusmobileapps.chefmate.devsettings.DeveloperPreferences
import com.plusmobileapps.chefmate.devsettings.DeveloperSettingsBloc
import com.plusmobileapps.chefmate.devsettings.TestUser
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.releasenotes.WhatsNewCheckResult
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.text.PhraseModel
import com.plusmobileapps.chefmate.toast.ToastService
import dev.zacsweers.metro.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
class DeveloperSettingsViewModel(
    @Main mainContext: CoroutineContext,
    private val preferences: DeveloperPreferences,
    private val testUserProvider: TestUserProvider,
    private val authenticationRepository: AuthenticationRepository,
    private val signOutUseCase: SignOutUseCase,
    private val fakeRecipeSeeder: FakeRecipeSeeder,
    private val coachMarkController: CoachMarkController,
    private val whatsNewService: WhatsNewService,
    private val toastService: ToastService,
) : ViewModel(mainContext) {

    private val _state =
        MutableStateFlow(
            DeveloperSettingsBloc.Model(availableUsers = testUserProvider.users.toImmutableList()),
        )
    val state: StateFlow<DeveloperSettingsBloc.Model> = _state.asStateFlow()

    init {
        combine(
                preferences.environment,
                preferences.selectedUserIndex,
                authenticationRepository.state,
            ) { env, userIndex, authState ->
                Triple(env, userIndex, authState)
            }
            .onEach { (env, userIndex, authState) ->
                _state.update {
                    it.copy(
                        currentEnvironment = env,
                        selectedUserIndex = userIndex,
                        currentUserEmail = (authState as? AuthState.Authenticated)?.user?.userEmail,
                        isAuthenticated = authState is AuthState.Authenticated,
                    )
                }
            }
            .launchIn(scope)

        preferences.isSubscribed
            .onEach { subscribed -> _state.update { it.copy(isSubscribed = subscribed) } }
            .launchIn(scope)
    }

    /**
     * Flip the fake entitlement. Nothing else to do — every premium gate observes the preference
     * through the subscription repository, so the whole app reacts on the next emission.
     */
    fun setSubscribed(subscribed: Boolean) {
        preferences.setSubscribed(subscribed)
    }

    fun showEnvironmentPicker() {
        _state.update { it.copy(showEnvironmentPicker = true) }
    }

    fun dismissEnvironmentPicker() {
        _state.update { it.copy(showEnvironmentPicker = false) }
    }

    fun showUserPicker() {
        _state.update { it.copy(showUserPicker = true) }
    }

    fun dismissUserPicker() {
        _state.update { it.copy(showUserPicker = false) }
    }

    fun dismissRestartPrompt() {
        _state.update { it.copy(showRestartPrompt = false) }
    }

    fun dismissSignInError() {
        _state.update { it.copy(signInError = null) }
    }

    fun changeEnvironment(environment: Environment) {
        _state.update { it.copy(showEnvironmentPicker = false) }
        if (environment == _state.value.currentEnvironment) return
        scope.launch {
            preferences.setEnvironment(environment)
            preferences.setSelectedUserIndex(null)
            signOutUseCase()
            if (environment == Environment.FAKE) {
                fakeRecipeSeeder.seed()
            }
            _state.update { it.copy(showRestartPrompt = true) }
        }
    }

    fun signInAsTestUser(user: TestUser) {
        _state.update { it.copy(showUserPicker = false, signInError = null) }
        scope.launch {
            authenticationRepository.signOut()
            val result =
                authenticationRepository.signInWithEmailAndPassword(user.email, user.password)
            if (result.isSuccess) {
                preferences.setSelectedUserIndex(user.index)
            } else {
                val message =
                    result.exceptionOrNull()?.message?.takeIf(String::isNotBlank).orEmpty()
                _state.update { it.copy(signInError = message) }
            }
        }
    }

    fun signOutTestUser() {
        scope.launch {
            preferences.setSelectedUserIndex(null)
            signOutUseCase()
        }
    }

    /** Forget every coach mark so they show again on the next visit to their screens. */
    fun clearCoachMarks() {
        coachMarkController.clearAllSeen()
        _state.update { it.copy(showCoachMarksResetConfirmation = true) }
    }

    fun dismissCoachMarksResetConfirmation() {
        _state.update { it.copy(showCoachMarksResetConfirmation = false) }
    }

    /** Re-run the What's New check as if this version had never been seen. */
    fun resetWhatsNew() {
        scope.launch {
            val message =
                when (val result = whatsNewService.resetAndCheck()) {
                    // The sheet itself is the confirmation.
                    WhatsNewCheckResult.Shown -> return@launch
                    is WhatsNewCheckResult.NoNotes ->
                        PhraseModel(
                            Res.string.dev_whats_new_no_notes,
                            "version" to FixedString(result.version),
                        )
                    is WhatsNewCheckResult.Failed ->
                        PhraseModel(
                            Res.string.dev_whats_new_failed,
                            "error" to FixedString(result.message),
                        )
                }
            toastService.show(message = message, duration = SnackbarDuration.Long)
        }
    }
}

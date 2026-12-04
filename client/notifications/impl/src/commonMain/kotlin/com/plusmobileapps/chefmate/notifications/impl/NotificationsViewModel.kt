package com.plusmobileapps.chefmate.notifications.impl

import chefmate.client.notifications.public.generated.resources.Res
import chefmate.client.notifications.public.generated.resources.notifications_accept_error
import chefmate.client.notifications.public.generated.resources.notifications_decline_error
import com.plusmobileapps.chefmate.ViewModel
import com.plusmobileapps.chefmate.auth.data.AuthState
import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.grocery.data.GroceryListModel
import com.plusmobileapps.chefmate.grocery.data.GroceryListSelectionRepository
import com.plusmobileapps.chefmate.grocery.data.GroceryRepository
import com.plusmobileapps.chefmate.grocery.data.resolveSelectedGroceryList
import com.plusmobileapps.chefmate.notifications.NotificationsBloc.DefaultListOption
import com.plusmobileapps.chefmate.notifications.NotificationsBloc.DefaultListPrompt
import com.plusmobileapps.chefmate.notifications.NotificationsBloc.Model
import com.plusmobileapps.chefmate.notifications.data.AppNotification
import com.plusmobileapps.chefmate.notifications.data.NotificationsRepository
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.toast.ToastService
import dev.zacsweers.metro.Inject
import kotlin.coroutines.CoroutineContext
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
class NotificationsViewModel(
    @Main mainContext: CoroutineContext,
    private val repository: NotificationsRepository,
    authenticationRepository: AuthenticationRepository,
    private val toastService: ToastService,
    private val groceryRepository: GroceryRepository,
    private val groceryListSelection: GroceryListSelectionRepository,
) : ViewModel(mainContext) {

    private val processing = MutableStateFlow(persistentSetOf<String>())
    private val defaultListPrompt = MutableStateFlow<DefaultListPrompt?>(null)

    val state: StateFlow<Model> =
        combine(
                repository.notifications,
                authenticationRepository.state,
                processing,
                defaultListPrompt,
            ) { notifications, authState, inFlight, prompt ->
                Model(
                    notifications = notifications.toImmutableList(),
                    isLoading = false,
                    isSignedIn =
                        (authState as? AuthState.Authenticated)?.user?.isAnonymous == false,
                    processing = inFlight,
                    defaultListPrompt = prompt,
                )
            }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), Model())

    init {
        // Recipe-book invites are one-shot; kick a fetch each time the screen is entered so the
        // list is current even if it went stale since the badge last refreshed.
        repository.refresh()
    }

    fun accept(notification: AppNotification) {
        act(notification, Res.string.notifications_accept_error) {
            repository.accept(it)
            if (it is AppNotification.FamilyInvite) offerDefaultList(it)
        }
    }

    fun onDefaultListSelected(listId: Long) {
        groceryListSelection.select(listId)
        defaultListPrompt.value = null
    }

    fun onDefaultListPromptDismissed() {
        defaultListPrompt.value = null
    }

    /**
     * After joining a family, pull its shared lists and — if it has any — ask which list should be
     * the default. Best effort: the invite is already accepted, so a failed sync just means no
     * prompt rather than an error.
     */
    private suspend fun offerDefaultList(invite: AppNotification.FamilyInvite) {
        val lists =
            runCatching {
                groceryRepository.syncAllUnsynced()
                groceryRepository.getGroceryLists().first()
            }
                .getOrNull() ?: return
        val familyLists = lists.filter { it.belongsTo(invite) }
        if (familyLists.isEmpty()) return
        val otherLists = lists.filterNot { it.belongsTo(invite) }
        defaultListPrompt.value =
            DefaultListPrompt(
                familyName = invite.familyName,
                options =
                    (familyLists + otherLists)
                        .map {
                            DefaultListOption(
                                id = it.id,
                                name = it.name,
                                familyName = it.familyName,
                            )
                        }
                        .toImmutableList(),
                currentListId =
                    resolveSelectedGroceryList(lists, groceryListSelection.lastSelectedListId)?.id,
            )
    }

    private fun GroceryListModel.belongsTo(invite: AppNotification.FamilyInvite): Boolean =
        if (invite.familyId != null) familyId == invite.familyId
        else isFamily && familyName == invite.familyName

    fun decline(notification: AppNotification) {
        act(notification, Res.string.notifications_decline_error) { repository.decline(it) }
    }

    private fun act(
        notification: AppNotification,
        errorMessage: org.jetbrains.compose.resources.StringResource,
        action: suspend (AppNotification) -> Unit,
    ) {
        if (notification.key in processing.value) return
        processing.update { it.add(notification.key) }
        scope.launch {
            runCatching { action(notification) }
                .onFailure { toastService.show(errorMessage.asTextData()) }
            processing.update { it.remove(notification.key) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}

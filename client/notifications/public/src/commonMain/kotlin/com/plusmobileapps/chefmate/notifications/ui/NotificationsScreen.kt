package com.plusmobileapps.chefmate.notifications.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chefmate.client.notifications.public.generated.resources.Res
import chefmate.client.notifications.public.generated.resources.notifications_accept
import chefmate.client.notifications.public.generated.resources.notifications_decline
import chefmate.client.notifications.public.generated.resources.notifications_default_list_family_label
import chefmate.client.notifications.public.generated.resources.notifications_default_list_keep
import chefmate.client.notifications.public.generated.resources.notifications_default_list_message
import chefmate.client.notifications.public.generated.resources.notifications_default_list_title
import chefmate.client.notifications.public.generated.resources.notifications_empty_message
import chefmate.client.notifications.public.generated.resources.notifications_empty_title
import chefmate.client.notifications.public.generated.resources.notifications_signed_out
import chefmate.client.notifications.public.generated.resources.notifications_signed_out_title
import chefmate.client.notifications.public.generated.resources.notifications_title
import com.plusmobileapps.chefmate.notifications.NotificationsBloc
import com.plusmobileapps.chefmate.notifications.NotificationsTestTags
import com.plusmobileapps.chefmate.notifications.data.AppNotification
import com.plusmobileapps.chefmate.notifications.notificationMessage
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.text.PhraseModel
import com.plusmobileapps.chefmate.text.TextData
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusButtonVariant
import com.plusmobileapps.chefmate.ui.components.PlusDialogScaffold
import com.plusmobileapps.chefmate.ui.components.PlusHeaderContainer
import com.plusmobileapps.chefmate.ui.components.PlusHeaderData
import com.plusmobileapps.chefmate.ui.components.PlusLoadingIndicator
import com.plusmobileapps.chefmate.ui.components.SignedOutPrompt
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme

@Composable
fun NotificationsScreen(bloc: NotificationsBloc, modifier: Modifier = Modifier) {
    val state by bloc.state.collectAsState()

    PlusHeaderContainer(
        modifier = modifier.testTag(NotificationsTestTags.SCREEN),
        data =
            PlusHeaderData.Child(
                title = Res.string.notifications_title.asTextData(),
                onBackClick = bloc::onBack,
            ),
        contentPadding = PaddingValues(ChefMateTheme.dimens.paddingNormal),
    ) {
        when {
            state.isLoading -> Unit
            !state.isSignedIn ->
                SignedOutPrompt(
                    title = Res.string.notifications_signed_out_title.asTextData(),
                    message = Res.string.notifications_signed_out.asTextData(),
                    onSignInClick = bloc::onSignInClicked,
                    onSignUpClick = bloc::onSignUpClicked,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier.fillMaxWidth().padding(top = ChefMateTheme.dimens.paddingLarge),
                    signInButtonModifier = Modifier.testTag(NotificationsTestTags.SIGN_IN_BUTTON),
                    signUpButtonModifier = Modifier.testTag(NotificationsTestTags.SIGN_UP_BUTTON),
                )
            state.notifications.isEmpty() ->
                EmptyState(
                    title = Res.string.notifications_empty_title.asTextData(),
                    message = Res.string.notifications_empty_message.asTextData(),
                )
            else ->
                state.notifications.forEach { notification ->
                    NotificationCard(
                        notification = notification,
                        isProcessing = notification.key in state.processing,
                        onAccept = { bloc.onAccept(notification) },
                        onDecline = { bloc.onDecline(notification) },
                    )
                }
        }
    }

    state.defaultListPrompt?.let { prompt ->
        DefaultListDialog(
            prompt = prompt,
            onListSelected = bloc::onDefaultListSelected,
            onDismiss = bloc::onDefaultListPromptDismissed,
        )
    }
}

/**
 * Asked right after joining a family: which list should be the default (current) grocery list.
 * Tapping a row makes it the default straight away; "Not now" keeps the current one.
 */
@Composable
fun DefaultListDialog(
    prompt: NotificationsBloc.DefaultListPrompt,
    onListSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    PlusDialogScaffold(
        modifier = Modifier.testTag(NotificationsTestTags.DEFAULT_LIST_DIALOG),
        onDismissRequest = onDismiss,
        header = { Text(Res.string.notifications_default_list_title.asTextData().localized()) },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall)) {
                Text(
                    text =
                        PhraseModel(
                                Res.string.notifications_default_list_message,
                                "family" to FixedString(prompt.familyName),
                            )
                            .localized(),
                    style = ChefMateTheme.typography.bodyMedium,
                )
                prompt.options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier.fillMaxWidth()
                                .clickable { onListSelected(option.id) }
                                .testTag(
                                    NotificationsTestTags.DEFAULT_LIST_OPTION_PREFIX + option.id,
                                ),
                    ) {
                        RadioButton(
                            selected = option.id == prompt.currentListId,
                            onClick = { onListSelected(option.id) },
                        )
                        Column {
                            Text(text = option.name, style = ChefMateTheme.typography.bodyLarge)
                            option.familyName?.let { family ->
                                Text(
                                    text =
                                        PhraseModel(
                                                Res.string.notifications_default_list_family_label,
                                                "family" to FixedString(family),
                                            )
                                            .localized(),
                                    style = ChefMateTheme.typography.bodySmall,
                                    color = ChefMateTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        footer = {
            PlusButton(
                text = Res.string.notifications_default_list_keep.asTextData(),
                variant = PlusButtonVariant.SECONDARY,
                modifier = Modifier.testTag(NotificationsTestTags.DEFAULT_LIST_KEEP),
                onClick = onDismiss,
            )
        },
    )
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    isProcessing: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = ChefMateTheme.dimens.paddingNormal),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        Column(modifier = Modifier.padding(ChefMateTheme.dimens.paddingNormal)) {
            Text(
                text = notificationMessage(notification).localized(),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (isProcessing) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(top = ChefMateTheme.dimens.paddingNormal),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PlusLoadingIndicator(modifier = Modifier.width(24.dp))
                }
            } else {
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(top = ChefMateTheme.dimens.paddingNormal),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlusButton(
                        text = Res.string.notifications_decline.asTextData(),
                        variant = PlusButtonVariant.SECONDARY,
                        modifier =
                            Modifier.testTag(
                                NotificationsTestTags.DECLINE_PREFIX + notification.key,
                            ),
                        onClick = onDecline,
                    )
                    Spacer(modifier = Modifier.width(ChefMateTheme.dimens.paddingNormal))
                    PlusButton(
                        text = Res.string.notifications_accept.asTextData(),
                        modifier =
                            Modifier.testTag(
                                NotificationsTestTags.ACCEPT_PREFIX + notification.key,
                            ),
                        onClick = onAccept,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(message: TextData, title: TextData? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = ChefMateTheme.dimens.paddingLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall),
    ) {
        title?.let {
            Text(
                text = it.localized(),
                style = ChefMateTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = message.localized(),
            style = ChefMateTheme.typography.bodyMedium,
            color = ChefMateTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(NotificationsTestTags.EMPTY),
        )
    }
}

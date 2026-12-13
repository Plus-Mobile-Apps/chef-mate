@file:OptIn(ExperimentalTime::class)

package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.launch

/**
 * Issues and revokes admin ChefMate Premium grants. A grant unlocks every premium feature in the
 * app (AI chat, scan from photo, …) for one user, alongside any store subscription; the app picks
 * changes up the next time it returns to the foreground.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumGrantsScreen(repo: PremiumGrantsAdminRepository, onSignOut: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    var grants by remember { mutableStateOf<List<AdminPremiumGrant>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf(PremiumGrantDraft()) }
    var showValidation by remember { mutableStateOf(false) }
    var granting by remember { mutableStateOf(false) }
    var pendingRevoke by remember { mutableStateOf<AdminPremiumGrant?>(null) }

    suspend fun reload() {
        loading = true
        error = null
        runCatching { repo.list() }
            .onSuccess { grants = it }
            .onFailure { error = it.message ?: "Failed to load premium grants" }
        loading = false
    }

    LaunchedEffect(Unit) { reload() }

    fun today(): String = Clock.System.now().toString().take(10)

    fun grant() {
        showValidation = true
        if (!draft.validate(today()).isValid) return
        val submitted = draft
        scope.launch {
            granting = true
            error = null
            runCatching {
                val userId =
                    repo.resolveUser(submitted.user.trim())
                        ?: error("No user found for “${submitted.user.trim()}”")
                repo.create(
                    userId = userId,
                    expiresAt = submitted.expiresAt(),
                    reason = submitted.reasonOrNull(),
                )
            }
                .onSuccess {
                    draft = PremiumGrantDraft()
                    showValidation = false
                    reload()
                }
                .onFailure { error = it.message ?: "Grant failed" }
            granting = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                title = { Text("Premium grants") },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
                        modifier = Modifier.padding(end = AdminDimens.paddingSmall),
                    ) {
                        AdminIconButton(
                            Icons.Filled.Refresh,
                            "Refresh",
                            onClick = { scope.launch { reload() } },
                        )
                        AdminIconButton(
                            Icons.AutoMirrored.Filled.Logout,
                            "Sign out",
                            onClick = { scope.launch { onSignOut() } },
                        )
                    }
                },
            )
        },
    ) { padding ->
        CenteredContent(maxWidth = 840.dp, modifier = Modifier.padding(padding)) {
            val now = Clock.System.now()
            LazyColumn(
                contentPadding =
                    PaddingValues(
                        start = AdminDimens.paddingNormal,
                        end = AdminDimens.paddingNormal,
                        bottom = AdminDimens.paddingLarge,
                    ),
                verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
            ) {
                item(key = "form") {
                    GrantForm(
                        draft = draft,
                        validation =
                            if (showValidation) draft.validate(today())
                            else PremiumGrantDraft.Validation(),
                        granting = granting,
                        onChange = { draft = it },
                        onGrant = ::grant,
                    )
                }
                error?.let { message ->
                    item(key = "error") {
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
                item(key = "header") {
                    SectionLabel(
                        if (loading) "Grants" else "Grants  ${grants.size}",
                        Modifier.padding(top = AdminDimens.paddingNormal),
                    )
                }
                when {
                    loading ->
                        item(key = "loading") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                AdminLoadingIndicator()
                            }
                        }
                    grants.isEmpty() ->
                        item(key = "empty") { EmptyMessage("No premium grants yet.") }
                    else ->
                        items(grants, key = { it.id }) { grant ->
                            GrantRow(
                                grant = grant,
                                active = grant.isActive(now),
                                onRevoke = { pendingRevoke = grant },
                            )
                        }
                }
            }
        }
    }

    pendingRevoke?.let { grant ->
        AlertDialog(
            onDismissRequest = { pendingRevoke = null },
            title = { Text("Revoke premium for ${grant.userLabel}?") },
            text = {
                Text(
                    "This deletes the grant. They lose premium the next time the app checks " +
                        "(on its next return to the foreground) unless they also have a store " +
                        "subscription.",
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal)) {
                    AdminButton(
                        text = "Cancel",
                        variant = AdminButtonVariant.SECONDARY,
                        onClick = { pendingRevoke = null },
                    )
                    AdminButton(
                        text = "Revoke",
                        variant = AdminButtonVariant.DESTRUCTIVE,
                        onClick = {
                            val id = grant.id
                            pendingRevoke = null
                            scope.launch {
                                runCatching { repo.revoke(id) }
                                    .onSuccess { reload() }
                                    .onFailure { error = it.message ?: "Revoke failed" }
                            }
                        },
                    )
                }
            },
        )
    }
}

@Composable
private fun GrantForm(
    draft: PremiumGrantDraft,
    validation: PremiumGrantDraft.Validation,
    granting: Boolean,
    onChange: (PremiumGrantDraft) -> Unit,
    onGrant: () -> Unit,
) {
    AdminOutlinedSection(title = "Grant premium") {
        OutlinedTextField(
            value = draft.user,
            onValueChange = { onChange(draft.copy(user = it)) },
            label = { Text("User email or user id") },
            singleLine = true,
            shape = PillShape,
            isError = validation.userError != null,
            supportingText = {
                Text(
                    validation.userError
                        ?: "Anonymous users have no email: use the user id from Developer " +
                            "Settings or the Supabase console.",
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.expiresOn,
            onValueChange = { onChange(draft.copy(expiresOn = it)) },
            label = { Text("Expires on (UTC)") },
            placeholder = { Text("YYYY-MM-DD") },
            singleLine = true,
            shape = PillShape,
            isError = validation.expiresOnError != null,
            supportingText = {
                Text(validation.expiresOnError ?: "Leave blank for a grant that never expires.")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.reason,
            onValueChange = { onChange(draft.copy(reason = it)) },
            label = { Text("Reason (optional)") },
            placeholder = { Text("Beta tester, support case, …") },
            singleLine = true,
            shape = PillShape,
            modifier = Modifier.fillMaxWidth(),
        )
        AdminButton(text = "Grant premium", onClick = onGrant, isLoading = granting)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrantRow(grant: AdminPremiumGrant, active: Boolean, onRevoke: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    start = AdminDimens.paddingNormal,
                    end = AdminDimens.paddingExtraSmall,
                    top = AdminDimens.paddingSmall,
                    bottom = AdminDimens.paddingSmall,
                ),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
        ) {
            Text(
                grant.userLabel,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = if (grant.userEmail.isNullOrBlank()) FontFamily.Monospace else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            grant.reason
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (active) {
                    Pill("Active", colors.primary, colors.onPrimary)
                } else {
                    Pill("Expired", colors.surfaceContainerHighest, colors.onSurfaceVariant)
                }
                Pill(
                    grant.expiresAt?.let { "Expires ${it.take(10)}" } ?: "No expiry",
                )
                Pill("Granted ${grant.createdAt.take(10)}")
                grant.grantedByEmail?.let { Pill("by $it") }
            }
        }
        AdminPlainIconButton(
            icon = Icons.Outlined.PersonRemove,
            label = "Revoke",
            onClick = onRevoke,
            tint = colors.error,
        )
    }
}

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 50
private const val SEARCH_DEBOUNCE_MS = 300L

/**
 * Every auth user, newest first, searchable by email or uid, with a "Grant premium" action on each
 * row that has no active grant. Grants are issued through [grantsRepo], the same path as the
 * Premium section's form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsersScreen(
    repo: UsersAdminRepository,
    grantsRepo: PremiumGrantsAdminRepository,
    onViewRecipes: (AdminUser) -> Unit,
    onSignOut: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<AdminUser>>(emptyList()) }
    var total by remember { mutableStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var granting by remember { mutableStateOf<AdminUser?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    // Reloads the first page whenever the search changes (debounced) or Refresh is pressed.
    LaunchedEffect(query, reloadKey) {
        if (reloadKey == 0 || query.isNotEmpty()) delay(SEARCH_DEBOUNCE_MS)
        loading = true
        error = null
        runCatching { repo.list(query, PAGE_SIZE, 0) }
            .onSuccess {
                users = it.users
                total = it.total
            }
            .onFailure { error = it.message ?: "Failed to load users" }
        loading = false
    }

    fun loadMore() {
        val search = query
        val offset = users.size
        scope.launch {
            loadingMore = true
            runCatching { repo.list(search, PAGE_SIZE, offset) }
                .onSuccess { page ->
                    if (search == query) {
                        val seen = users.mapTo(HashSet()) { it.id }
                        users = users + page.users.filter { it.id !in seen }
                        total = page.total
                    }
                }
                .onFailure { error = it.message ?: "Failed to load more users" }
            loadingMore = false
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
                title = { Text("Users") },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
                        modifier = Modifier.padding(end = AdminDimens.paddingSmall),
                    ) {
                        AdminIconButton(
                            Icons.Filled.Refresh,
                            "Refresh",
                            onClick = { reloadKey++ },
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
            LazyColumn(
                contentPadding =
                    PaddingValues(
                        start = AdminDimens.paddingNormal,
                        end = AdminDimens.paddingNormal,
                        bottom = AdminDimens.paddingLarge,
                    ),
                verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
            ) {
                item(key = "search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search by email or user id") },
                        singleLine = true,
                        shape = PillShape,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon =
                            if (query.isNotEmpty()) {
                                {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Clear search",
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                error?.let { message ->
                    item(key = "error") {
                        Text(message, color = MaterialTheme.colorScheme.error)
                    }
                }
                item(key = "header") {
                    SectionLabel(
                        if (loading) "Users" else "Users  $total",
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
                    users.isEmpty() ->
                        item(key = "empty") {
                            EmptyMessage(
                                if (query.isBlank()) "No users yet."
                                else "No users match “${query.trim()}”.",
                            )
                        }
                    else -> {
                        items(users, key = { it.id }) { user ->
                            UserRow(
                                user = user,
                                onGrant = { granting = user },
                                onViewRecipes = { onViewRecipes(user) },
                            )
                        }
                        if (AdminUserPage(users, total).hasMore(users.size)) {
                            item(key = "more") {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    AdminButton(
                                        text = "Load more",
                                        variant = AdminButtonVariant.SECONDARY,
                                        isLoading = loadingMore,
                                        onClick = ::loadMore,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    granting?.let { user ->
        GrantPremiumDialog(
            user = user,
            onDismiss = { granting = null },
            onGrant = { draft ->
                grantsRepo.create(
                    userId = user.id,
                    expiresAt = draft.expiresAt(),
                    reason = draft.reasonOrNull(),
                )
                // Reflect the grant in place so paging and scroll position survive.
                users = users.map {
                    if (it.id == user.id) {
                        it.copy(premiumActive = true, premiumExpiresAt = draft.expiresAt())
                    } else {
                        it
                    }
                }
                granting = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserRow(user: AdminUser, onGrant: () -> Unit, onViewRecipes: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    start = AdminDimens.paddingNormal,
                    top = AdminDimens.paddingSmall,
                    bottom = AdminDimens.paddingSmall,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal),
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
        ) {
            Text(
                user.label,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = if (user.hasEmail) null else FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.hasEmail) {
                Text(
                    user.id,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                user.premiumLabel?.let { Pill(it, colors.primary, colors.onPrimary) }
                if (user.isAnonymous) {
                    Pill("Anonymous", colors.surfaceContainerHighest, colors.onSurfaceVariant)
                }
                Pill("Joined ${user.createdAt.take(10)}")
                user.lastSignInAt?.let { Pill("Last sign-in ${it.take(10)}") }
            }
        }
        CopyUserIdButton(user.id)
        AdminButton(
            text = "Recipes",
            variant = AdminButtonVariant.SECONDARY,
            onClick = onViewRecipes,
        )
        if (!user.premiumActive) {
            AdminButton(
                text = "Grant premium",
                variant = AdminButtonVariant.SECONDARY,
                onClick = onGrant,
            )
        }
    }
}

/** Expiry + reason for a grant to an already-chosen [user]. */
@Composable
private fun GrantPremiumDialog(
    user: AdminUser,
    onDismiss: () -> Unit,
    onGrant: suspend (PremiumGrantDraft) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var draft by remember(user.id) { mutableStateOf(PremiumGrantDraft(user = user.id)) }
    var showValidation by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun today(): String = Clock.System.now().toString().take(10)

    val validation = if (showValidation) draft.validate(today()) else PremiumGrantDraft.Validation()

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Grant premium to ${user.label}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
                OutlinedTextField(
                    value = draft.expiresOn,
                    onValueChange = { draft = draft.copy(expiresOn = it) },
                    label = { Text("Expires on (UTC)") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = PillShape,
                    isError = validation.expiresOnError != null,
                    supportingText = {
                        Text(
                            validation.expiresOnError
                                ?: "Leave blank for a grant that never expires.",
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.reason,
                    onValueChange = { draft = draft.copy(reason = it) },
                    label = { Text("Reason (optional)") },
                    placeholder = { Text("Beta tester, support case, …") },
                    singleLine = true,
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal)) {
                AdminButton(
                    text = "Cancel",
                    variant = AdminButtonVariant.SECONDARY,
                    enabled = !submitting,
                    onClick = onDismiss,
                )
                AdminButton(
                    text = "Grant premium",
                    isLoading = submitting,
                    onClick = {
                        showValidation = true
                        if (!draft.validate(today()).isValid) return@AdminButton
                        val submitted = draft
                        scope.launch {
                            submitting = true
                            error = null
                            runCatching { onGrant(submitted) }
                                .onFailure { error = it.message ?: "Grant failed" }
                            submitting = false
                        }
                    },
                )
            }
        },
    )
}

/** Copies [userId] to the clipboard; the icon flips to a check for a moment as confirmation. */
@Composable
private fun CopyUserIdButton(userId: String) {
    // LocalClipboard's suspend API needs a platform ClipEntry per target; the text-only manager
    // works the same on desktop and web.
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    var copied by remember(userId) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_FEEDBACK_MS)
            copied = false
        }
    }
    AdminPlainIconButton(
        icon = if (copied) Icons.Filled.Check else Icons.Outlined.ContentCopy,
        label = if (copied) "Copied" else "Copy user id",
        onClick = {
            clipboard.setText(AnnotatedString(userId))
            copied = true
        },
    )
}

private const val COPIED_FEEDBACK_MS = 1_500L

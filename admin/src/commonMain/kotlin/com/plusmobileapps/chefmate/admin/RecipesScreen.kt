package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 50
private const val SEARCH_DEBOUNCE_MS = 300L

/**
 * Every user's recipes, most recently updated first, searchable by owner email / uid or recipe
 * title / id. Selecting one shows it in full with its owner's account info: beside the list on wide
 * windows, full-screen otherwise. [query] and [filters] are hoisted so the Users section can jump
 * here filtered to one user, and so they survive switching sections.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(
    repo: RecipesAdminRepository,
    query: String,
    onQueryChange: (String) -> Unit,
    filters: RecipeFilters,
    onFiltersChange: (RecipeFilters) -> Unit,
    onSignOut: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val widthClass = LocalWidthClass.current
    val listDetail = widthClass == WidthClass.Expanded
    var recipes by remember { mutableStateOf<List<AdminRecipe>>(emptyList()) }
    var total by remember { mutableStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    // Reloads the first page whenever the search (debounced) or filters change, or on Refresh.
    LaunchedEffect(query, filters, reloadKey) {
        if (reloadKey == 0 || query.isNotEmpty()) delay(SEARCH_DEBOUNCE_MS)
        loading = true
        error = null
        runCatching { repo.list(query, filters, PAGE_SIZE, 0) }
            .onSuccess {
                recipes = it.recipes
                total = it.total
            }
            .onFailure { error = it.message ?: "Failed to load recipes" }
        loading = false
    }

    fun loadMore() {
        val search = query
        val applied = filters
        val offset = recipes.size
        scope.launch {
            loadingMore = true
            runCatching { repo.list(search, applied, PAGE_SIZE, offset) }
                .onSuccess { page ->
                    if (search == query && applied == filters) {
                        val seen = recipes.mapTo(HashSet()) { it.id }
                        recipes = recipes + page.recipes.filter { it.id !in seen }
                        total = page.total
                    }
                }
                .onFailure { error = it.message ?: "Failed to load more recipes" }
            loadingMore = false
        }
    }

    val showDetailFullScreen = !listDetail && selectedId != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                navigationIcon = {
                    if (showDetailFullScreen) {
                        IconButton(onClick = { selectedId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = { Text(if (showDetailFullScreen) "Recipe" else "Recipes") },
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
        val list: @Composable (Modifier) -> Unit = { modifier ->
            RecipeList(
                query = query,
                onQueryChange = onQueryChange,
                filters = filters,
                onFiltersChange = onFiltersChange,
                recipes = recipes,
                total = total,
                loading = loading,
                loadingMore = loadingMore,
                error = error,
                selectedId = selectedId.takeIf { listDetail },
                onSelect = { selectedId = it.id },
                onLoadMore = ::loadMore,
                modifier = modifier,
            )
        }
        val detail: @Composable (String) -> Unit = { id ->
            RecipeDetailPane(
                repo = repo,
                recipeId = id,
                reloadKey = reloadKey,
                onShowOwnerRecipes = { ownerId ->
                    onQueryChange(ownerId)
                    onFiltersChange(RecipeFilters.None)
                    if (!listDetail) selectedId = null
                },
            )
        }
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                listDetail ->
                    Row(Modifier.fillMaxSize()) {
                        list(Modifier.width(420.dp).fillMaxHeight())
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            selectedId?.let { detail(it) } ?: EmptyRecipeDetail()
                        }
                    }
                showDetailFullScreen -> CenteredContent(maxWidth = 840.dp) { detail(selectedId!!) }
                else -> CenteredContent(maxWidth = 840.dp) { list(Modifier.fillMaxSize()) }
            }
        }
    }
}

@Composable
private fun RecipeList(
    query: String,
    onQueryChange: (String) -> Unit,
    filters: RecipeFilters,
    onFiltersChange: (RecipeFilters) -> Unit,
    recipes: List<AdminRecipe>,
    total: Long,
    loading: Boolean,
    loadingMore: Boolean,
    error: String?,
    selectedId: String?,
    onSelect: (AdminRecipe) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding =
            PaddingValues(
                start = AdminDimens.paddingNormal,
                end = AdminDimens.paddingNormal,
                bottom = AdminDimens.paddingLarge,
            ),
        verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingExtraSmall),
    ) {
        item(key = "search") {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search by email, user id or title") },
                singleLine = true,
                shape = PillShape,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon =
                    if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    } else {
                        null
                    },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "filters") { RecipeFilterChips(filters, onFiltersChange) }
        error?.let { message ->
            item(key = "error") { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        item(key = "header") {
            SectionLabel(
                if (loading) "Recipes" else "Recipes  $total",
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
            recipes.isEmpty() ->
                item(key = "empty") {
                    EmptyMessage(
                        when {
                            query.isNotBlank() -> "No recipes match “${query.trim()}”."
                            filters.activeCount > 0 -> "No recipes match these filters."
                            else -> "No recipes yet."
                        },
                    )
                }
            else -> {
                items(recipes, key = { it.id }) { recipe ->
                    RecipeRow(
                        recipe = recipe,
                        selected = recipe.id == selectedId,
                        onClick = { onSelect(recipe) },
                    )
                }
                if (AdminRecipePage(recipes, total).hasMore(recipes.size)) {
                    item(key = "more") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            AdminButton(
                                text = "Load more",
                                variant = AdminButtonVariant.SECONDARY,
                                isLoading = loadingMore,
                                onClick = onLoadMore,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeRow(recipe: AdminRecipe, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(AdminDimens.paddingNormal),
        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal),
    ) {
        RecipePhoto(recipe.imageUrl, Modifier.size(72.dp))
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
        ) {
            Text(
                recipe.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                UserAvatar(recipe.ownerAvatarUrl, recipe.ownerLabel, size = 20.dp)
                Text(
                    recipe.ownerLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily =
                        if (recipe.ownerEmail.isNullOrBlank()) FontFamily.Monospace else null,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (recipe.isPublic) Pill("Public", colors.primary, colors.onPrimary)
                if (recipe.isFavorite) Pill("Favorite")
                Pill("Updated ${recipe.updatedAt.take(10)}")
            }
        }
    }
}

/** Visibility / photo / favorite / premium-owner chips under the search box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeFilterChips(filters: RecipeFilters, onChange: (RecipeFilters) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = AdminDimens.paddingSmall),
        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
    ) {
        FilterChip(
            selected = filters.public == true,
            onClick = { onChange(filters.togglePublic(true)) },
            label = { Text("Public") },
        )
        FilterChip(
            selected = filters.public == false,
            onClick = { onChange(filters.togglePublic(false)) },
            label = { Text("Private") },
        )
        FilterChip(
            selected = filters.photo == true,
            onClick = { onChange(filters.togglePhoto(true)) },
            label = { Text("Has photo") },
        )
        FilterChip(
            selected = filters.photo == false,
            onClick = { onChange(filters.togglePhoto(false)) },
            label = { Text("No photo") },
        )
        FilterChip(
            selected = filters.favoritesOnly,
            onClick = { onChange(filters.copy(favoritesOnly = !filters.favoritesOnly)) },
            label = { Text("Favorites") },
        )
        FilterChip(
            selected = filters.ownerPremiumOnly,
            onClick = { onChange(filters.copy(ownerPremiumOnly = !filters.ownerPremiumOnly)) },
            label = { Text("Premium owners") },
        )
        if (filters.activeCount > 0) {
            TextButton(onClick = { onChange(RecipeFilters.None) }) {
                Text("Clear (${filters.activeCount})")
            }
        }
    }
}

/** Loads and shows one recipe with its owner. Reloads when [recipeId] or [reloadKey] changes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeDetailPane(
    repo: RecipesAdminRepository,
    recipeId: String,
    reloadKey: Int,
    onShowOwnerRecipes: (ownerId: String) -> Unit,
) {
    var detail by remember(recipeId) { mutableStateOf<AdminRecipeDetail?>(null) }
    var loading by remember(recipeId) { mutableStateOf(true) }
    var error by remember(recipeId) { mutableStateOf<String?>(null) }

    LaunchedEffect(recipeId, reloadKey) {
        loading = true
        error = null
        runCatching { repo.get(recipeId) }
            .onSuccess {
                detail = it
                if (it == null) error = "This recipe no longer exists."
            }
            .onFailure { error = it.message ?: "Failed to load recipe" }
        loading = false
    }

    val current = detail
    when {
        loading && current == null ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AdminLoadingIndicator()
            }
        current == null -> EmptyMessage(error ?: "This recipe no longer exists.")
        else ->
            RecipeDetailContent(
                recipe = current,
                error = error,
                onShowOwnerRecipes = { onShowOwnerRecipes(current.ownerId) },
            )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeDetailContent(
    recipe: AdminRecipeDetail,
    error: String?,
    onShowOwnerRecipes: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = AdminDimens.paddingNormal,
                end = AdminDimens.paddingNormal,
                bottom = AdminDimens.paddingLarge,
            ),
        verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal),
    ) {
        error?.let { Text(it, color = colors.error) }

        recipe.imageUrl
            ?.takeIf { it.isNotBlank() }
            ?.let { RecipePhoto(it, Modifier.fillMaxWidth().height(280.dp)) }

        OwnerSection(recipe = recipe, onShowOwnerRecipes = onShowOwnerRecipes)

        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
                Text(
                    recipe.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    recipe.id,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (recipe.isPublic) Pill("Public", colors.primary, colors.onPrimary)
            if (recipe.isFavorite) Pill("Favorite")
            recipe.facts.forEach { Pill(it) }
            Pill("Created ${recipe.createdAt.take(10)}")
            Pill("Updated ${recipe.updatedAt.take(10)}")
        }
        recipe.description
            ?.takeIf { it.isNotBlank() }
            ?.let {
                SelectionContainer {
                    Text(it, style = MaterialTheme.typography.bodyLarge)
                }
            }
        recipe.sourceUrl?.takeIf { it.isNotBlank() }?.let { url -> SourceLink(url) }

        AdminOutlinedSection("Ingredients") {
            val lines = recipe.ingredientLines
            if (lines.isEmpty()) {
                Text("None", color = colors.onSurfaceVariant)
            } else {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall)) {
                        lines.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
        }
        AdminOutlinedSection("Directions") {
            val lines = recipe.directionLines
            if (lines.isEmpty()) {
                Text("None", color = colors.onSurfaceVariant)
            } else {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal)) {
                        lines.forEachIndexed { index, line ->
                            Row {
                                Text(
                                    "${index + 1}.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.primary,
                                    modifier = Modifier.width(32.dp),
                                )
                                Text(line, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Who owns the recipe: email / name / uid, account status and a jump to all their recipes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerSection(recipe: AdminRecipeDetail, onShowOwnerRecipes: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AdminOutlinedSection("Owner") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingNormal),
        ) {
            UserAvatar(recipe.ownerAvatarUrl, recipe.ownerName ?: recipe.ownerLabel, size = 56.dp)
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(AdminDimens.paddingExtraSmall)) {
                    Text(
                        recipe.ownerLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = if (recipe.ownerHasEmail) null else FontFamily.Monospace,
                    )
                    recipe.ownerName
                        ?.takeIf { it.isNotBlank() }
                        ?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (recipe.ownerHasEmail) {
                        Text(
                            recipe.ownerId,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (recipe.ownerMissing) {
                Pill("Account deleted", colors.errorContainer, colors.onErrorContainer)
            }
            recipe.ownerPremiumLabel?.let { Pill(it, colors.primary, colors.onPrimary) }
            if (recipe.ownerIsAnonymous) {
                Pill("Anonymous", colors.surfaceContainerHighest, colors.onSurfaceVariant)
            }
            recipe.ownerCreatedAt?.let { Pill("Joined ${it.take(10)}") }
            recipe.ownerLastSignInAt?.let { Pill("Last sign-in ${it.take(10)}") }
        }
        AdminButton(
            text =
                if (recipe.ownerRecipeCount == 1L) "Their only recipe"
                else "All ${recipe.ownerRecipeCount} of their recipes",
            variant = AdminButtonVariant.SECONDARY,
            enabled = recipe.ownerRecipeCount > 1,
            onClick = onShowOwnerRecipes,
        )
    }
}

@Composable
private fun EmptyRecipeDetail() {
    Column(
        Modifier.fillMaxSize().padding(AdminDimens.paddingExtraLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(72.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.RestaurantMenu,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.size(AdminDimens.paddingNormal))
        Text("Select a recipe", style = MaterialTheme.typography.titleMedium)
        Text(
            "to see it in full along with who owns it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = AdminDimens.paddingExtraSmall),
        )
    }
}

/**
 * The recipe's source URL, opened in the device's browser on click (the system browser on desktop,
 * a new tab on web). A malformed URL is ignored rather than crashing the dashboard.
 */
@Composable
private fun SourceLink(url: String) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier =
            Modifier.clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button) { runCatching { uriHandler.openUri(url) } }
                .padding(vertical = AdminDimens.paddingExtraSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AdminDimens.paddingSmall),
    ) {
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            url,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A recipe photo, cropped to fill [modifier]'s bounds, with an icon placeholder when absent. */
@Composable
private fun RecipePhoto(url: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.clip(MaterialTheme.shapes.large).background(colors.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.RestaurantMenu,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

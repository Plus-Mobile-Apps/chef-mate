package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.github.jan.supabase.auth.status.SessionStatus

/** No-arg entry point used by both the wasmJs and JVM `main()`. Builds dependencies once. */
@Composable
fun AdminApp() {
    // Recipe photos / avatars: fetch over Ktor (CIO on desktop, fetch() on web).
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context).components { add(KtorNetworkFetcherFactory()) }.build()
    }
    val client = remember { createAdminSupabaseClient() }
    val auth = remember { AdminAuth(client) }
    val repo = remember { SupabaseFeatureFlagAdminRepository(client) }
    val releaseNotesRepo = remember { SupabaseReleaseNotesAdminRepository(client) }
    val premiumGrantsRepo = remember { SupabasePremiumGrantsAdminRepository(client) }
    val usersRepo = remember { SupabaseUsersAdminRepository(client) }
    val recipesRepo = remember { SupabaseRecipesAdminRepository(client) }
    AdminRoot(
        auth = auth,
        repo = repo,
        releaseNotesRepo = releaseNotesRepo,
        premiumGrantsRepo = premiumGrantsRepo,
        usersRepo = usersRepo,
        recipesRepo = recipesRepo,
    )
}

@Composable
fun AdminRoot(
    auth: AdminAuth,
    repo: FeatureFlagAdminRepository,
    releaseNotesRepo: ReleaseNotesAdminRepository,
    premiumGrantsRepo: PremiumGrantsAdminRepository,
    usersRepo: UsersAdminRepository,
    recipesRepo: RecipesAdminRepository,
) {
    AdminTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            ProvideWidthClass {
                val status by
                    auth.sessionStatus.collectAsState(initial = SessionStatus.Initializing)
                when (val current = status) {
                    is SessionStatus.Authenticated ->
                        AdminAccessGate(auth = auth, userId = current.session.user?.id) {
                            var section by remember { mutableStateOf(AdminSection.FeatureFlags) }
                            // Hoisted so Users → "View recipes" can filter to one user and the
                            // search survives switching sections.
                            var recipesQuery by remember { mutableStateOf("") }
                            var recipeFilters by remember { mutableStateOf(RecipeFilters.None) }
                            AdminShell(section = section, onSectionChange = { section = it }) {
                                when (section) {
                                    AdminSection.FeatureFlags ->
                                        DashboardScreen(repo = repo, onSignOut = { auth.signOut() })
                                    AdminSection.ReleaseNotes ->
                                        ReleaseNotesScreen(
                                            repo = releaseNotesRepo,
                                            onSignOut = { auth.signOut() },
                                        )
                                    AdminSection.PremiumGrants ->
                                        PremiumGrantsScreen(
                                            repo = premiumGrantsRepo,
                                            onSignOut = { auth.signOut() },
                                        )
                                    AdminSection.Users ->
                                        UsersScreen(
                                            repo = usersRepo,
                                            grantsRepo = premiumGrantsRepo,
                                            onViewRecipes = { user ->
                                                recipesQuery = user.id
                                                recipeFilters = RecipeFilters.None
                                                section = AdminSection.Recipes
                                            },
                                            onSignOut = { auth.signOut() },
                                        )
                                    AdminSection.Recipes ->
                                        RecipesScreen(
                                            repo = recipesRepo,
                                            query = recipesQuery,
                                            onQueryChange = { recipesQuery = it },
                                            filters = recipeFilters,
                                            onFiltersChange = { recipeFilters = it },
                                            onSignOut = { auth.signOut() },
                                        )
                                }
                            }
                        }
                    is SessionStatus.Initializing ->
                        Box(Modifier.fillMaxSize(), Alignment.Center) { AdminLoadingIndicator() }
                    else -> SignInScreen(auth = auth)
                }
            }
        }
    }
}

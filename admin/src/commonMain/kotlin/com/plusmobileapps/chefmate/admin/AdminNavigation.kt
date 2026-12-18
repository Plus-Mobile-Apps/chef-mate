package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/** Top-level areas of the admin dashboard. */
enum class AdminSection(val label: String, val icon: ImageVector) {
    FeatureFlags("Flags", Icons.Outlined.Flag),
    ReleaseNotes("Releases", Icons.Outlined.NewReleases),
    PremiumGrants("Premium", Icons.Outlined.WorkspacePremium),
    Users("Users", Icons.Outlined.People),
    Recipes("Recipes", Icons.Outlined.RestaurantMenu),
}

/**
 * Switches between [AdminSection]s: a bottom navigation bar on phones, a navigation rail beside the
 * content on larger windows.
 */
@Composable
fun AdminShell(
    section: AdminSection,
    onSectionChange: (AdminSection) -> Unit,
    content: @Composable () -> Unit,
) {
    if (LocalWidthClass.current.isCompact) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            NavigationBar {
                AdminSection.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = entry == section,
                        onClick = { onSectionChange(entry) },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        label = { Text(entry.label) },
                    )
                }
            }
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.background) {
                AdminSection.entries.forEach { entry ->
                    NavigationRailItem(
                        selected = entry == section,
                        onClick = { onSectionChange(entry) },
                        icon = { Icon(entry.icon, contentDescription = null) },
                        label = { Text(entry.label) },
                    )
                }
            }
            VerticalDivider(
                modifier = Modifier.fillMaxHeight(),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

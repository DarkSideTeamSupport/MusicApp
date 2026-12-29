package com.misuc.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors

enum class TabDest(val route: String, val label: String) {
    Wave("wave", "Волна"),
    Search("search", "Поиск"),
    Collection("collection", "Коллекция"),
    Likes("likes", "Любимое"),
}

@Composable
fun MisucBottomBar(
    current: String?,
    onSelect: (TabDest) -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(MisucColors.Ink)) {
        HorizontalDivider(color = MisucColors.Hairline, thickness = 0.6.dp)
        NavigationBar(containerColor = MisucColors.Ink, tonalElevation = 0.dp) {
            TabDest.entries.forEach { tab ->
                val selected = current == tab.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    icon = {
                        Icon(
                            imageVector = tabIcon(tab, selected),
                            contentDescription = tab.label,
                        )
                    },
                    label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MisucColors.Teal,
                        selectedTextColor = MisucColors.Teal,
                        unselectedIconColor = MisucColors.Muted,
                        unselectedTextColor = MisucColors.Muted,
                        indicatorColor = MisucColors.Teal.copy(alpha = 0.16f),
                    ),
                )
            }
        }
    }
}

private fun tabIcon(tab: TabDest, selected: Boolean) = when (tab) {
    TabDest.Wave -> Icons.Filled.WbSunny
    TabDest.Search -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
    TabDest.Collection -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    TabDest.Likes -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
}

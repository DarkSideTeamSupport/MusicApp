package com.misuc.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabDest.entries.forEach { tab ->
                BottomBarItem(
                    tab = tab,
                    selected = current == tab.route,
                    onClick = { onSelect(tab) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarItem(
    tab: TabDest,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "tabIconScale",
    )
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "tabProgress",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .weight(1f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 6.dp)
            .semantics { contentDescription = tab.label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .scale(0.7f + 0.3f * progress)
                .alpha(progress)
                .clip(CircleShape)
                .background(MisucColors.Teal.copy(alpha = 0.16f)),
        )
        Crossfade(
            targetState = selected,
            animationSpec = tween(durationMillis = 160),
            label = "tabIcon",
        ) { isSelected ->
            Icon(
                imageVector = tabIcon(tab, isSelected),
                contentDescription = null,
                tint = if (isSelected) MisucColors.Teal else MisucColors.Muted,
                modifier = Modifier
                    .size(26.dp)
                    .scale(if (isSelected) iconScale else 1f),
            )
        }
    }
}

private fun tabIcon(tab: TabDest, selected: Boolean) = when (tab) {
    TabDest.Wave -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    TabDest.Search -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    TabDest.Collection -> if (selected) Icons.Rounded.BarChart else Icons.Outlined.BarChart
    TabDest.Likes -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
}

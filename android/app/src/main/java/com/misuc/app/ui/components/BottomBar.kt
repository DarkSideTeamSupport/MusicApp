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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.lerp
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
        HorizontalDivider(color = MisucColors.Hairline, thickness = 0.6.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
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
        targetValue = if (selected) 1.16f else 1f,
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
    val iconTint = lerp(MisucColors.Muted, MisucColors.Teal, progress)
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 6.dp)
            .semantics { contentDescription = tab.label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .scale(0.55f + 0.45f * progress)
                    .alpha(progress)
                    .clip(CircleShape)
                    .background(MisucColors.Teal.copy(alpha = 0.14f)),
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
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .width(16.dp * progress + 4.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(MisucColors.Teal.copy(alpha = progress)),
        )
    }
}

private fun tabIcon(tab: TabDest, selected: Boolean) = when (tab) {
    TabDest.Wave -> if (selected) Icons.Rounded.GraphicEq else Icons.Outlined.GraphicEq
    TabDest.Search -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    TabDest.Collection -> if (selected) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
    TabDest.Likes -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
}

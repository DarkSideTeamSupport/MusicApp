package com.misuc.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.ui.theme.MisucColors

@Composable
fun MisucChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Text(
        text = text,
        color = if (selected) MisucColors.Ink else MisucColors.Text,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        fontSize = 14.sp,
        modifier = modifier
            .clip(shape)
            .background(if (selected) MisucColors.Teal else MisucColors.Card)
            .border(1.dp, if (selected) Color.Transparent else MisucColors.Hairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

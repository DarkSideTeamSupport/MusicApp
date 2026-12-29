package com.misuc.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors

@Composable
fun MisucField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it, color = MisucColors.Muted) } },
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        leadingIcon = leading,
        trailingIcon = trailing,
        shape = RoundedCornerShape(18.dp),
        colors = TextFieldDefaults.colors(
            focusedTextColor = MisucColors.Text,
            unfocusedTextColor = MisucColors.Text,
            focusedContainerColor = MisucColors.Field,
            unfocusedContainerColor = MisucColors.Field,
            cursorColor = MisucColors.Teal,
            focusedLabelColor = MisucColors.Teal,
            unfocusedLabelColor = MisucColors.Muted,
            focusedLeadingIconColor = MisucColors.Teal,
            unfocusedLeadingIconColor = MisucColors.Muted,
            focusedTrailingIconColor = MisucColors.Teal,
            unfocusedTrailingIconColor = MisucColors.Muted,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}

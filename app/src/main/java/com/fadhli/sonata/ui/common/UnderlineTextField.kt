package com.fadhli.sonata.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Single-line text input with only a bottom border and no outline box or
 * fill: Material3's filled text-field decoration with a transparent
 * container and no side padding, so the text lines up with the surrounding
 * layout. Uses Material's own decoration box rather than a hand-rolled
 * label because it merges label/placeholder/value semantics correctly — with
 * a separate label `Text`, TalkBack focused the value alone and never
 * announced the label.
 *
 * The border thickens and takes full ink when focused so focus stays visible.
 */
@Composable
fun UnderlineTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        cursorColor = colors.onBackground,
        focusedTextColor = colors.onBackground,
        unfocusedTextColor = colors.onBackground,
        focusedLabelColor = colors.onSurfaceVariant,
        unfocusedLabelColor = colors.onSurfaceVariant,
        focusedPlaceholderColor = colors.onSurfaceVariant,
        unfocusedPlaceholderColor = colors.onSurfaceVariant,
        focusedIndicatorColor = colors.onBackground,
        unfocusedIndicatorColor = colors.onSurfaceVariant,
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onBackground),
        cursorBrush = SolidColor(colors.onBackground),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            TextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = innerTextField,
                enabled = true,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                colors = fieldColors,
                contentPadding = TextFieldDefaults.contentPaddingWithLabel(start = 0.dp, end = 0.dp),
            )
        },
    )
}

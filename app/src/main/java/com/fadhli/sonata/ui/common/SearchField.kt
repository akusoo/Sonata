package com.fadhli.sonata.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.navigation.searchFieldDisplay
import com.fadhli.sonata.ui.theme.SonataTheme

/** Width of the active field on the Search screen. */
private val FIELD_WIDTH = 200.dp

/** The 48dp touch square of the idle icon button and the height of the active field's row. */
private val FIELD_TOUCH_HEIGHT = 48.dp

/** The 2dp ink rule under the active field (the board's PSearch field). */
private val FIELD_RULE_HEIGHT = 2.dp
private val IDLE_ICON_SIZE = 22.dp
private val ICON_SIZE = 18.dp
private val ICON_INSET = 4.dp
private val CLEAR_ICON_SIZE = 16.dp

/** Where the typed text starts, from the field's left edge (the 18dp icon, its inset and an 8dp gap). */
private val TEXT_START = 30.dp

/**
 * The Search control of the header.
 *
 * - Idle ([active] false, Library and Lists): a 48dp magnifier icon button that calls [onClick]; no typing happens
 *   here. It sits in the title row, beside the "Settings" link.
 * - Active ([active] true, the Search screen): a [FIELD_WIDTH] wide text field with an ink rule under it (no fill,
 *   no box), in the tab row. [query] must be synchronous snapshot state (docs/CONVENTIONS.md), never sourced from a
 *   flow.
 *
 * Placeholder and clear-button visibility come from [searchFieldDisplay].
 */
@Composable
fun SearchField(
    query: String,
    active: Boolean,
    onQueryChange: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val display = searchFieldDisplay(query, active)
    Box(
        modifier = modifier.size(
            width = if (active) FIELD_WIDTH else FIELD_TOUCH_HEIGHT,
            height = FIELD_TOUCH_HEIGHT,
        ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (active) {
            ActiveField(
                query = query,
                onQueryChange = onQueryChange,
                showPlaceholder = display.showPlaceholder,
                showClearButton = display.showClearButton,
            )
        } else {
            IdleField(onClick = onClick)
        }
    }
}

@Composable
private fun IdleField(onClick: () -> Unit) {
    val description = stringResource(R.string.nav_search_content_description)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Decoration: the button's own label is the description above.
        Icon(
            imageVector = SonataIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .size(IDLE_ICON_SIZE)
                .clearAndSetSemantics {},
        )
    }
}

@Composable
private fun ActiveField(
    query: String,
    onQueryChange: (String) -> Unit,
    showPlaceholder: Boolean,
    showClearButton: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyLarge
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val clearDescription = stringResource(R.string.search_clear_content_description)

    // Focus the field, which raises the keyboard, once per arrival on Search (not again after rotation).
    // Delete the LaunchedEffect to stop.
    var autoFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoFocused) {
            autoFocused = true
            focusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // The whole 48dp area re-focuses the field (e.g. after the keyboard is dismissed), not just
            // the rule band. pointerInput rather than clickable: no extra semantics node to merge.
            .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FIELD_TOUCH_HEIGHT)
                .drawBehind {
                    // The ink rule under the field, on the band's bottom edge.
                    val stroke = FIELD_RULE_HEIGHT.toPx()
                    val y = size.height - stroke / 2
                    drawLine(
                        color = colors.onBackground,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke,
                    )
                },
        ) {
            Icon(
                imageVector = SonataIcons.Search,
                contentDescription = null,
                tint = colors.onBackground,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ICON_INSET)
                    .size(ICON_SIZE)
                    .clearAndSetSemantics {},
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = textStyle.copy(fontWeight = FontWeight.Bold, color = colors.onBackground),
                cursorBrush = SolidColor(colors.onBackground),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        focusManager.clearFocus()
                    },
                ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (showPlaceholder) {
                            Text(
                                text = stringResource(R.string.search_field_placeholder),
                                style = textStyle,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    // Keep the text clear of the 48dp clear button at the end.
                    .padding(start = TEXT_START, end = if (showClearButton) FIELD_TOUCH_HEIGHT else ICON_INSET)
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (showClearButton) {
            // 48dp square target at the field's right end; the glyph is centred in it.
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(FIELD_TOUCH_HEIGHT)
                    .clickable(role = Role.Button) { onQueryChange("") }
                    .semantics { contentDescription = clearDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SonataIcons.Clear,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(CLEAR_ICON_SIZE)
                        .clearAndSetSemantics {},
                )
            }
        }
    }
}

// Previews

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchFieldIdlePreview() {
    SonataTheme { SearchField(query = "", active = false, onQueryChange = {}, onClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchFieldActiveEmptyPreview() {
    SonataTheme { SearchField(query = "", active = true, onQueryChange = {}, onClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SearchFieldActiveWithQueryPreview() {
    SonataTheme { SearchField(query = "vane", active = true, onQueryChange = {}, onClick = {}) }
}

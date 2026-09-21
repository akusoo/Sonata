package com.fadhli.sonata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.navigation.searchFieldDisplay
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val FIELD_WIDTH = 178.dp
private val FIELD_VISIBLE_HEIGHT = 36.dp
private val FIELD_TOUCH_HEIGHT = 48.dp
private val ICON_SIZE = 16.dp
private val ICON_INSET = 10.dp

/** Where the text starts, from the field's left edge (10dp inset + 16dp icon + 8dp gap). */
private val TEXT_START = 34.dp

private val FieldTextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp)

/**
 * The corner Search Field of the nav header. 178dp wide, 36dp visible (in a
 * 48dp touch area, bottom-aligned so it sits on the header rule), paper-2 fill,
 * no radius, no border.
 *
 * - Idle ([active] false, Library and Lists): the whole field is one button that
 *   calls [onClick]; no typing happens here.
 * - Active ([active] true, the Search screen): a real text field. [query] must be
 *   synchronous snapshot state (docs/CONVENTIONS.md), never sourced from a flow.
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
        modifier = modifier.size(width = FIELD_WIDTH, height = FIELD_TOUCH_HEIGHT),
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
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.nav_search_content_description)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FIELD_VISIBLE_HEIGHT)
                .background(colors.surfaceVariant)
                // One Button "Search library" for TalkBack; the icon and word are decoration.
                .clearAndSetSemantics {},
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ICON_INSET)
                    .size(ICON_SIZE),
            )
            Text(
                text = stringResource(R.string.search_field_placeholder),
                style = FieldTextStyle,
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = TEXT_START),
            )
        }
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
            // the 36dp band. pointerInput rather than clickable: no extra semantics node to merge.
            .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FIELD_VISIBLE_HEIGHT)
                .background(colors.surfaceVariant),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = colors.onBackground,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = ICON_INSET)
                    .size(ICON_SIZE),
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = FieldTextStyle.copy(fontWeight = FontWeight.Bold, color = colors.onBackground),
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
                                style = FieldTextStyle,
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
            // 48dp square target, the "X" itself inset 10dp from the field's right edge and
            // centred in the 36dp visible band (the target extends up into the 12dp above it).
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(FIELD_TOUCH_HEIGHT)
                    .clickable(role = Role.Button) { onQueryChange("") }
                    .semantics { contentDescription = clearDescription },
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .height(FIELD_VISIBLE_HEIGHT)
                        .padding(end = ICON_INSET)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text(
                        text = "X",
                        style = FieldTextStyle.copy(fontSize = 13.sp),
                        color = colors.onSurfaceVariant,
                    )
                }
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

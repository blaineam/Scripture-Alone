package com.blainemiller.scripturealone.ui.system

import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle

/**
 * A text field the caller owns the string of, built on Compose's state-based text fields.
 *
 * Compose 1.13 deprecates the `value`/`onValueChange` [BasicTextField]; the state-based one keeps its
 * own text. Every field in the app already hoists a plain `String`, so this keeps them that way: the
 * string flows into the field when it changes from outside (a clear button, a reset), and each edit
 * flows back through [onValueChange]. [secure] masks the text and keeps it out of autofill and the
 * clipboard, as a password field should.
 */
@Composable
fun ValueTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    secure: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    cursorBrush: Brush = SolidColor(androidx.compose.ui.graphics.Color.Black),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** Runs on the keyboard's action key (Done, Go, Search). Without it the key does its default. */
    onAction: (() -> Unit)? = null,
    decorationBox: @Composable (innerTextField: @Composable () -> Unit) -> Unit = { it() },
) {
    val state = rememberTextFieldState(value)
    val latest by rememberUpdatedState(value)
    val report by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text -> if (text != latest) report(text) }
    }
    val handler = onAction?.let { act -> KeyboardActionHandler { act() } }
    val decorator = TextFieldDecorator { inner -> decorationBox(inner) }
    if (secure) {
        BasicSecureTextField(
            state, modifier, enabled = enabled, textStyle = textStyle, keyboardOptions = keyboardOptions,
            onKeyboardAction = handler, cursorBrush = cursorBrush, decorator = decorator,
        )
    } else {
        BasicTextField(
            state, modifier, enabled = enabled, textStyle = textStyle, keyboardOptions = keyboardOptions,
            onKeyboardAction = handler, cursorBrush = cursorBrush, decorator = decorator,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        )
    }
}

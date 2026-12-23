package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.benyamin.kumiho.R
import dev.benyamin.kumiho.data.AppLanguage
import dev.benyamin.kumiho.ui.theme.LocalAppLanguage
import dev.benyamin.kumiho.ui.theme.LocalKumihoTvMode
import dev.benyamin.kumiho.ui.theme.kumihoSectionLabelStyle

/**
 * The house field colors: transparent container (the glass field paints it),
 * control-outline unfocused border (outline-variant on glass, theme outline
 * off) and the primary focus border.
 */
@Composable
fun kumihoFieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val control = controlOutlineColor()
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        errorContainerColor = Color.Transparent,
        focusedBorderColor = scheme.primary,
        unfocusedBorderColor = control,
        disabledBorderColor = control.copy(alpha = 0.38f),
        errorBorderColor = scheme.error,
        cursorColor = scheme.primary,
        errorCursorColor = scheme.error,
    )
}

/**
 * The house outlined field: the label sits above the box (ClyTrade's Field
 * anatomy), inside the BasicTextField's decorationBox so its text merges into
 * the editable field's semantics. The label is the house section label —
 * uppercase tracked in English, plain `labelMedium` in Persian, always
 * `onSurfaceVariant` — with an 8dp gap above the box. Only the input/outline
 * box carries the glass-field surface (sub fill, sheen, inset top edge and
 * small lift; glass off maps to the rung-1 field), 6dp radius and the
 * control-outline hairline. An invalid field exposes localized error
 * semantics to accessibility services.
 */
@Composable
fun KumihoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    placeholder: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    isError: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val shape = MaterialTheme.shapes.extraSmall
    val colors = kumihoFieldColors()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val persian = LocalAppLanguage.current == AppLanguage.PERSIAN
    val tv = LocalKumihoTvMode.current
    val focusManager = LocalFocusManager.current
    val invalidMessage = stringResource(R.string.field_error_invalid)
    val resolvedTextColor = if (textStyle.color.isSpecified) {
        textStyle.color
    } else {
        colors.resolvedTextColor(enabled, isError, focused)
    }
    val mergedTextStyle = textStyle.merge(TextStyle(color = resolvedTextColor))
    val errorSemantics = if (isError) {
        Modifier.semantics { error(invalidMessage) }
    } else {
        Modifier
    }
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .defaultMinSize(
                    minWidth = OutlinedTextFieldDefaults.MinWidth,
                    minHeight = OutlinedTextFieldDefaults.MinHeight,
                )
                .then(errorSemantics)
                .then(
                    // On TV a focused single-line field owns Left/Right for
                    // the cursor; Up/Down move focus out to the next control
                    // (for example from a dialog field to its actions).
                    if (tv && singleLine) {
                        Modifier.onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown &&
                                (event.key == Key.DirectionDown || event.key == Key.DirectionUp)
                            ) {
                                focusManager.moveFocus(
                                    if (event.key == Key.DirectionDown) {
                                        FocusDirection.Down
                                    } else {
                                        FocusDirection.Up
                                    },
                                )
                                true
                            } else {
                                false
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
            enabled = enabled,
            textStyle = mergedTextStyle,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(
                if (isError) colors.errorCursorColor else colors.cursorColor,
            ),
            decorationBox = { innerTextField ->
                Column {
                    if (label != null) {
                        Text(
                            text = if (persian) label else label.uppercase(),
                            style = if (persian) {
                                MaterialTheme.typography.labelMedium
                            } else {
                                kumihoSectionLabelStyle()
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(
                                minWidth = OutlinedTextFieldDefaults.MinWidth,
                                minHeight = OutlinedTextFieldDefaults.MinHeight,
                            ),
                        propagateMinConstraints = true,
                    ) {
                        OutlinedTextFieldDefaults.DecorationBox(
                            value = value,
                            innerTextField = innerTextField,
                            enabled = enabled,
                            singleLine = singleLine,
                            visualTransformation = visualTransformation,
                            interactionSource = interactionSource,
                            isError = isError,
                            label = null,
                            placeholder = placeholder,
                            trailingIcon = trailingIcon,
                            colors = colors,
                            container = {
                                OutlinedTextFieldDefaults.Container(
                                    enabled = enabled,
                                    isError = isError,
                                    interactionSource = interactionSource,
                                    modifier = Modifier.glassField(shape),
                                    colors = colors,
                                    shape = shape,
                                    focusedBorderThickness = 1.dp,
                                    unfocusedBorderThickness = 1.dp,
                                )
                            },
                        )
                    }
                }
            },
        )
    }
}

private fun TextFieldColors.resolvedTextColor(
    enabled: Boolean,
    isError: Boolean,
    focused: Boolean,
): Color = when {
    !enabled -> disabledTextColor
    isError -> errorTextColor
    focused -> focusedTextColor
    else -> unfocusedTextColor
}

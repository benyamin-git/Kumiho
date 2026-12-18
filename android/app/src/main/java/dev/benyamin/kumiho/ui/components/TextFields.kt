package dev.benyamin.kumiho.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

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
        focusedLabelColor = scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        disabledLabelColor = scheme.onSurfaceVariant.copy(alpha = 0.38f),
        errorLabelColor = scheme.error,
        cursorColor = scheme.primary,
        errorCursorColor = scheme.error,
    )
}

/**
 * The house outlined field: the label sits above the box (ClyTrade's Field
 * anatomy), and only the input/outline box carries the glass-field surface
 * (sub fill, sheen, inset top edge and small lift; glass off maps to the
 * rung-1 field), 6dp radius and the control-outline hairline.
 */
@Composable
fun KumihoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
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
    val resolvedTextColor = if (textStyle.color.isSpecified) {
        textStyle.color
    } else {
        colors.resolvedTextColor(enabled, isError, focused)
    }
    val mergedTextStyle = textStyle.merge(TextStyle(color = resolvedTextColor))
    val labelContent = label
    val labelColor = colors.resolvedLabelColor(enabled, isError, focused)
    Column {
        if (labelContent != null) {
            CompositionLocalProvider(
                LocalContentColor provides labelColor,
                LocalTextStyle provides MaterialTheme.typography.bodySmall,
            ) {
                Box(modifier = Modifier.padding(bottom = 4.dp)) {
                    labelContent()
                }
            }
        }
        CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = modifier.defaultMinSize(
                    minWidth = OutlinedTextFieldDefaults.MinWidth,
                    minHeight = OutlinedTextFieldDefaults.MinHeight,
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
                },
            )
        }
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

private fun TextFieldColors.resolvedLabelColor(
    enabled: Boolean,
    isError: Boolean,
    focused: Boolean,
): Color = when {
    !enabled -> disabledLabelColor
    isError -> errorLabelColor
    focused -> focusedLabelColor
    else -> unfocusedLabelColor
}

package com.example.toastytraveltools.view.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import com.example.toastytraveltools.view.theme.LocalToastySizes
import com.example.toastytraveltools.view.theme.button

// Material 3 buttons that grow with the accessibility "button size" setting. Same parameters
// as Button / OutlinedButton / TextButton; only the minimum height and the padding are scaled.

/** [contentPadding] multiplied by the button-size setting. */
@Composable
private fun scaledPadding(contentPadding: PaddingValues): PaddingValues {
    val scale = LocalToastySizes.current.button
    if (scale == 1f) return contentPadding
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = contentPadding.calculateStartPadding(dir) * scale,
        top = contentPadding.calculateTopPadding() * scale,
        end = contentPadding.calculateEndPadding(dir) * scale,
        bottom = contentPadding.calculateBottomPadding() * scale,
    )
}

/** A filled [Button] sized by the accessibility button-size setting. */
@Composable
fun ToastyButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) = Button(
    onClick = onClick,
    modifier = modifier.heightIn(min = ButtonDefaults.MinHeight.button()),
    enabled = enabled,
    shape = shape,
    colors = colors,
    elevation = elevation,
    border = border,
    contentPadding = scaledPadding(contentPadding),
    interactionSource = interactionSource,
    content = content
)

/** An [OutlinedButton] sized by the accessibility button-size setting. */
@Composable
fun ToastyOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) = OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = ButtonDefaults.MinHeight.button()),
    enabled = enabled,
    shape = shape,
    colors = colors,
    elevation = elevation,
    border = border,
    contentPadding = scaledPadding(contentPadding),
    interactionSource = interactionSource,
    content = content
)

/** A [TextButton] sized by the accessibility button-size setting. */
@Composable
fun ToastyTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) = TextButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = ButtonDefaults.MinHeight.button()),
    enabled = enabled,
    shape = shape,
    colors = colors,
    elevation = elevation,
    border = border,
    contentPadding = scaledPadding(contentPadding),
    interactionSource = interactionSource,
    content = content
)

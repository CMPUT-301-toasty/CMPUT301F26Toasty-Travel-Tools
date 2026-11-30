package com.example.toastytraveltools.view.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * Size multipliers from the accessibility settings.
 *
 * @param button multiplier on button height and padding
 * @param component multiplier on icons, tabs, nav rows, switches, thumbnails and touch targets
 */
@Immutable
data class ToastySizes(val button: Float = 1f, val component: Float = 1f)

/** The current [ToastySizes], provided by [ToastyTravelToolsTheme]. Defaults to 1x. */
val LocalToastySizes = staticCompositionLocalOf { ToastySizes() }

/** This size scaled by the user's button-size setting. */
@Composable
@ReadOnlyComposable
fun Dp.button(): Dp = this * LocalToastySizes.current.button

/** This size scaled by the user's UI-component-size setting. */
@Composable
@ReadOnlyComposable
fun Dp.component(): Dp = this * LocalToastySizes.current.component

/**
 * Scales a fixed-size component (such as a Switch) by the UI-component-size setting. Both the
 * drawing and the space it takes in the layout are scaled, so neighbours make room for it.
 */
fun Modifier.componentScaled(): Modifier = composed {
    val scale = LocalToastySizes.current.component
    if (scale == 1f) this else layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints())
        val w = (placeable.width * scale).roundToInt()
        val h = (placeable.height * scale).roundToInt()
        layout(w, h) {
            placeable.placeWithLayer(
                x = (w - placeable.width) / 2,
                y = (h - placeable.height) / 2
            ) {
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

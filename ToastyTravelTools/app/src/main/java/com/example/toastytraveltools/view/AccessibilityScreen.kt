/*
AccessibilityScreen.kt

Purpose: Accessibility mode, opened from the Profile screen. Lets the user pick a colour-blind
palette and scale the text, buttons and other UI components. Changes apply to the whole app
straight away and are saved on the device.
*/
package com.example.toastytraveltools.view

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.model.AccessibilitySettings
import com.example.toastytraveltools.model.ColorBlindMode
import com.example.toastytraveltools.view.components.ToastyButton
import com.example.toastytraveltools.view.components.ToastyNavRow
import com.example.toastytraveltools.view.components.ToastyOutlinedButton
import com.example.toastytraveltools.view.components.ToastySectionLabel
import com.example.toastytraveltools.view.components.ToastyTextButton
import com.example.toastytraveltools.view.theme.component
import kotlin.math.roundToInt

/** Label and description shown for each [ColorBlindMode]. */
internal fun ColorBlindMode.label(): Pair<String, String> = when (this) {
    ColorBlindMode.Off -> "Off" to "Standard Toasty colours"
    ColorBlindMode.RedGreen -> "Red-green" to "Protanopia / deuteranopia: blue, slate and orange instead of green, clay and red"
    ColorBlindMode.BlueYellow -> "Blue-yellow" to "Tritanopia: slate instead of clay so accents can't be mistaken for errors"
}

/** A scale like 1.15 shown as "115%". */
internal fun scalePercent(scale: Float): String = "${(scale * 100).roundToInt()}%"

/**
 * The accessibility settings screen. It's stateless: it shows [settings] and reports every change
 * through [onSettingsChange], so the caller decides where the settings are stored.
 *
 * @param settings the current settings
 * @param onSettingsChange called with the new settings whenever the user changes one
 * @param onReset puts every setting back to its default
 * @param onBack leaves the screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessibilityScreen(
    settings: AccessibilitySettings,
    onSettingsChange: (AccessibilitySettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accessibility") },
                navigationIcon = { ToastyTextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToastySectionLabel("Colour-blind mode")
            Column(Modifier.selectableGroup()) {
                ColorBlindMode.entries.forEach { mode ->
                    val (title, description) = mode.label()
                    val selected = settings.colorBlindMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selected,
                                onClick = { onSettingsChange(settings.copy(colorBlindMode = mode)) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 6.dp)
                            .testTag("colorBlind_${mode.name}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // the row handles the click, so the radio itself has no onClick
                        RadioButton(selected = selected, onClick = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            ColourPreview()

            ToastySectionLabel("Sizes")
            ScaleSlider(
                title = "Font size",
                value = settings.fontScale,
                tag = "fontSlider",
                onChange = { onSettingsChange(settings.copy(fontScale = it)) }
            )
            ScaleSlider(
                title = "Button size",
                value = settings.buttonScale,
                tag = "buttonSlider",
                onChange = { onSettingsChange(settings.copy(buttonScale = it)) }
            )
            ScaleSlider(
                title = "UI component size",
                value = settings.componentScale,
                tag = "componentSlider",
                onChange = { onSettingsChange(settings.copy(componentScale = it)) }
            )

            ToastySectionLabel("Preview")
            Text("The quick brown fox jumps over the lazy dog.", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToastyButton(onClick = {}) { Text("Primary") }
                ToastyOutlinedButton(onClick = {}) { Text("Secondary") }
            }
            ToastyNavRow(title = "Sample row", subtitle = "Rows and tabs grow with component size", onClick = {})

            ToastyOutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) { Text("Reset to defaults") }
        }
    }
}

/** A titled slider from [AccessibilitySettings.MIN_SCALE] to [AccessibilitySettings.MAX_SCALE]. */
@Composable
private fun ScaleSlider(title: String, value: Float, tag: String, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(scalePercent(value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = { onChange(AccessibilitySettings.clampScale(it)) },
            valueRange = AccessibilitySettings.MIN_SCALE..AccessibilitySettings.MAX_SCALE,
            steps = AccessibilitySettings.SLIDER_STEPS,
            modifier = Modifier
                .testTag(tag)
                .semantics {
                    contentDescription = title
                    stateDescription = scalePercent(value)
                }
        )
    }
}

/** Swatches of the current primary, secondary and error colours, so the palette change is visible. */
@Composable
private fun ColourPreview() {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Swatch("Primary", scheme.primary)
        Swatch("Accent", scheme.secondary)
        Swatch("Error", scheme.error)
    }
}

@Composable
private fun Swatch(label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(32.dp.component())
                .background(color, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

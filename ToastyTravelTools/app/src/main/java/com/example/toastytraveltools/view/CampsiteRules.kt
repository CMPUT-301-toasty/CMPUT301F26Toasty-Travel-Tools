/*
CampsiteRules.kt

Purpose: Campsite rules and policies. Owners write their own rules (one string per rule) when
they list or edit a campsite. When an entrant reserves they pick dates, press Next, then see the
rules with a checkbox and can't continue until it is ticked and they press Accept. A recap is
shown last, and Confirm makes the reservation. The rules the entrant agreed to are saved on
the reservation.
 */

package com.example.toastytraveltools.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.toastytraveltools.view.components.ToastyTextButton

/**
 * Trims each rule and drops blank ones, so only real rules get saved. Order is kept and
 * duplicates are not removed.
 */
fun cleanRules(rules: List<String>): List<String> =
    rules.map { it.trim() }.filter { it.isNotEmpty() }

/**
 * Whether the entrant may confirm the reservation: always if the campsite has no rules (or only
 * blank ones), otherwise only once they've ticked the rules checkbox.
 */
fun canConfirmReservation(rules: List<String>, rulesAccepted: Boolean): Boolean =
    cleanRules(rules).isEmpty() || rulesAccepted

/**
 * Owner editor for a campsite's rules: type a rule, press Add, remove any with Remove.
 * Rules are listed numbered from 1. "Add" (testTag "addRuleButton") is disabled while the field
 * (testTag "newRuleField") is blank; the rule is trimmed and the field cleared. Each rule's
 * "Remove" has testTag "removeRule{index}".
 *
 * @param rules the current rules
 * @param onRulesChange called with the new list whenever a rule is added or removed
 * @param enabled false disables the field and every button
 */
@Composable
fun CampsiteRulesEditor(
    rules: List<String>,
    onRulesChange: (List<String>) -> Unit,
    enabled: Boolean = true
) {
    var newRule by remember { mutableStateOf("") }

    fun addRule() {
        val rule = newRule.trim()
        if (rule.isNotEmpty()) {
            onRulesChange(rules + rule)
            newRule = ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rules & Policies (Optional)", style = MaterialTheme.typography.titleSmall)
        Text(
            "Entrants must agree to these before confirming a reservation.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        rules.forEachIndexed { index, rule ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${index + 1}. $rule", modifier = Modifier.weight(1f))
                ToastyTextButton(
                    enabled = enabled,
                    onClick = { onRulesChange(rules.filterIndexed { i, _ -> i != index }) },
                    modifier = Modifier.testTag("removeRule$index")
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newRule,
                onValueChange = { newRule = it },
                label = { Text("New rule (e.g. Quiet hours 10pm-7am)") },
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .testTag("newRuleField")
            )
            ToastyTextButton(
                enabled = enabled && newRule.isNotBlank(),
                onClick = { addRule() },
                modifier = Modifier.testTag("addRuleButton")
            ) {
                Text("Add")
            }
        }
    }
}

/**
 * Shows a campsite's rules (after [cleanRules]) and an "I agree" checkbox
 * (testTag "acceptRulesCheckbox"). Shows nothing if there are no rules. Tapping the checkbox or
 * its label calls [onAcceptedChange] with the opposite of [accepted].
 * The rule list scrolls inside the height given by [modifier] so the checkbox stays visible.
 */
@Composable
fun RulesAgreement(
    rules: List<String>,
    accepted: Boolean,
    onAcceptedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shownRules = cleanRules(rules)
    if (shownRules.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Campsite rules & policies",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        // takes whatever height is left above the checkbox and scrolls if the rules are longer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            shownRules.forEach { rule ->
                Text("• $rule", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { onAcceptedChange(!accepted) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = accepted,
                onCheckedChange = onAcceptedChange,
                enabled = enabled,
                modifier = Modifier.testTag("acceptRulesCheckbox")
            )
            Text("I have read and agree to the campsite rules and policies")
        }
    }
}

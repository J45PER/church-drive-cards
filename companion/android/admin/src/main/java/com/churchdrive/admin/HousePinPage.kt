package com.churchdrive.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.PanelCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Set or change the house PIN the entrance panel asks for. Six digits, typed twice. Only the hash is written to Home Assistant
 * (`input_text.house_pin_hash`, see [HousePin]); the PIN itself is never stored, sent or shown again, and cannot be read back.
 * Clive Admin is for administrators only, and this page is only offered to one.
 */
@Composable
fun HousePinPage(entities: Map<String, EntityState>, call: CallService) {
    val helper = entities[HousePin.ENTITY]
    val isSet = HousePin.isSet(helper?.state)
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val problem = when {
        pin.isNotEmpty() && !pin.all { it in '0'..'9' } -> "Digits only"
        pin.length == HousePin.DIGITS && again.length == HousePin.DIGITS && pin != again -> "The two PINs are different"
        else -> null
    }
    val ready = HousePin.isValid(pin) && pin == again && !saving && helper != null

    PanelCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("House PIN", style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    helper == null -> "Home Assistant has no input_text.house_pin_hash helper, so a PIN can't be saved."
                    isSet -> "A house PIN is set. It can't be shown: set a new one to change it."
                    else -> "No house PIN is set yet."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = pin, onValueChange = { pin = it.take(HousePin.DIGITS); message = null }, label = { Text("New PIN (6 digits)") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = again, onValueChange = { again = it.take(HousePin.DIGITS); message = null }, label = { Text("Type it again") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth(),
                isError = problem != null, supportingText = problem?.let { { Text(it) } },
            )
            Button(
                enabled = ready,
                onClick = {
                    saving = true
                    val typed = pin
                    scope.launch {
                        // 250000 rounds of hashing: off the main thread.
                        val hash = withContext(Dispatchers.Default) { HousePin.hash(typed) }
                        call("input_text", "set_value", HousePin.ENTITY, JSONObject().put("value", hash))
                        pin = ""; again = ""; saving = false
                        message = "House PIN saved."
                    }
                },
            ) { Text(if (saving) "Saving…" else if (isSet) "Change PIN" else "Set PIN") }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

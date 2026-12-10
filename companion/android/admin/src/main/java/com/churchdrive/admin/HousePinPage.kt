package com.churchdrive.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ui.PanelCard
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.WashField
import com.churchdrive.app.ui.toneColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Set or change the house PIN the entrance panel asks for. Six digits, typed twice. Only the hash is written to Home Assistant
 * (`input_text.house_pin_hash`, see [HousePin]); the PIN itself is never stored, sent or shown again, and cannot be read back.
 * Clive Admin is for administrators only, and this page is only offered to one.
 *
 * It is behind the phone's own check (fingerprint, face, or the screen lock): needed to open the page, again to save a new PIN, and
 * the page locks again when the app goes to the background or the person leaves it.
 */
@Composable
fun HousePinPage(entities: Map<String, EntityState>, call: CallService) {
    val activity = LocalContext.current as? FragmentActivity
    var unlocked by remember { mutableStateOf(false) }
    var lockNote by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf(false) }
    fun unlock() {
        if (activity == null || asking) return
        asking = true
        AppLock.ask(activity, "House PIN", "Check it's you before the House PIN is shown") { r ->
            asking = false
            unlocked = r == LockResult.Passed
            lockNote = when (r) {
                LockResult.Passed -> null
                LockResult.Cancelled -> "Locked. Check it's you to open the House PIN."
                LockResult.Unavailable -> AppLock.problem(activity).ifEmpty { "The phone couldn't check who you are." }
            }
        }
    }
    // Ask as the page opens; lock again when the app goes to the background.
    LaunchedEffect(Unit) { unlock() }
    val owner = LocalContext.current as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) unlocked = false }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }
    if (!unlocked) {
        PanelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("House PIN", style = MaterialTheme.typography.titleMedium)
                Text(
                    lockNote ?: "Check it's you to open the House PIN.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(enabled = !asking && activity != null, onClick = { unlock() }) { Text("Unlock") }
            }
        }
        return
    }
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
    val ready = HousePin.isValid(pin) && pin == again && !saving && helper != null && activity != null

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
            WashField(
                pin, { pin = it.take(HousePin.DIGITS); message = null }, "New PIN (6 digits)", toneColors(Tone.Grey),
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
            WashField(
                again, { again = it.take(HousePin.DIGITS); message = null }, "Type it again", toneColors(Tone.Grey),
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                isError = problem != null,
            )
            problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            Button(
                enabled = ready,
                onClick = {
                    val typed = pin
                    // A fresh check for the change itself, even though the page is open.
                    AppLock.ask(activity!!, if (isSet) "Change House PIN" else "Set House PIN", "Check it's you to save the new PIN") { r ->
                        if (r != LockResult.Passed) { message = "Not saved: the phone didn't confirm it's you."; return@ask }
                        saving = true
                        scope.launch {
                            // 250000 rounds of hashing: off the main thread.
                            val hash = withContext(Dispatchers.Default) { HousePin.hash(typed) }
                            call("input_text", "set_value", HousePin.ENTITY, JSONObject().put("value", hash))
                            pin = ""; again = ""; saving = false
                            message = "House PIN saved."
                        }
                    }
                },
            ) { Text(if (saving) "Saving…" else if (isSet) "Change PIN" else "Set PIN") }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

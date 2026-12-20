package com.churchdrive.app.house

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Where this phone's connection to the house (the one the house's messages and location requests arrive on) has got to. */
sealed interface LinkState {
    /** Notifications are off, so the phone is not listening. */
    object Off : LinkState

    object Connecting : LinkState

    /** Connected and the house accepted the push channel; [since] is when (milliseconds). */
    class Listening(val since: Long) : LinkState

    /** Connected, but the house would not take the push channel; [reason] is what it said. */
    class Refused(val reason: String?) : LinkState

    /** The house did not answer; the app keeps trying. */
    object Down : LinkState

    /** The house did not accept this phone's sign-in. */
    object SignedOut : LinkState
}

enum class LinkLevel { Good, Warn, Bad, Quiet }

object HouseLink {
    private val _state = MutableStateFlow<LinkState>(LinkState.Off)
    val state: StateFlow<LinkState> = _state

    fun set(next: LinkState) {
        _state.value = next
    }

    /** The colour of the dot and the plain sentence shown in Settings; [time] is a time of day such as "11:41". */
    fun words(state: LinkState, time: (Long) -> String): Pair<LinkLevel, String> = when (state) {
        LinkState.Off -> LinkLevel.Quiet to "Off: Notifications is switched off, so the phone is not listening."
        LinkState.Connecting -> LinkLevel.Quiet to "Connecting…"
        is LinkState.Listening -> LinkLevel.Good to "Connected. Listening for the house since ${time(state.since)}."
        is LinkState.Refused ->
            LinkLevel.Bad to "Connected, but the house did not accept the push channel" +
                (state.reason?.let { ": ${it.replace('_', ' ')}" } ?: "") + ". Tap to try again."
        LinkState.Down -> LinkLevel.Warn to "Not connected: the house did not answer. Trying again in 30 seconds."
        LinkState.SignedOut -> LinkLevel.Bad to "Signed out: the house did not accept this phone's sign-in. Tap to try again."
    }
}

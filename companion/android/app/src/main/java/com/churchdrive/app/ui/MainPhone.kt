package com.churchdrive.app.ui

import org.json.JSONObject

/**
 * Whether this phone is the one that says where the person is, from the house's `church_drive/people` answer (or `church_drive/people/main_phone`'s):
 * true when it is the only one of the person's Church Drive phones that does, false when it is not, and null when there is nothing to choose
 * (the person has one Church Drive phone, this phone isn't listed yet, or the login isn't a person). [service] is this phone's notify service.
 */
fun mainPhoneState(answer: Any?, service: String?): Boolean? {
    val a = answer as? JSONObject ?: return null
    val me = a.optString("me").ifBlank { return null }
    val people = a.optJSONArray("people") ?: return null
    val person = (0 until people.length()).mapNotNull { people.optJSONObject(it) }.firstOrNull { it.optString("entity_id") == me } ?: return null
    val phones = person.optJSONArray("phones") ?: return null
    val own = (0 until phones.length()).mapNotNull { phones.optJSONObject(it) }.filter { it.optBoolean("own_app") }
    if (own.size < 2 || service == null) return null
    val mine = own.firstOrNull { it.optString("service") == service } ?: return null
    return mine.optBoolean("tracks") && own.none { it !== mine && it.optBoolean("tracks") }
}

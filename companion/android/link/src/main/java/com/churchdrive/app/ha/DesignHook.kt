package com.churchdrive.app.ha

import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Where the connection hands the shared design Home Assistant has now (`church_drive/design`: revision, files and the small ones inline). Code that uses it (the rules and
 * icons in :core, the entities here) registers a listener under its own key, so the connection never needs to know about screens, and registering again replaces the old one.
 */
object DesignHook {
    private val listeners = ConcurrentHashMap<String, (design: JSONObject, baseUrl: String, token: String) -> Unit>()

    private class Delivery(val design: JSONObject, val baseUrl: String, val token: String)
    @Volatile private var last: Delivery? = null

    /** A listener that arrives after the house has already answered is handed that answer, so a fast connection does not leave it without the design. */
    fun listen(key: String, listener: (design: JSONObject, baseUrl: String, token: String) -> Unit) {
        listeners[key] = listener
        last?.let { d -> runCatching { listener(d.design, d.baseUrl, d.token) } }
    }

    fun deliver(design: JSONObject, baseUrl: String, token: String) {
        last = Delivery(design, baseUrl, token)
        listeners.values.forEach { runCatching { it(design, baseUrl, token) } }
    }
}

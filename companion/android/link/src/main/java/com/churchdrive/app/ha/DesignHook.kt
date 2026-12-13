package com.churchdrive.app.ha

import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Where the connection hands the shared design Home Assistant has now (`church_drive/design`: revision, files and the small ones inline). Code that uses it (the rules and
 * icons in :core, the entities here) registers a listener under its own key, so the connection never needs to know about screens, and registering again replaces the old one.
 */
object DesignHook {
    private val listeners = ConcurrentHashMap<String, (design: JSONObject, baseUrl: String, token: String) -> Unit>()

    fun listen(key: String, listener: (design: JSONObject, baseUrl: String, token: String) -> Unit) { listeners[key] = listener }

    fun deliver(design: JSONObject, baseUrl: String, token: String) { listeners.values.forEach { runCatching { it(design, baseUrl, token) } } }
}

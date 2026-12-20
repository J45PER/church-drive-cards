package com.churchdrive.app.ha

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** A message the house sent to this phone (from `notify.mobile_app_...`). */
data class Push(
    val title: String,
    val message: String,
    val tag: String?,
    val channel: String,
    val actions: List<PushAction> = emptyList(),
    val url: String? = null,
    /** The kind of notification (Church Drive sends it as the group), so the person's choice for it can apply. Null for any other message. */
    val kind: String? = null,
    /** The house asked for it to be loud (a safety alarm). */
    val loud: Boolean = false,
    /** The house asked for it to be quiet (no sound). */
    val quiet: Boolean = false,
    /** The house numbers each notice it sends to this app, so the app can ask for any it missed while offline. 0 when it has none. */
    val seq: Long = 0,
    /** A picture to show on the notification: a house path such as `/api/camera_proxy/camera.front_door_snapshot`. */
    val image: String? = null,
    /** The icon the house chose for this kind of notice, as a spec the app draws (see NoticeIcons); null when it sent none. */
    val icon: String? = null,
)

/** A button on a notification: [id] is what comes back when it is pressed, [title] what it says. */
data class PushAction(val id: String, val title: String, val uri: String? = null)

/** How a post to the phone's webhook went. [Gone] means Home Assistant no longer knows this phone: register again. */
enum class WebhookResult { Ok, Gone, Failed }

/**
 * This app as one of Home Assistant's "mobile app" devices: it registers the phone, reports where it is (so the house
 * knows who is home, at work or out) and receives notifications, the same way the Home Assistant app does.
 */
object MobileApp {
    private val json = "application/json".toMediaType()
    private val http = OkHttpClient()

    /** The registration Home Assistant wants. `push_websocket_channel` lets notifications arrive over the app's own connection. */
    fun registrationBody(deviceId: String, deviceName: String, appVersion: String, osVersion: String, manufacturer: String, model: String): JSONObject =
        JSONObject()
            .put("device_id", deviceId)
            .put("app_id", "com.churchdrive.manager")
            .put("app_name", "Church Drive Manager")
            .put("app_version", appVersion)
            .put("device_name", deviceName)
            .put("manufacturer", manufacturer)
            .put("model", model)
            .put("os_name", "Android")
            .put("os_version", osVersion)
            .put("supports_encryption", false)
            .put("app_data", JSONObject().put("push_websocket_channel", true))

    /** Registers the phone and gives its webhook id, or null (offline, refused). Blocking. */
    fun register(baseUrl: String, accessToken: String, body: JSONObject): String? = runCatching {
        val request = Request.Builder()
            .url(baseUrl.trim().trimEnd('/') + "/api/mobile_app/registrations")
            .header("Authorization", "Bearer $accessToken")
            .post(body.toString().toRequestBody(json))
            .build()
        http.newCall(request).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()).text("webhook_id") else null
        }
    }.getOrNull()

    /** The webhook message for a new position. */
    fun locationBody(latitude: Double, longitude: Double, accuracy: Float?, altitude: Double?, speed: Float?, course: Float?, battery: Int?): JSONObject {
        val data = JSONObject().put("gps", JSONArray().put(latitude).put(longitude))
        if (accuracy != null) data.put("gps_accuracy", accuracy.toDouble().coerceAtLeast(0.0))
        if (altitude != null) data.put("altitude", altitude)
        if (speed != null) data.put("speed", speed.toDouble())
        if (course != null) data.put("course", course.toDouble())
        if (battery != null && battery in 0..100) data.put("battery", battery)
        return JSONObject().put("type", "update_location").put("data", data)
    }

    /** The webhook message that asks the house for its zones (the answer is a list of zone states, among them `zone.home`). */
    fun getZonesBody(): JSONObject = JSONObject().put("type", "get_zones")

    /** Sends a webhook message. The webhook id is its own key, so there's no token. Blocking. */
    fun post(baseUrl: String, webhookId: String, body: JSONObject): WebhookResult = runCatching {
        val request = Request.Builder()
            .url(baseUrl.trim().trimEnd('/') + "/api/webhook/$webhookId")
            .post(body.toString().toRequestBody(json))
            .build()
        http.newCall(request).execute().use { r ->
            when {
                r.isSuccessful -> WebhookResult.Ok
                r.code == 410 || r.code == 404 -> WebhookResult.Gone
                else -> WebhookResult.Failed
            }
        }
    }.getOrElse { WebhookResult.Failed }

    /**
     * Home Assistant's way of taking a notification away: a notice whose message is `clear_notification` and whose tag names the one to
     * remove. It is an order, not words, so it is never shown; the tag (if any) says which notification to cancel.
     */
    fun isClearCommand(push: Push): Boolean = push.message.trim() == "clear_notification"

    /**
     * Home Assistant's way of asking a phone where it is now: a notice whose message is `request_location_update`. An order, not words, so it
     * is never shown; the phone answers with a fresh position (the house sends it when the alarm is turned off by someone who looks away).
     */
    fun isLocateCommand(push: Push): Boolean = push.message.trim() == "request_location_update"

    /** A notification from the push channel's event, or null if it has no words. */
    fun parsePush(event: JSONObject): Push? {
        val message = event.text("message") ?: return null
        val data = event.optJSONObject("data")
        return Push(
            title = event.text("title") ?: "Clive",
            message = message,
            tag = data?.text("tag"),
            url = data?.text("url"),
            channel = data?.text("channel") ?: "house",
            seq = data?.optLong("cd_seq", 0) ?: 0,
            image = data?.text("image"),
            icon = data?.text("icon"),
            kind = data?.text("group")?.takeIf { it != "church-drive" },
            loud = data?.text("priority") == "high" || data?.text("channel") == "alarm_stream",
            quiet = data?.text("importance") == "low" || data?.text("channel")?.contains("quiet", ignoreCase = true) == true,
            // Only the house's own buttons (task Done and Snooze, links, house actions, mute): anything else would have nothing to do here.
            actions = (data?.optJSONArray("actions")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList())
                .mapNotNull { o ->
                    val id = o.text("action")
                    val title = o.text("title")
                    val uri = o.text("uri")
                    if (id != null && title != null && (parseTaskAction(id) != null || parseNoticeButton(id, uri) != null)) PushAction(id, title, uri) else null
                },
        )
    }

    /** The webhook message that tells the house a task button was pressed (it arrives there as the `church_drive_task_action` event). */
    fun taskActionBody(action: TaskAction, kind: String, minutes: Int? = null): JSONObject {
        val event = JSONObject().put("action", kind).put("list", action.todo).put("uid", action.uid).put("who", action.who).put("zone", action.zone)
        if (minutes != null) event.put("minutes", minutes)
        return JSONObject().put("type", "fire_event")
            .put("data", JSONObject().put("event_type", "church_drive_task_action").put("event_data", event))
    }

    /** The webhook message that asks the house to do what a notification button says (it arrives there as the `church_drive_notice_action` event). */
    fun noticeActionBody(verb: String, who: String?): JSONObject =
        JSONObject().put("type", "fire_event")
            .put("data", JSONObject().put("event_type", "church_drive_notice_action")
                .put("event_data", JSONObject().put("action", "CD_$verb").put("who", who ?: "")))

    /** The webhook message that asks the house to send this person a pretend notice of one kind (it arrives there as the `church_drive_notice_test` event). */
    fun noticeTestBody(kind: String, who: String?): JSONObject =
        JSONObject().put("type", "fire_event")
            .put("data", JSONObject().put("event_type", "church_drive_notice_test")
                .put("event_data", JSONObject().put("kind", kind).put("who", who ?: "")))

    /** The webhook message that tells the house this phone's Google push token (it arrives there as the `church_drive_fcm_token` event). */
    fun fcmTokenBody(service: String, token: String): JSONObject =
        JSONObject().put("type", "fire_event")
            .put("data", JSONObject().put("event_type", "church_drive_fcm_token")
                .put("event_data", JSONObject().put("service", service).put("token", token)))

    /** The webhook message that asks the house whether Google push can reach this phone (Church Drive lists those phones on its people sensor). */
    fun pushReachableBody(service: String): JSONObject =
        JSONObject().put("type", "render_template")
            .put("data", JSONObject().put("reachable", JSONObject().put("template", "{{ '${service.removePrefix("notify.")}' in (state_attr('sensor.church_drive_people', 'push') or []) }}")))

    /** Whether the house's answer to [pushReachableBody] says yes. A house that is older, or has no Google key, says no. */
    fun parseReachable(answer: String?): Boolean = runCatching {
        JSONObject(answer.orEmpty()).opt("reachable")?.toString().equals("true", ignoreCase = true)
    }.getOrDefault(false)

    /** Sends a webhook message and gives the house's answer, or null (offline, refused). Blocking. */
    fun ask(baseUrl: String, webhookId: String, body: JSONObject): String? = runCatching {
        val request = Request.Builder()
            .url(baseUrl.trim().trimEnd('/') + "/api/webhook/$webhookId")
            .post(body.toString().toRequestBody(json))
            .build()
        http.newCall(request).execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
    }.getOrNull()

    /** The name of the notify service for a phone, as Home Assistant makes it: `notify.mobile_app_<name>`. */
    fun notifyService(deviceName: String): String =
        "notify.mobile_app_" + deviceName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    /**
     * The name this app registers the phone under: the phone's own name (as the Home Assistant app on it calls itself) with
     * "-CDA" after it, so the two are plainly one phone but not the same name. Without a phone name: the person and the model.
     */
    fun cdaDeviceName(phoneName: String?, personName: String?, model: String): String =
        (phoneName?.trim()?.takeIf { it.isNotEmpty() } ?: deviceName(personName, model)) + "-CDA"

    /**
     * The webhook message that tells the house whether this phone is set up properly: one "problem" sensor on the phone's
     * device, on when something is missing, with each setting and the list of what is missing as its attributes. Sending
     * it again for a sensor that exists updates it, so it is the only message needed.
     */
    fun phoneSetupBody(missing: List<String>, settings: Map<String, Boolean>, appVersion: String): JSONObject {
        val attributes = JSONObject()
        for ((key, value) in settings) attributes.put(key, value)
        attributes.put("missing", JSONArray(missing)).put("app_version", appVersion)
        return JSONObject().put("type", "register_sensor").put(
            "data",
            JSONObject()
                .put("unique_id", "church_drive_phone_setup")
                .put("type", "binary_sensor")
                .put("name", "Church Drive phone setup")
                .put("device_class", "problem")
                .put("entity_category", "diagnostic")
                .put("icon", if (missing.isEmpty()) "mdi:cellphone-check" else "mdi:cellphone-alert")
                .put("state", missing.isNotEmpty())
                .put("attributes", attributes),
        )
    }

    /**
     * Whether this phone is on the home Wi-Fi, as a sensor on its device (re-sent to update). The house needs it AND the location to say someone is
     * Home (`presence_logic.py`). Its name ends "home wifi" so the house can find it; send it only when the app can really tell.
     */
    fun homeWifiBody(onHomeWifi: Boolean): JSONObject = JSONObject().put("type", "register_sensor").put(
        "data",
        JSONObject()
            .put("unique_id", "church_drive_home_wifi")
            .put("type", "binary_sensor")
            .put("name", "Church Drive home wifi")
            .put("entity_category", "diagnostic")
            .put("icon", if (onHomeWifi) "mdi:wifi" else "mdi:wifi-off")
            .put("state", onHomeWifi),
    )

    /** The webhook message that renames this phone in Home Assistant (Home Assistant needs the version and name every time). */
    fun updateRegistrationBody(appVersion: String, deviceName: String, osVersion: String, manufacturer: String, model: String): JSONObject =
        JSONObject().put("type", "update_registration")
            .put("data", JSONObject().put("app_version", appVersion).put("device_name", deviceName)
                .put("manufacturer", manufacturer).put("model", model).put("os_version", osVersion))

    /** The name the phone is registered under: the person's name and the phone's model. */
    fun deviceName(personName: String?, model: String): String =
        listOfNotNull(personName?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }, model.takeIf { it.isNotBlank() })
            .joinToString(" ").ifBlank { "Church Drive phone" }
}

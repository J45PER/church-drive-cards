package com.churchdrive.app.ha

import org.json.JSONObject

/**
 * Where the connection hands the person's Personalisation setting (`church_drive/background/get`, from Home Assistant 1.33.0; an older house answers an error and nothing changes).
 * The design code in :core sets [onSetting] (LiveBackgrounds.load) so the connection never needs to know about screens. The last answer is kept and handed to a listener that
 * arrives later, so an app that connects before its screens are ready does not lose it. [refresh] asks the house again (the connection sets it); apps call it each time they come
 * to the front, so a change made in another app shows within a moment.
 */
object BackgroundHook {
    @Volatile
    private var last: JSONObject? = null

    @Volatile
    var onSetting: ((JSONObject) -> Unit)? = null
        set(value) {
            field = value
            last?.let { l -> value?.invoke(l) }
        }

    @Volatile
    var refresh: (() -> Unit)? = null

    @Volatile
    private var lastPhoto: String? = null

    /** Gets the person's own photo (base64 JPEG) when their avatar is the upload. */
    @Volatile
    var onPhoto: ((String) -> Unit)? = null
        set(value) {
            field = value
            lastPhoto?.let { p -> value?.invoke(p) }
        }

    fun deliverPhoto(base64: String) {
        lastPhoto = base64
        onPhoto?.invoke(base64)
    }

    fun deliver(setting: JSONObject) {
        last = setting
        onSetting?.invoke(setting)
    }
}

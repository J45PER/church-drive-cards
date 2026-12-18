package com.churchdrive.app.ha

import org.json.JSONObject

/**
 * Where the connection hands the person's Background setting (`church_drive/background/get`, from Home Assistant 1.33.0; an older house answers an error and nothing changes).
 * The design code in :core sets [onSetting] (LiveBackgrounds.load) so the connection never needs to know about screens.
 */
object BackgroundHook {
    @Volatile
    var onSetting: ((JSONObject) -> Unit)? = null
}

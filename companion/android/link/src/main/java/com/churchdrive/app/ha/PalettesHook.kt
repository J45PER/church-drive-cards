package com.churchdrive.app.ha

import org.json.JSONObject

/**
 * Where the connection hands the palettes Home Assistant has now (`church_drive/colours`). The design code in :core sets [onPalettes]
 * (LiveColours.load) so the connection never needs to know about colours or screens.
 */
object PalettesHook {
    @Volatile
    var onPalettes: ((JSONObject) -> Unit)? = null
}

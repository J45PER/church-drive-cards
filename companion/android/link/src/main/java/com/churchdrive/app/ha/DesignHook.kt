package com.churchdrive.app.ha

import org.json.JSONObject

/**
 * Where the connection hands the shared design Home Assistant has now (`church_drive/design`: revision, files and the small ones inline). The code in :core
 * sets [onDesign] (LiveRules.load) so the connection never needs to know about rules or screens.
 */
object DesignHook {
    @Volatile
    var onDesign: ((design: JSONObject, baseUrl: String, token: String) -> Unit)? = null
}

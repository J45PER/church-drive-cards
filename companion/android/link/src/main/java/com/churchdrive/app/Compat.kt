package com.churchdrive.app

import org.json.JSONObject

/**
 * What the app and the house say about each other's versions (docs/RELEASE-TRACKS.md, phase 3). The house answers `church_drive/compat` with its own
 * version (`integration`) and the oldest apps version it works with (`min_apps`). This app says the oldest integration it works with
 * ([MIN_INTEGRATION], one for every app because they share one version track). Anything missing or unreadable is "no problem": a notice is only ever
 * shown for a version that was read and is really older, and it can be closed.
 */
object Compat {
    /** The oldest Home Assistant integration (Clive for Home Assistant) these apps work with. */
    const val MIN_INTEGRATION = "1.0.0"

    const val COMMAND = "church_drive/compat"

    /** x.y.z at the start of [text] ("1.0.0", "v1.0.0" or "1.0.0 (123)"), or null. */
    fun parse(text: String?): Triple<Int, Int, Int>? {
        val m = Regex("^\\s*v?(\\d+)\\.(\\d+)\\.(\\d+)").find(text ?: "") ?: return null
        return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }

    /** True only when both versions can be read and [a] is lower than [b]. */
    fun isOlder(a: String?, b: String?): Boolean {
        val x = parse(a) ?: return false
        val y = parse(b) ?: return false
        return compareValuesBy(x, y, { it.first }, { it.second }, { it.third }) < 0
    }

    /**
     * True only when the house names a minimum for [appKey] ("todo", "satellites" or "admin") in `min_by_app` and [appVersion] is below it: the
     * integration has changed something this app can't work without, so its update pop-up has no Later. No reply, no entry for the app, or
     * anything unreadable is false: the update can always wait.
     */
    fun updateRequired(reply: JSONObject?, appKey: String, appVersion: String): Boolean {
        val min = reply?.optJSONObject("min_by_app")?.optString(appKey)?.takeIf { it.isNotEmpty() }
        return isOlder(appVersion, min)
    }

    data class Verdict(val appTooOld: Boolean, val integrationTooOld: Boolean, val integration: String?, val minApps: String?) {
        val anyProblem get() = appTooOld || integrationTooOld
    }

    val NONE = Verdict(false, false, null, null)

    /** The house's [reply] against this app's [appVersion]; no reply or fields that can't be read give [NONE]. */
    fun verdict(reply: JSONObject?, appVersion: String, minIntegration: String = MIN_INTEGRATION): Verdict {
        if (reply == null) return NONE
        val integration = reply.optString("integration").takeIf { it.isNotEmpty() }
        val minApps = reply.optString("min_apps").takeIf { it.isNotEmpty() }
        return Verdict(isOlder(appVersion, minApps), isOlder(integration, minIntegration), integration, minApps)
    }
}

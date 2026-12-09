package com.churchdrive.todo

import android.content.Context

/** The person's choices in this app, kept on the phone. */
class TodoSettings(context: Context) {
    private val prefs = context.getSharedPreferences("church_drive_todo", Context.MODE_PRIVATE)

    /** Finished tasks listed open, instead of folded away until asked for. */
    var showDone: Boolean
        get() = prefs.getBoolean("show_done", false)
        set(v) = prefs.edit().putBoolean("show_done", v).apply()

    /** Open on the page last looked at, instead of always on My to-do. */
    var rememberPage: Boolean
        get() = prefs.getBoolean("remember_page", false)
        set(v) = prefs.edit().putBoolean("remember_page", v).apply()

    /** The number of tasks due today and overdue on the app's icon (off until asked for). */
    var iconCount: Boolean
        get() = prefs.getBoolean("icon_count", false)
        set(v) = prefs.edit().putBoolean("icon_count", v).apply()

    /** The Shopping walk-through has been shown (it starts by itself once, and can be replayed from Settings). */
    var shoppingTourSeen: Boolean
        get() = prefs.getBoolean("shopping_tour_seen", false)
        set(v) = prefs.edit().putBoolean("shopping_tour_seen", v).apply()

    var lastPage: String
        get() = prefs.getString("last_page", null) ?: TodoTab.Home.name
        set(v) = prefs.edit().putString("last_page", v).apply()
}

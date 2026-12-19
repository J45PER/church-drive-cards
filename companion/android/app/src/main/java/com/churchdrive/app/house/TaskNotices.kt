package com.churchdrive.app.house

import android.app.PendingIntent
import android.content.Context
import com.churchdrive.app.TodoLink
import com.churchdrive.app.ui.TodoDeepLink

/**
 * Notices about tasks. The Clive app still sends them (it is the app registered with the house), but they are labelled as
 * Clive Tasks and a tap always opens the Tasks app, on the task, the shopping list or the calendar, when it is on this phone
 * and the person hasn't turned "open the To-Do app" off (then they open in this app as before).
 */
object TaskNotices {
    /** The kinds that belong to the Tasks app: to-dos, bins, shopping and calendar events. */
    val KINDS = setOf("todo_new", "todo_summary", "todo_due", "todo_overdue", "bin_reminder", "shopping_reminder", "shopping_offer", "calendar_event")
    const val LABEL = "Clive Tasks"
    const val COLOUR = 0xFF8498F5.toInt()

    fun isTask(kind: String?): Boolean = kind in KINDS

    /** The Tasks app tab a kind opens when its link names no task (a [com.churchdrive.todo] tab name), or null for Home. */
    fun tabFor(kind: String?): String? = when (kind) {
        "calendar_event" -> "Calendar"
        "shopping_reminder", "shopping_offer" -> "Shopping"
        else -> null
    }

    /** A tap in the Tasks app: null when it can't open (not installed, or turned off), so the caller opens this app instead. */
    fun tapIntent(context: Context, kind: String?, url: String?, code: Int): PendingIntent? {
        if (!isTask(kind) || !TodoLink.preferApp(context)) return null
        val intent = TodoLink.intent(context) ?: return null
        when (val link = parseNoticeLink(url)) {
            is NoticeLink.Task -> intent.putExtra(TodoDeepLink.EXTRA_LIST, link.list).putExtra(TodoDeepLink.EXTRA_UID, link.uid)
            is NoticeLink.Shopping -> {
                if (link.shop) intent.putExtra(TodoDeepLink.EXTRA_SHOP, true) else intent.putExtra(TodoDeepLink.EXTRA_TAB, "Shopping")
            }
            else -> tabFor(kind)?.let { intent.putExtra(TodoDeepLink.EXTRA_TAB, it) }
        }
        val request = code xor (url?.hashCode() ?: 0) xor (kind?.hashCode() ?: 0)
        return PendingIntent.getActivity(context, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

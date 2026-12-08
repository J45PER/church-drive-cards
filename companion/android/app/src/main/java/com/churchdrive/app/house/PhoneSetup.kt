package com.churchdrive.app.house

import android.content.Context

/** One thing the phone must allow for the house to know who is home and to reach them. In the order they are asked. */
enum class SetupStep(val key: String) {
    Notifications("notifications"),
    Location("location"),
    PreciseLocation("precise_location"),
    AlwaysLocation("always_location"),
    Battery("battery"),
    /** Samsung phones only: its own list of apps it puts to sleep, which Android's battery setting does not show. The person says when it is done. */
    SamsungSleep("samsung_sleep"),
}

/** What the phone allows right now, and what the person has switched on in the app. */
data class SetupState(
    val notifyOn: Boolean,
    val canNotify: Boolean,
    val locationOn: Boolean,
    val canLocate: Boolean,
    val precise: Boolean,
    val always: Boolean,
    val batteryFree: Boolean,
    /** This phone is a Samsung (whose own "sleeping apps" list can stop the app even when its battery use is Unrestricted). */
    val samsung: Boolean = false,
    /** The person has said they have been through Samsung's sleeping-apps settings. */
    val samsungDone: Boolean = false,
)

/**
 * The phone's set-up check. The house can only tell who is home if the phone keeps reporting where it is, and Android
 * stops that quietly unless location is precise and "all the time" and the app's battery use is unrestricted, so each of those is
 * asked for, again, whenever one is missing.
 */
object PhoneSetup {
    /** What is not yet right, in the order to ask (location before its refinements: Android asks "all the time" only after "while in use"). */
    fun missing(s: SetupState): List<SetupStep> = buildList {
        if (!s.notifyOn || !s.canNotify) add(SetupStep.Notifications)
        if (!s.locationOn || !s.canLocate) add(SetupStep.Location)
        if (!s.precise) add(SetupStep.PreciseLocation)
        if (!s.always) add(SetupStep.AlwaysLocation)
        if (!s.batteryFree) add(SetupStep.Battery)
        if (s.samsung && !s.samsungDone) add(SetupStep.SamsungSleep)
    }

    /** What the phone allows now. */
    fun read(context: Context, notifyOn: Boolean, locationOn: Boolean) = SetupState(
        notifyOn = notifyOn,
        canNotify = Permissions.canNotify(context),
        locationOn = locationOn,
        canLocate = Permissions.canLocate(context),
        precise = Permissions.canLocatePrecisely(context),
        always = Permissions.canLocateInBackground(context),
        batteryFree = Permissions.batteryUnrestricted(context),
        samsung = Permissions.isSamsung(),
        samsungDone = PhoneSetupStore(context).samsungDone,
    )

    /** The question opens by itself once for each version of the app that finds something missing; the banner stays until it is put right. */
    fun dialogDue(askedVersion: String?, version: String, missing: List<SetupStep>): Boolean =
        missing.isNotEmpty() && askedVersion != version

    /** A step the phone has already been asked once, this time round and still refused: Android won't show its own question again, so send the person to the app's settings. */
    fun needsSettings(asked: Int): Boolean = asked >= 1

    fun title(step: SetupStep): String = when (step) {
        SetupStep.Notifications -> "Allow notifications"
        SetupStep.Location -> "Share your location"
        SetupStep.PreciseLocation -> "Use precise location"
        SetupStep.AlwaysLocation -> "Allow location all the time"
        SetupStep.Battery -> "Don't limit the app's battery use"
        SetupStep.SamsungSleep -> "Keep the app out of Samsung's sleeping apps"
    }

    fun why(step: SetupStep): String = when (step) {
        SetupStep.Notifications -> "So the house can reach you: the doorbell, the alarm, and who has got home."
        SetupStep.Location -> "So the house knows when you are home, at work or out. It is also how the heating knows the house is empty."
        SetupStep.PreciseLocation -> "Approximate location can put you streets away from where you are, so the house gets arrivals and departures wrong. Choose Precise."
        SetupStep.AlwaysLocation -> "Without \"Allow all the time\", Android stops your location updating when the app is closed, and the house thinks you are still wherever you last opened it."
        SetupStep.Battery -> "Set the app's battery use to Unrestricted so Android doesn't put it to sleep and stop the updates."
        SetupStep.SamsungSleep -> "Samsung phones keep their own list of apps they put to sleep, and an app on it stops reporting where you are even with battery use set to Unrestricted. The house then thinks you are still where you last were."
    }

    /** The button that asks for it. */
    fun button(step: SetupStep, needsSettings: Boolean): String = when {
        step == SetupStep.SamsungSleep -> if (needsSettings) "I've done it" else "Open battery settings"
        needsSettings -> "Open settings"
        step == SetupStep.Notifications -> "Allow notifications"
        step == SetupStep.Battery -> "Open battery settings"
        step == SetupStep.AlwaysLocation -> "Allow all the time"
        step == SetupStep.PreciseLocation -> "Allow precise"
        else -> "Allow location"
    }

    /** One line for the banner. */
    fun summary(missing: List<SetupStep>): String = when (missing.size) {
        0 -> "This phone is set up"
        1 -> "One setting needs fixing on this phone: ${short(missing.first())}"
        else -> "${missing.size} settings need fixing on this phone so the house knows where you are"
    }

    private fun short(step: SetupStep): String = when (step) {
        SetupStep.Notifications -> "notifications"
        SetupStep.Location -> "location sharing"
        SetupStep.PreciseLocation -> "precise location"
        SetupStep.AlwaysLocation -> "location all the time"
        SetupStep.Battery -> "battery use"
        SetupStep.SamsungSleep -> "Samsung sleeping apps"
    }

    /** What to tap on the Android screen the button opens: Android does not let an app highlight another app's settings, so the words are given here. */
    fun how(step: SetupStep): String = when (step) {
        SetupStep.Notifications -> "Tap Allow."
        SetupStep.Location -> "Tap Allow while using the app."
        SetupStep.PreciseLocation -> "Turn on Use precise location."
        SetupStep.AlwaysLocation -> "Choose Allow all the time (Settings, Permissions, Location, Church Drive)."
        SetupStep.Battery -> "Set Battery to Unrestricted (Settings, Apps, Church Drive, Battery)."
        SetupStep.SamsungSleep -> "In Battery, open Background usage limits. Turn off Put unused apps to sleep, take Church Drive out of Sleeping apps and Deep sleeping apps, and add it to Never sleeping apps. Then come back and tap I've done it."
    }

    /** The app stops at its set-up page while anything is missing, except for the time the person has put it off. */
    const val MAX_SKIPS = 3
    const val SNOOZE_SHORT_MS = 3_600_000L
    const val SNOOZE_LONG_MS = 8 * 3_600_000L

    fun gateDue(missing: List<SetupStep>, snoozedUntil: Long, nowMs: Long): Boolean = missing.isNotEmpty() && nowMs >= snoozedUntil

    fun skipsLeft(skips: Int): Int = (MAX_SKIPS - skips).coerceAtLeast(0)

    const val DAY_MS = 24 * 3_600_000L

    /** Samsung's own battery screen (Device care), and the plain Android one to fall back on where it is not there. */
    const val SAMSUNG_BATTERY_PACKAGE = "com.samsung.android.lool"
    const val SAMSUNG_BATTERY_ACTIVITY = "com.samsung.android.sm.battery.ui.BatteryActivity"
}

/** What this install remembers about asking: plain preferences, nothing secret. */
class PhoneSetupStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("church_drive_phone_setup", Context.MODE_PRIVATE)

    /** The app version that last opened the set-up question by itself. */
    var askedVersion: String?
        get() = prefs.getString("asked_version", null)
        set(v) = prefs.edit().putString("asked_version", v).apply()

    /** The person has been through Samsung's sleeping-apps settings (the app cannot see them, so it is told). */
    var samsungDone: Boolean
        get() = prefs.getBoolean("samsung_done", false)
        set(v) = prefs.edit().putBoolean("samsung_done", v).apply()

    /** The app version the house was last told this phone is on (so a new version tells it again). */
    var registeredVersion: String?
        get() = prefs.getString("registered_version", null)
        set(v) = prefs.edit().putString("registered_version", v).apply()

    /** The last set-up report sent to the house, and when, so an unchanged one is not sent again for a few hours. */
    var lastReport: String?
        get() = prefs.getString("last_report", null)
        set(v) = prefs.edit().putString("last_report", v).apply()
    var lastReportAt: Long
        get() = prefs.getLong("last_report_at", 0L)
        set(v) = prefs.edit().putLong("last_report_at", v).apply()

    /** How many times the person has put the set-up page off since it last had nothing missing, and until when (epoch ms). */
    var skips: Int
        get() = prefs.getInt("skips", 0)
        set(v) = prefs.edit().putInt("skips", v).apply()
    var snoozedUntil: Long
        get() = prefs.getLong("snoozed_until", 0L)
        set(v) = prefs.edit().putLong("snoozed_until", v).apply()
}

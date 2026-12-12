package com.churchdrive.app.ha

/** What the app knows about its line to the house at one moment: the four things the status pill is drawn from. */
data class LinkStatus(
    val connection: ConnectionState = ConnectionState.Disconnected,
    /** True once Home Assistant has sent every entity's state on the current line. */
    val statesLoaded: Boolean = false,
    /** True while a refresh (pull down, or the app checking its line after being away) waits for an answer. */
    val refreshing: Boolean = false,
    /** Home Assistant told us it is shutting down or starting up, and its entities have not all come back yet. */
    val restarting: Boolean = false,
    /** Home Assistant is up, but Church Drive in it has not loaded yet (it answers "unknown command"): the pill says it is restarting. */
    val integrationLoading: Boolean = false,
    /** Home Assistant announced an update (`sensor.church_drive_update` says "planned"), so being unreachable is expected. */
    val updatePlanned: Boolean = false,
    /** The line has dropped since that update was announced: the house is installing or restarting, so on its way back the pill says restarting. */
    val updateDropped: Boolean = false,
)

/** What the pill at the top of every Church Drive app says. */
enum class PillKind { None, Connecting, Updating, NoConnection, Restarting, HaUpdating }

/** How long the line may be down before "Connecting" turns into "No connection" (a short blip is not worth a warning). */
const val NO_CONNECTION_AFTER_MS = 6_000L

/**
 * Which pill the line calls for. [offlineForMs] is how long the line has been down (0 while it is up).
 * A failed sign-in has its own screen, so it shows no pill. Restarting wins over No connection: when the house said it was restarting,
 * being unreachable is expected, and the pill should say so rather than alarm. A planned update says "Home Assistant updating" while the house is
 * down (or while it is still up and the update has been announced); once it answers again it says restarting until its entities have settled
 * ([SettleTracker]), which the client signals by clearing [LinkStatus.restarting] and [LinkStatus.updatePlanned].
 */
fun pillKind(s: LinkStatus, offlineForMs: Long): PillKind = when {
    s.connection == ConnectionState.AuthFailed -> PillKind.None
    s.updatePlanned && (s.connection != ConnectionState.Connected || !s.updateDropped) -> PillKind.HaUpdating
    s.integrationLoading && s.connection == ConnectionState.Connected -> PillKind.Restarting
    s.restarting || (s.updatePlanned && s.updateDropped) -> PillKind.Restarting
    s.connection != ConnectionState.Connected -> if (offlineForMs >= NO_CONNECTION_AFTER_MS) PillKind.NoConnection else PillKind.Connecting
    !s.statesLoaded || s.refreshing -> PillKind.Updating
    else -> PillKind.None
}

/** How long the number of unavailable entities must stay the same before a restart counts as over. */
const val SETTLE_STEADY_MS = 30_000L

/** The longest the pill waits for a restart to settle, so it can never stick. */
const val SETTLE_CAP_MS = 180_000L

/**
 * Whether a restart has settled: the number of unavailable entities has stopped changing for [SETTLE_STEADY_MS], or [SETTLE_CAP_MS] has passed since
 * [startMs]. It is not "until none are unavailable": a device that is switched off is unavailable for good, and waiting for zero would never end.
 */
class SettleTracker(private val startMs: Long) {
    private var last = -1
    private var changedAt = startMs

    fun settled(unavailable: Int, nowMs: Long, ready: Boolean = true): Boolean {
        if (unavailable != last) {
            last = unavailable
            changedAt = nowMs
        }
        return (ready && nowMs - changedAt >= SETTLE_STEADY_MS) || nowMs - startMs >= SETTLE_CAP_MS
    }
}

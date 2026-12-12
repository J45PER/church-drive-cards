package com.churchdrive.app

import com.churchdrive.app.ha.ConnectionState
import com.churchdrive.app.ha.LinkStatus
import com.churchdrive.app.ha.NO_CONNECTION_AFTER_MS
import com.churchdrive.app.ha.PillKind
import com.churchdrive.app.ha.SETTLE_CAP_MS
import com.churchdrive.app.ha.SettleTracker
import com.churchdrive.app.ha.pillKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkStatusTest {
    private val up = LinkStatus(ConnectionState.Connected, statesLoaded = true)

    @Test fun settledLineShowsNoPill() = assertEquals(PillKind.None, pillKind(up, 0))

    @Test fun connectingThenNoConnection() {
        val down = LinkStatus(ConnectionState.Connecting)
        assertEquals(PillKind.Connecting, pillKind(down, 0))
        assertEquals(PillKind.Connecting, pillKind(down, NO_CONNECTION_AFTER_MS - 1))
        assertEquals(PillKind.NoConnection, pillKind(down, NO_CONNECTION_AFTER_MS))
        assertEquals(PillKind.NoConnection, pillKind(LinkStatus(ConnectionState.Disconnected), NO_CONNECTION_AFTER_MS))
    }

    @Test fun updatingWhileStatesLoadOrRefreshing() {
        assertEquals(PillKind.Updating, pillKind(up.copy(statesLoaded = false), 0))
        assertEquals(PillKind.Updating, pillKind(up.copy(refreshing = true), 0))
    }

    @Test fun restartingStaysUntilChurchDriveHasLoaded() {
        assertEquals(PillKind.Restarting, pillKind(up.copy(integrationLoading = true), 0))
        assertEquals(PillKind.None, pillKind(up.copy(integrationLoading = false), 0))
        assertEquals(PillKind.None, pillKind(LinkStatus(ConnectionState.AuthFailed, integrationLoading = true), 0))
    }

    @Test fun restartingBeatsNoConnectionAndLastsUntilItemsLoad() {
        val down = LinkStatus(ConnectionState.Disconnected, restarting = true)
        assertEquals(PillKind.Restarting, pillKind(down, NO_CONNECTION_AFTER_MS * 5))
        assertEquals(PillKind.Restarting, pillKind(up.copy(statesLoaded = false, restarting = true), 0))
        // Back and loaded but not settled: it keeps saying so until the client clears the flag (see SettleTracker).
        assertEquals(PillKind.Restarting, pillKind(up.copy(restarting = true), 0))
        assertEquals(PillKind.None, pillKind(up.copy(restarting = false), 0))
    }

    @Test fun plannedUpdateSaysUpdatingWhileDownThenRestartingUntilSettled() {
        val planned = LinkStatus(ConnectionState.Disconnected, updatePlanned = true, updateDropped = true)
        assertEquals(PillKind.HaUpdating, pillKind(planned, NO_CONNECTION_AFTER_MS * 5))
        assertEquals(PillKind.HaUpdating, pillKind(planned.copy(connection = ConnectionState.Connecting), 0))
        // Still up and announced (installing, before the restart).
        assertEquals(PillKind.HaUpdating, pillKind(up.copy(updatePlanned = true), 0))
        // Back after the drop: restarting until the client says it has settled.
        assertEquals(PillKind.Restarting, pillKind(up.copy(updatePlanned = true, updateDropped = true), 0))
        assertEquals(PillKind.None, pillKind(up.copy(updatePlanned = false, updateDropped = true), 0))
        // An unplanned drop still says no connection.
        assertEquals(PillKind.NoConnection, pillKind(LinkStatus(ConnectionState.Disconnected), NO_CONNECTION_AFTER_MS))
        assertEquals(PillKind.None, pillKind(LinkStatus(ConnectionState.AuthFailed, updatePlanned = true), 0))
    }

    @Test fun restartSettlesWhenTheUnavailableCountStopsChangingNotWhenItReachesZero() {
        val t = SettleTracker(0)
        assertEquals(false, t.settled(40, 1_000))
        assertEquals(false, t.settled(25, 5_000))
        assertEquals(false, t.settled(25, 34_999))
        assertEquals(true, t.settled(25, 35_000))
    }

    @Test fun aChangeRestartsTheSteadyTimeAndTheCapStopsItSticking() {
        val t = SettleTracker(0)
        t.settled(10, 1_000)
        assertEquals(false, t.settled(9, 20_000))
        assertEquals(false, t.settled(9, 49_999))
        val busy = SettleTracker(0)
        var now = 0L
        var n = 100
        while (now < SETTLE_CAP_MS - 1_000) { now += 1_000; n--; assertEquals(false, busy.settled(n, now)) }
        assertEquals(true, busy.settled(n - 1, SETTLE_CAP_MS))
    }

    @Test fun restartDoesNotSettleWhileChurchDriveIsStillLoading() {
        val t = SettleTracker(0)
        assertEquals(false, t.settled(25, 1_000, ready = false))
        assertEquals(false, t.settled(25, 60_000, ready = false))
        assertEquals(true, t.settled(25, 61_000, ready = true))
        // A house that never answers still ends at the cap.
        assertEquals(true, SettleTracker(0).settled(25, SETTLE_CAP_MS, ready = false))
    }

    @Test fun failedSignInHasItsOwnScreen() {
        assertEquals(PillKind.None, pillKind(LinkStatus(ConnectionState.AuthFailed, restarting = true), 99_000))
    }
}

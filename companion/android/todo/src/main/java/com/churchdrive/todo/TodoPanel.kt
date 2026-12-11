package com.churchdrive.todo

import com.churchdrive.app.ui.PanelSwitchRow
import com.churchdrive.app.ui.SidebarAboutPage
import com.churchdrive.app.ui.SignOutCard
import com.churchdrive.app.ui.OpenChurchDriveCard
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.unit.Dp
import com.churchdrive.app.ui.sidebarParent
import com.churchdrive.app.ui.SidebarHost
import com.churchdrive.app.ui.PageColumn
import com.churchdrive.app.ui.SidebarListPage
import com.churchdrive.app.ui.SidebarSubPage
import com.churchdrive.app.ui.PanelTitle
import com.churchdrive.app.ui.PanelRow
import com.churchdrive.app.ui.PanelCard
import com.churchdrive.app.ui.CdVectors

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.churchdrive.app.UpdateCheck

private fun openChurchDrive(context: Context): Boolean = ChurchDriveLink.open(context)

/**
 * The account panel, laid out like the main Church Drive app's: it slides in from the right over the app, from the person's
 * initial. It holds Settings, About and Sign out; Settings and About slide in over it. Back goes back one step.
 */
@Composable
fun TodoPanel(panel: String?, onPanel: (String?) -> Unit, vm: TodoModel, acrylic: HazeState? = null, bottomInset: Dp = 0.dp) {
    SidebarHost(panel, onPanel, acrylic, bottomInset) { which ->
        when (which) {
            "settings" -> SettingsPage(vm, onClose = { onPanel(null) }) { onPanel(sidebarParent(which)) }
            "about" -> AboutPage(vm) { onPanel(sidebarParent(which)) }
            "aisles" -> AislesPage(vm) { onPanel(sidebarParent(which)) }
            else -> AccountPage(vm, onClose = { onPanel(null) }, onOpen = onPanel)
        }
    }
}

@Composable
private fun AccountPage(vm: TodoModel, onClose: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    SidebarListPage(vm.personName, if (vm.borrowed) "Signed in through Church Drive" else "Church Drive To-Do", onClose) {
        OpenChurchDriveCard { openChurchDrive(context) }
        PanelCard {
            PanelRow(CdVectors.Cog, "Settings", onClick = { onOpen("settings") }, leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_cog_outline), contentDescription = null) })
            PanelRow(CdVectors.Cart, "Shopping aisles", onClick = { onOpen("aisles") })
            PanelRow(CdVectors.Info, "About", onClick = { onOpen("about") })
        }
        SignOutCard(vm.borrowed) { onClose(); vm.signOut() }
    }
}

@Composable
private fun SettingsPage(vm: TodoModel, onClose: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    SidebarSubPage("Settings", onBack) {
        PanelCard {
            PanelRow(
                CdVectors.Chat, "Notifications",
                // Reminders, the doorbell and alarms are all delivered to the phone by the Church Drive app (including Google push), once; this
                // app never posts its own, so there is nothing to switch on or off here and no second copy to arrive.
                "Task reminders and alerts from the house come through the Church Drive app, which also sets up Google push. Tap to open it and choose what you get.",
                leading = { Icon(painterResource(com.churchdrive.core.R.drawable.cd_clive_chat), contentDescription = null) },
                onClick = { openChurchDrive(context) },
            )
        }
        PanelCard {
            PanelSwitchRow(
                CdVectors.Todo, "Show finished tasks",
                "Keep each list's Done section open, instead of folded away until you ask for it.",
                checked = vm.showDone, onChange = { vm.changeShowDone(it) },
            )
            val askBadge = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> vm.changeIconCount(ok) }
            val context = androidx.compose.ui.platform.LocalContext.current
            PanelSwitchRow(
                CdVectors.Todo, "Number on the app icon",
                "Shows how many tasks are due today or overdue on the icon. It updates when the app reads your lists.",
                checked = vm.iconCount,
                onChange = { on ->
                    if (on && !TaskBadge.canPost(context)) askBadge.launch(android.Manifest.permission.POST_NOTIFICATIONS) else vm.changeIconCount(on)
                },
            )
            PanelSwitchRow(
                CdVectors.Eye, "Open on the page I left",
                "When this is off, the app always opens on My to-do.",
                checked = vm.rememberPage, onChange = { vm.changeRememberPage(it) },
            )
        }
        PanelCard {
            PanelRow(
                CdVectors.Cart, "Shopping walk-through",
                "A quick tour of the shopping list: adding items, ticking them off and planning a trip. Tap to play it again.",
                onClick = { onClose(); vm.startShoppingTour() },
            )
        }
    }
}

@Composable
private fun AboutPage(vm: TodoModel, onBack: () -> Unit) {
    SidebarAboutPage(
        version = BuildConfig.VERSION_NAME,
        houseApi = vm.api,
        onBack = onBack,
        play = BuildConfig.PLAY,
        testBuildNote = "",
        updateAvailable = vm.updateAvailable,
        onCheckUpdate = { then -> vm.checkForUpdate(then) },
        apkUrl = UpdateCheck.TODO_APK_URL,
        showCertificate = false,
    )
}

package com.churchdrive.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.Registry
import com.churchdrive.app.ui.CameraLinksPage
import com.churchdrive.app.ui.DeviceHealthCard
import com.churchdrive.app.ui.PeopleStatusCard
import com.churchdrive.app.ui.WatchSettingsPage
import com.churchdrive.app.ui.HeadingCard
import com.churchdrive.app.ui.HouseTasksCard
import com.churchdrive.app.ui.IconStylesPage
import com.churchdrive.app.ui.LocationsPage
import com.churchdrive.app.ui.MarkdownCard
import com.churchdrive.app.ui.NotificationsPage
import com.churchdrive.app.ui.SettingsEntitiesCard
import com.churchdrive.app.ui.Tone
import com.churchdrive.app.ui.ToneCard
import com.churchdrive.app.ui.toneFromColour
import org.json.JSONArray
import org.json.JSONObject

/** One card of a Manager section: its type (such as `custom:notifications-card`) and its whole config. */
data class ManagerCard(val type: String, val config: JSONObject)

/** One section of the Manager (People, Locations, Notifications and so on), as the house's Manager dashboard describes it. */
data class ManagerSection(val title: String, val icon: String?, val color: String?, val cards: List<ManagerCard>, val summary: String? = null)

object ManagerSections {
    /** Reads the sections of the Manager dashboard: every Section Panel in it, with its cards (a stack's cards taken out of it). */
    fun parse(config: JSONObject): List<ManagerSection> {
        val found = mutableListOf<JSONObject>()
        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> if (node.optString("type") == "custom:section-panel-card") found += node else node.keys().forEach { walk(node.opt(it)) }
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i))
            }
        }
        walk(config.optJSONArray("views"))
        return found.map { p ->
            ManagerSection(
                title = p.optString("title"), icon = p.optString("icon").takeIf { it.isNotBlank() }, color = p.optString("color").takeIf { it.isNotBlank() },
                cards = cards(p.opt("cards")), summary = p.optString("summary").takeIf { it.isNotBlank() },
            )
        }.filter { it.title.isNotBlank() }
    }

    /** The page header of a view (`header_content` set to lines, with its `header_lines`): the object that holds them, or null. */
    fun header(node: Any?): JSONObject? {
        when (node) {
            is JSONObject -> {
                if (node.optString("header_content") == "lines") return node
                for (key in node.keys()) header(node.opt(key))?.let { return it }
            }
            is JSONArray -> for (i in 0 until node.length()) header(node.opt(i))?.let { return it }
        }
        return null
    }

    private fun cards(node: Any?): List<ManagerCard> {
        val a = node as? JSONArray ?: return emptyList()
        val out = mutableListOf<ManagerCard>()
        for (i in 0 until a.length()) {
            val c = a.optJSONObject(i) ?: continue
            val type = c.optString("type")
            if (type == "vertical-stack" || type == "horizontal-stack" || type == "grid") out += cards(c.opt("cards"))
            else if (type.isNotEmpty()) out += ManagerCard(type, c)
        }
        return out
    }

    /** Whether Clive Admin can draw every card of [section] itself (the others are opened in the Church Drive app for now). */
    fun builtHere(section: ManagerSection): Boolean = section.cards.all { it.type in BUILT }

    /** Sections left out of Clive Admin on purpose (decided with Jamie): Locations and Icons are not needed in the app for now. */
    private val LEFT_OUT = setOf(
        "custom:zone-map-card", "custom:icon-styles-card",
        // Alarm lights are on the Manager website and in Home Assistant only, not in the apps.
        "custom:alarm-lights-card",
    )

    /** The sections Clive Admin lists: all but those left out on purpose. */
    fun forAdmin(sections: List<ManagerSection>): List<ManagerSection> = sections.filter { s -> s.cards.isEmpty() || s.cards.any { it.type !in LEFT_OUT } }

    /** The sections that have a page of their own in the side panel, so they are not on the Manager page. */
    private val OWN_PAGE = mapOf(
        "custom:device-health-card" to "health",
        "custom:watch-settings-card" to "watch",
        "custom:notifications-card" to "notifications",
        "custom:camera-links-card" to "cameras",
        "custom:people-manager-card" to "people",
    )

    /** Which side-panel page (`health`, `watch`, `notifications`, `cameras` or `people`) a section lives on, or null when it is on the Manager page. */
    fun ownPage(section: ManagerSection): String? = section.cards.firstNotNullOfOrNull { OWN_PAGE[it.type] }

    /** The sections on the Manager page: all of them but those with a page of their own or a card on Home. */
    fun forManagerPage(sections: List<ManagerSection>): List<ManagerSection> =
        forAdmin(sections).filter { ownPage(it) == null && !onHome(it) }

    /** Sections that are a card on the Home page instead (Who's home), so the Manager page does not list them too. */
    fun onHome(section: ManagerSection): Boolean = section.cards.isNotEmpty() && section.cards.all { it.type == "custom:people-card" }

    /** The section a side-panel page ([ownPage]) shows, or null while the dashboard has not been read. */
    fun forPage(sections: List<ManagerSection>, page: String): ManagerSection? = sections.firstOrNull { ownPage(it) == page }

    /**
     * A section's cards as the page draws them: a heading directly above an entities list becomes that card's own title.
     */
    fun pageCards(cards: List<ManagerCard>): List<ManagerCard> {
        val out = mutableListOf<ManagerCard>()
        var i = 0
        while (i < cards.size) {
            val c = cards[i]
            val next = cards.getOrNull(i + 1)
            if (c.type == "heading" && next != null && next.type == "entities") {
                val merged = JSONObject(next.config.toString()).put("title", c.config.optString("heading"))
                out += ManagerCard("entities", merged)
                i += 2
            } else {
                out += c
                i++
            }
        }
        return out
    }

    /** The card types Clive Admin draws itself. */
    val BUILT = setOf(
        "custom:notifications-card", "custom:zone-map-card", "custom:camera-links-card", "custom:icon-styles-card",
        "heading", "markdown", "entities", "custom:house-tasks-card", "custom:auto-entities", "todo-list",
        "custom:people-card", "custom:watch-settings-card", "custom:device-health-card", "custom:people-manager-card", "custom:approvals-settings-card",
    )
}

/** The Manager page: every section that has no page of its own, each in a panel that folds away. */
@Composable
fun ManagerPage(sections: List<ManagerSection>, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    if (sections.isEmpty()) {
        com.churchdrive.app.ui.LoadingNote("Loading this page from Home Assistant…")
        return
    }
    sections.forEach { section ->
        val tone = toneFromColour(section.color) ?: Tone.Grey
        com.churchdrive.app.ui.SectionPanel(
            section.title, iconName = section.icon, tone = tone,
            summary = com.churchdrive.app.ui.rememberTemplate(section.summary), collapsible = true,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(com.churchdrive.app.ui.LocalPanelTone provides tone) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ManagerSections.pageCards(section.cards).forEach { card ->
                        ManagerCardView(card, entities, registry, call)
                    }
                }
            }
        }
    }
}

/** A section's cards. A card Clive Admin does not draw yet says so and points to the Church Drive app, which has it. */
@Composable
fun ManagerSectionContent(section: ManagerSection, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    androidx.compose.runtime.CompositionLocalProvider(com.churchdrive.app.ui.LocalPanelTone provides (toneFromColour(section.color) ?: Tone.Grey)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            section.cards.forEach { ManagerCardView(it, entities, registry, call) }
        }
    }
}

@Composable
internal fun ManagerCardView(card: ManagerCard, entities: Map<String, EntityState>, registry: Registry, call: CallService) {
    when (card.type) {
        "custom:notifications-card" -> NotificationsPage(entities)
        "custom:zone-map-card" -> LocationsPage(entities)
        "custom:camera-links-card" -> CameraLinksPage(entities)
        "custom:people-manager-card" -> com.churchdrive.app.ui.PeoplePage(entities, registry)
        // The Automatic to-dos panel: a list for each person, the shared list, then the jobs the house made, as in the Church Drive app.
        "custom:auto-entities" -> com.churchdrive.app.ui.PeopleListsCard(entities, call)
        "todo-list" -> com.churchdrive.app.ui.TaskListCard(card.config, entities, call)
        "custom:icon-styles-card" -> IconStylesPage()
        "heading" -> HeadingCard(card.config)
        "markdown" -> MarkdownCard(card.config)
        "entities" -> SettingsEntitiesCard(card.config, entities, call)
        "custom:house-tasks-card" -> HouseTasksCard(card.config, entities)
        "custom:people-card" -> PeopleStatusCard(entities, registry)
        "custom:watch-settings-card" -> WatchSettingsPage(entities)
        "custom:approvals-settings-card" -> com.churchdrive.app.ui.ApprovalsSettingsPage()
        "custom:device-health-card" -> DeviceHealthCard(card.config, entities, call)
        else -> NotHereYet()
    }
}

/** The Manager website: where the parts Clive Admin does not draw yet are. */
private const val MANAGER_SITE = "https://church-drive-smart-home.web.app"

@Composable
private fun NotHereYet() {
    val context = LocalContext.current
    ToneCard(Tone.Grey, onClick = {
        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(MANAGER_SITE)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }) { ink, soft ->
        Text("Not in Clive Admin yet", style = MaterialTheme.typography.titleMedium, color = ink)
        Text("This part is on the Manager website (and, for some, in the Church Drive app): tap to open the website.", style = MaterialTheme.typography.bodyMedium, color = soft)
    }
}

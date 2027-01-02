package com.churchdrive.app.ui

// AN EXCERPT of the app (not a whole-file copy), kept as close to verbatim as possible so the Entrance panel draws the app's own light pill:
//  - LightPill, SECURITY_*, securityLabelled, brightnessPct, COLOUR_MODES: from app/src/main/java/com/churchdrive/app/ui/Lights.kt
//  - EntityState.list: from core/src/main/java/com/churchdrive/app/ui/ManagerMore.kt
//  - colourSource, isSegmentGroup: from app/src/main/java/com/churchdrive/app/ui/LightSettings.kt
// Removed on purpose (the panel has no light settings page): the `scenes` parameter, press-and-hold to open LightSettings and its LightHoldHint.
//  - the two HaIcon calls became the `icon` parameter: HaIcon needs the app's whole icon set (7.5 MB of assets, CdCommon, MdiAll, SimpleIcons), which the panel does not carry.
// Everything else is the original code. To change the design, change the original and re-excerpt.

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchdrive.app.ha.CallService
import com.churchdrive.app.ha.EntityState
import com.churchdrive.app.ha.data
import kotlin.math.roundToInt

private const val SECURITY_ACTIVE = "input_boolean.clive_away_lights_active"
private val SECURITY_LABELS = setOf("away_security_light", "away_tv_simulation")
private fun securityLabelled(registry: com.churchdrive.app.ha.Registry, id: String) = registry.labelsOf(id).any { it in SECURITY_LABELS }

/**
 * The dashboard's combined control: a pill filled to the light's brightness and tinted with its live
 * colour. The button at its end switches the light on or off; drag across the slider (only while on) to set brightness.
 * [name] is the title, or the light's own name when null.
 */
@Composable
fun LightPill(
    light: EntityState?,
    entityId: String,
    name: String?,
    tone: ToneColors,
    call: CallService,
    modifier: Modifier = Modifier,
    entities: Map<String, EntityState>? = null,
    /** For a room: its lights. The room's own colour is the group's last one, which lingers after a room turns to plain white or has only switches on, so the pill takes the colour of a light that is on and showing one, else the theme. */
    tintFrom: List<String>? = null,
    pillHeight: androidx.compose.ui.unit.Dp = Ui.TallTileHeight,
    /** Draws an icon: the light's own icon name (null for the default bulb), or the power icon when [power] is true. Replaces the app's HaIcon. */
    icon: @Composable (name: String?, power: Boolean, tint: Color, size: androidx.compose.ui.unit.Dp) -> Unit,
) {
    // A room with a ring of segments (the Cloakroom's Govee) is one device: its own light stands for it, so a tap sends one command, not one per segment.
    val group = light
    val light = colourSource(group, entities)
    val dev = light?.entityId ?: entityId
    val on = light?.state == "on"
    val dimmable = light?.dimmable() == true
    val pct = if (on) brightnessPct(light) else 0
    var drag by remember(pct) { mutableStateOf<Float?>(null) }
    // What you just asked for shows at once; the light's own report replaces it when it arrives.
    val askedLevel = rememberPending<Float>(pct)
    val askedOn = rememberPending<Boolean>(on)
    val shownOn = askedOn.value(on)
    var widthPx by remember { mutableIntStateOf(1) }
    var pressedAt by remember { mutableStateOf(0L) }
    val dragged = drag ?: askedLevel.asked ?: (pct / 100f)
    val rgb = if (tintFrom != null && entities != null) {
        tintFrom.firstNotNullOfOrNull { id -> entities[id]?.takeIf { it.state == "on" && it.str("color_mode") in COLOUR_MODES }?.rgb() }
    } else colourSource(light, entities)?.rgb()
    // Away "security mode": the lights Clive keeps on (or flickers like a television) while the house is empty are labelled, and show a steady full bar in the
    // Armed Home blue with the words Security mode, not every colour they pass through.
    val registry = LocalRegistry.current
    val security = on && entities?.get(SECURITY_ACTIVE)?.state == "on" &&
        (securityLabelled(registry, entityId) || group?.list("entity_id").orEmpty().any { securityLabelled(registry, it) })
    val tint = if (security) toneColors(Tone.AlarmHome).accent else if (shownOn && rgb != null) Color(rgb[0], rgb[1], rgb[2]) else tone.accent
    val shown = if (security) 1f else dragged
    val shape = RoundedCornerShape(18.dp)
    val status = when {
        light == null -> "Loading…"
        !light.available -> "Unavailable"
        security -> "Security mode"
        drag != null || (shownOn && askedLevel.asked != null) -> "${(shown * 100).roundToInt()}%"
        !shownOn -> "Off"
        dimmable -> "$pct%"
        else -> "On"
    }

    // The slider moves in the same steps as the light's own page: 1%, then 5% to 100%.
    fun level(x: Float) = snapBrightness((x / widthPx).coerceIn(0f, 1f)) / 100f

    // The right-hand end is its own power button; the slider beside it only responds while the light is on (holding it still opens the light's settings).
    Row(modifier = modifier.fillMaxWidth().height(pillHeight), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(tone.onContainer.copy(alpha = if (on) 0.10f else 0.06f))
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(entityId, light?.available, on) {
                detectTapGestures(
                    onPress = { pressedAt = System.currentTimeMillis(); tryAwaitRelease() },
                )
            }
            .pointerInput(entityId, dimmable, on) {
                if (dimmable && on) {
                    detectHorizontalDragGestures(
                        onDragStart = { drag = level(it.x) },
                        onDragEnd = {
                            drag?.let { askedLevel.ask(it); call("light", "turn_on", dev, data("brightness_pct" to snapBrightness(it))) }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = level(change.position.x) }
                }
            },
    ) {
        if (shownOn || drag != null) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(tint.copy(alpha = 0.45f)))
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            icon((group ?: light)?.str("icon"), false, if (shownOn) tint else tone.onContainer.copy(alpha = 0.55f), 26.dp)
            Text(
                name ?: light?.friendlyName ?: entityId,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                // Its own text colour: the card it sits in (a zone's purple, say) is not readable over the light's colour.
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    Box(
        Modifier.size(pillHeight).clip(shape)
            .background(if (shownOn) tint else tone.onContainer.copy(alpha = 0.14f))
            .clickable(enabled = light?.available == true, onClickLabel = if (shownOn) "Turn off" else "Turn on") {
                askedOn.ask(!shownOn)
                call("light", if (shownOn) "turn_off" else "turn_on", dev, data())
            },
        contentAlignment = Alignment.Center,
    ) {
        icon(null, true, if (shownOn) tone.onAccent else MaterialTheme.colorScheme.onSurface, 26.dp)
    }
    }
}

private fun brightnessPct(light: EntityState?): Int =
    ((light?.num("brightness") ?: 255.0) / 255.0 * 100).roundToInt().coerceIn(1, 100)

private val COLOUR_MODES = setOf("hs", "rgb", "rgbw", "rgbww", "xy")

/**
 * The light to take a fitting's colour from. A room's group light shows whichever of its lights reported last, and for a Govee fitting that is often a
 * segment of the ring (red, say) while the main light is white, so a group with a ring takes the colour of its main light.
 */
internal fun colourSource(light: EntityState?, entities: Map<String, EntityState>?): EntityState? {
    if (light == null || entities == null) return light
    val members = light.lightMembers().mapNotNull { entities[it] }
    if (members.size < 2 || members.none { isSegmentGroup(it) }) return light
    return members.firstOrNull { !isSegmentGroup(it) && it.state == "on" } ?: members.firstOrNull { !isSegmentGroup(it) } ?: light
}


/** A group made of a ring's segments (Govee's backlight): one light with a colour per piece, so it is edited as one light. */
internal fun isSegmentGroup(light: EntityState): Boolean = light.lightMembers().let { m -> m.size > 1 && m.all { "_segment_" in it } }

/** A list attribute such as `preset_modes`, as text. */
fun EntityState.list(key: String): List<String> {
    val a = attributes.optJSONArray(key) ?: return emptyList()
    return (0 until a.length()).filter { !a.isNull(it) }.map { a.optString(it) }.filter { it.isNotBlank() }
}

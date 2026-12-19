package com.churchdrive.app.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.churchdrive.uikit.BarSlider

/** One design's thumbnail: the same drawing as the page background, small, on the tile's wash (the chosen one on a see-through wash of the strong colour, the pattern a little clearer). */
@Composable
internal fun DesignTile(name: String, design: BackgroundDesign?, selected: Boolean, tone: ToneColors, onClick: () -> Unit, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paths = rememberBackgroundPaths(design?.phone)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(18.dp))
                .background(if (selected) tone.accent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                .clickable(onClickLabel = name, onClick = onClick).semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            if (design != null) Canvas(Modifier.matchParentSize()) { drawBackgroundArt(design.phone, paths, ink, (if (selected) 0.07f else 0.03f) / design.phone.maxOpacity) }
            else CentredText("Off", ink, Ui.TileText)
        }
        CentredText(name, MaterialTheme.colorScheme.onSurface, Ui.TileTextStacked)
    }
}

/**
 * The Background page (sidebar, docs/BACKGROUNDS.md): a page design (one of eleven, or Off), where the wash of colour comes from, and how strong each is. Every change
 * shows at once on the page behind and is kept in the house against the person, so it follows them into every app, the dashboard and the Manager website.
 */
@Composable
fun BackgroundPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val api = LocalHaApi.current
    UsesBackgroundTone(Tone.Indigo)
    val s = LiveBackgrounds.setting.value
    val designs = LiveBackgrounds.designs.value
    val tone = toneColors(Tone.Indigo)
    val ink = MaterialTheme.colorScheme.onSurface
    fun change(next: BackgroundSetting) { if (api != null) LiveBackgrounds.save(context, api, next) else LiveBackgrounds.setting.value = next }
    SidebarSubPage("Personalisation", onBack) {
        PanelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CentredText("Design", ink, Ui.TileText)
                // Off and the eleven designs, four to a row.
                val items: List<BackgroundDesign?> = listOf<BackgroundDesign?>(null) + designs
                items.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                        row.forEach { d ->
                            DesignTile(d?.name ?: "Off", d, (d?.id ?: "none") == s.design, tone, { change(s.copy(design = d?.id ?: "none")) }, Modifier.weight(1f))
                        }
                        repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
                if (designs.isEmpty()) CentredText("The designs arrive from the house when it next connects.", ink.copy(alpha = 0.7f), Ui.TileTextStacked)
            }
        }
        ProfilePictureCard(s, tone)
        PanelCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CentredText("Colour", ink, Ui.TileText)
                TileRow(BackgroundSetting.SOURCES.map { (id, label) -> TileItem("", label, s.source == id) { change(s.copy(source = id)) } }, tone, ink, perRow = 2)
                if (s.source == "sample") {
                    BackgroundSetting.SAMPLES.chunked(5).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                            row.forEach { name ->
                                val picked = s.sample == name
                                Box(
                                    Modifier.weight(1f).height(Ui.TileHeight).clip(RoundedCornerShape(18.dp)).background(backgroundSampleColour(name))
                                        .clickable(onClickLabel = name) { change(s.copy(sample = name)) }.semantics { contentDescription = name },
                                    contentAlignment = Alignment.Center,
                                ) { if (picked) HaIcon("mdi:check", CdVectors.Info, Color.White, Ui.TileIcon) }
                            }
                        }
                    }
                }
                if (s.source != "none") {
                    val wash = backgroundWash(s, Tone.Indigo).let { c -> if (c.size == 1) listOf(c[0].copy(alpha = 0.25f), c[0]) else c }
                    BarSlider(
                        "Colour strength", "${s.colour}%", (s.colour - 10) / 30f, Brush.horizontalGradient(wash),
                        snap = { f -> Math.round(f * 30) / 30f }, valueOf = { f -> "${10 + Math.round(f * 30)}%" },
                        onSet = { f -> change(s.copy(colour = 10 + Math.round(f * 30))) },
                    )
                }
                if (s.design != "none") {
                    BarSlider(
                        "Design opacity", "Level ${s.level} (${s.level * 5 / 10.0}%)".replace(".0%", "%"), (s.level - 1) / 9f, Brush.horizontalGradient(listOf(ink.copy(alpha = 0.2f), ink.copy(alpha = 0.7f))),
                        snap = { f -> Math.round(f * 9) / 9f }, valueOf = { f -> "Level ${1 + Math.round(f * 9)}" },
                        onSet = { f -> change(s.copy(level = 1 + Math.round(f * 9))) },
                    )
                }
            }
        }
    }
}

/**
 * The profile picture: the person's initial, their own photo, or one of the sixteen premade avatars drawn in their own colours. It shows in the round
 * button at the top of every app, and is kept in the house against the person.
 */
@Composable
private fun ProfilePictureCard(s: BackgroundSetting, tone: ToneColors) {
    val context = LocalContext.current
    val api = LocalHaApi.current
    val avatars = remember { AvatarArt.all(context) }
    val palette = AvatarArt.palette(s.person)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && api != null) runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }?.let { LiveBackgrounds.savePhoto(context, api, it) }
        }
    }
    PanelCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CentredText("Profile picture", MaterialTheme.colorScheme.onSurface, Ui.TileText)
            avatars.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                    row.forEach { a ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(if (s.avatar == a.id) palette[0].copy(alpha = 0.38f) else Color.Transparent)
                                .clickable(onClickLabel = a.name) { if (api != null) LiveBackgrounds.saveAvatar(context, api, a.id) else LiveBackgrounds.setting.value = s.copy(avatar = a.id) }
                                .padding(7.dp).semantics { contentDescription = a.name },
                            contentAlignment = Alignment.Center,
                        ) { Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) { drawAvatar(a, palette) } }
                    }
                    repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            TileRow(
                listOf(
                    TileItem("", "Use my initial", s.avatar == "none") { if (api != null) LiveBackgrounds.saveAvatar(context, api, "none") else LiveBackgrounds.setting.value = s.copy(avatar = "none") },
                    TileItem("", "Upload a photo", s.avatar == "upload") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                ),
                tone, MaterialTheme.colorScheme.onSurface, perRow = 2,
            )
        }
    }
}

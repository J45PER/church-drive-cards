package com.churchdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

/**
 * The one-time Background walkthrough (docs/BACKGROUNDS.md): shown on the first open after the update, until it is done or skipped. Three steps (design, colour, opacity)
 * and an All set screen, each a bottom sheet over the real page with no dimming, so the choice shows live behind it. Skip is on every step and keeps what is chosen so far.
 * Uses the app's own parts: [BarSheet], [DesignTile], [TileRow], [BarSlider], [CentredText]. "Seen" is kept in the house against the person.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundWalkthrough(onFinished: () -> Unit) {
    val context = LocalContext.current
    val api = LocalHaApi.current
    var step by rememberSaveable { mutableIntStateOf(1) }
    val s = LiveBackgrounds.setting.value
    val designs = LiveBackgrounds.designs.value
    val tone = toneColors(Tone.Indigo)
    val ink = MaterialTheme.colorScheme.onSurface
    fun change(next: BackgroundSetting) { if (api != null) LiveBackgrounds.save(context, api, next) else LiveBackgrounds.setting.value = next }
    fun finish() {
        if (api != null) LiveBackgrounds.save(context, api, LiveBackgrounds.setting.value, markWalkthroughSeen = true) else LiveBackgrounds.setting.value = LiveBackgrounds.setting.value.copy(walkthroughSeen = true)
        onFinished()
    }
    BarSheet(onDismissRequest = { finish() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), scrimColor = Color.Transparent) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Where we are: one short bar per step, the done ones in the strong colour.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                for (i in 1..4) Box(Modifier.width(18.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= step) tone.accent else ink.copy(alpha = 0.10f)))
            }
            when (step) {
                1 -> {
                    CentredText("Pick a background", ink, Ui.TileText)
                    CentredText("A soft pattern behind every page", ink.copy(alpha = 0.7f), Ui.TileTextStacked)
                    val items: List<BackgroundDesign?> = listOf<BackgroundDesign?>(null) + designs
                    items.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                            row.forEach { d -> DesignTile(d?.name ?: "Off", d, (d?.id ?: "none") == s.design, tone, { change(s.copy(design = d?.id ?: "none")) }, Modifier.weight(1f)) }
                            repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
                2 -> {
                    CentredText("Choose a colour", ink, Ui.TileText)
                    CentredText("App colours follow each page", ink.copy(alpha = 0.7f), Ui.TileTextStacked)
                    TileRow(BackgroundSetting.SOURCES.map { (id, label) -> TileItem("", label, s.source == id) { change(s.copy(source = id)) } }, tone, ink, perRow = 2)
                    if (s.source == "sample") {
                        BackgroundSetting.SAMPLES.chunked(5).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.TileGap)) {
                                row.forEach { name ->
                                    Box(
                                        Modifier.weight(1f).height(Ui.TileHeight).clip(RoundedCornerShape(18.dp)).background(backgroundSampleColour(name)).clickable(onClickLabel = name) { change(s.copy(sample = name)) }.semantics { contentDescription = name },
                                        contentAlignment = Alignment.Center,
                                    ) { if (s.sample == name) HaIcon("mdi:check", CdVectors.Info, Color.White, Ui.TileIcon) }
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
                }
                3 -> {
                    CentredText("How strong?", ink, Ui.TileText)
                    CentredText("Level 1 is barely there, 10 is 5%", ink.copy(alpha = 0.7f), Ui.TileTextStacked)
                    BarSlider(
                        "Design opacity", "Level ${s.level} (${s.level * 5 / 10.0}%)".replace(".0%", "%"), (s.level - 1) / 9f, Brush.horizontalGradient(listOf(ink.copy(alpha = 0.2f), ink.copy(alpha = 0.7f))),
                        snap = { f -> Math.round(f * 9) / 9f }, valueOf = { f -> "Level ${1 + Math.round(f * 9)}" },
                        onSet = { f -> change(s.copy(level = 1 + Math.round(f * 9))) },
                    )
                }
                else -> {
                    CentredText("All set", ink, Ui.TileText)
                    CentredText("Change it any time in the sidebar under Background.", ink.copy(alpha = 0.7f), Ui.TileTextStacked)
                }
            }
            // Back and Next (or Done) as the app's own tiles, then Skip.
            val buttons = buildList {
                if (step in 2..3) add(TileItem("", "Back", false) { step -= 1 })
                add(TileItem("", if (step == 4) "Done" else "Next", true) { if (step == 4) finish() else step += 1 })
            }
            TileRow(buttons, tone, ink, perRow = 2)
            if (step < 4) TileRow(listOf(TileItem("", "Skip", false) { finish() }), tone, ink)
        }
    }
}

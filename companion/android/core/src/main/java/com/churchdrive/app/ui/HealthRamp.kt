package com.churchdrive.app.ui

import androidx.compose.ui.graphics.Color

/**
 * The colour a reading takes between green (fine) and red (bad), so a card says how bad it is and not only that it is not fine. A severity is 0 (fine) to 1 (worst);
 * the colour turns from green through yellow and amber to red.
 */
object HealthRamp {
    /** The share of devices needing attention at which the Device health ring is fully red. */
    val RED_AT_SHARE get() = LiveRules.redAtShare

    /** The colour of a [severity] from 0 (green) to 1 (red). */
    fun colour(severity: Float): Color = Color.hsl(120f * (1f - severity.coerceIn(0f, 1f)), LiveRules.saturation, LiveRules.lightness)

    /** How bad a battery or filter reading is: fine from 80% up, worst at 15% or lower. */
    fun levelSeverity(percent: Int): Float = ((LiveRules.fineFromPercent - percent).toFloat() / (LiveRules.fineFromPercent - LiveRules.worstAtPercent)).coerceIn(0f, 1f)

    /** How bad the house looks when [attention] of [total] devices need attention: fully red at [RED_AT_SHARE] of them. */
    fun share(attention: Int, total: Int): Float = if (total <= 0) 0f else (attention.toFloat() / total / RED_AT_SHARE).coerceIn(0f, 1f)

    /** The part of the ring that is filled: the share of devices that are fine. */
    fun fraction(attention: Int, total: Int): Float = if (total <= 0) 1f else ((total - attention).toFloat() / total).coerceIn(0f, 1f)

    /** The severity a [HealthLevel] stands for when a reading has no figure of its own. */
    fun of(level: HealthLevel): Float = when (level) { HealthLevel.Ok -> 0f; HealthLevel.Warn -> LiveRules.warnSeverity; HealthLevel.Bad -> 1f }
}

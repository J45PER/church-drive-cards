package com.churchdrive.app.ui

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.churchdrive.uikit.R

// An EXCERPT of core/.../ui/BrandSplash.kt (only BrandFont; the splash itself needs the apps' drawables). The one change: R is this module's own.
/** Instrument Sans in its four weights (Regular, Medium, SemiBold, Bold), the Clive apps' own typeface for splash screens and wordmark text. */
val BrandFont = FontFamily(
    Font(R.font.instrument_sans_regular, FontWeight.Normal),
    Font(R.font.instrument_sans_medium, FontWeight.Medium),
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold),
)

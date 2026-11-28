package com.churchdrive.app.ui

import android.annotation.SuppressLint
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider

/** How much of the pop-up's own colour shows over the blur: the card is translucent so the page behind it blurs through (as the bars and sheets do). */
const val ACRYLIC_TINT = 0.74f

/** The tint to use where the blur is not available (before Android 12): a little more solid, so the card is still easy to read. */
val acrylicTint: Float get() = if (android.os.Build.VERSION.SDK_INT >= 31) ACRYLIC_TINT else 0.9f

/**
 * Makes the window it is called in acrylic: it blurs what is behind it (Android 12 and later) and dims it only a little, under the card's
 * translucent colour ([acrylicTint]). Call it inside a `Dialog` or a pop-up menu's content. Before Android 12 the card is just more solid.
 */
@Composable
@SuppressLint("NewApi")
fun AcrylicWindow(dim: Float = 0.25f, radius: Int = 48) {
    val view = LocalView.current
    SideEffect {
        if (android.os.Build.VERSION.SDK_INT < 31) return@SideEffect
        runCatching {
            val dialog = (view.parent as? DialogWindowProvider)?.window
            if (dialog != null) {
                dialog.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                dialog.attributes = dialog.attributes.also { it.blurBehindRadius = radius; it.dimAmount = dim }
            } else {
                // A pop-up menu's window: the view is the window's own root, with its layout parameters.
                val params = view.layoutParams as? WindowManager.LayoutParams ?: (view.rootView.layoutParams as? WindowManager.LayoutParams) ?: return@runCatching
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = radius
                (view.context.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(view.rootView, params)
            }
        }
    }
}

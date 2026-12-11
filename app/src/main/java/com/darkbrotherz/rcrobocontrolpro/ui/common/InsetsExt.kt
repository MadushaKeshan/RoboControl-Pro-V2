package com.darkbrotherz.rcrobocontrolpro.ui.common

import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Applies system bar and display cutout insets on API 35/36 edge-to-edge screens
 * without altering existing visual styling or compounding padding across dispatches.
 */
fun View.applySystemBarPaddingInsets(
    applyTop: Boolean = true,
    applyBottom: Boolean = true,
    applyStart: Boolean = true,
    applyEnd: Boolean = true,
    preserveMinimumExistingTop: Boolean = false
) {
    val initialLeft = paddingLeft
    val initialTop = paddingTop
    val initialRight = paddingRight
    val initialBottom = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
        val insets = windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val topPadding = if (!applyTop) {
            initialTop
        } else if (preserveMinimumExistingTop) {
            maxOf(initialTop, insets.top + (8 * view.resources.displayMetrics.density).toInt())
        } else {
            initialTop + insets.top
        }

        view.setPadding(
            if (applyStart) initialLeft + insets.left else initialLeft,
            topPadding,
            if (applyEnd) initialRight + insets.right else initialRight,
            if (applyBottom) initialBottom + insets.bottom else initialBottom
        )
        windowInsets
    }
    ViewCompat.requestApplyInsets(this)
}

/**
 * Applies bottom system-bar inset to a view's bottom margin (e.g., floating bottom nav bar).
 */
fun View.applyBottomSystemBarMarginInset() {
    val lp = layoutParams as? ViewGroup.MarginLayoutParams ?: return
    val initialBottomMargin = lp.bottomMargin

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
        val insets = windowInsets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams
        if (params != null) {
            params.bottomMargin = initialBottomMargin + insets.bottom
            view.layoutParams = params
        }
        windowInsets
    }
    ViewCompat.requestApplyInsets(this)
}

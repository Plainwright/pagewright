package app.plainwright.page.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/**
 * What PageWright's screens keep clear of: the status bar, the navigation buttons and the camera cut-out, which
 * sits at the side when the phone is turned. Not the keyboard: the PDF viewer moves its own search box above it.
 */
val safeInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

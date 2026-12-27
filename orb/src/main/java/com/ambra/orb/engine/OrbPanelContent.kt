package com.ambra.orb.engine

import androidx.compose.runtime.Composable

/** What the orb shows when tapped. Implemented by the assistant module. */
interface OrbPanelContent {
    @Composable
    fun Content(onClose: () -> Unit)
}

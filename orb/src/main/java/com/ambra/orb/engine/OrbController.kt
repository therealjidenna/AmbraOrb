package com.ambra.orb.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Single source of truth for the orb. Later phases (voice, AI) drive the state from here. */
@Singleton
class OrbController @Inject constructor() {
    private val _state = MutableStateFlow(OrbState.DORMANT)
    val state: StateFlow<OrbState> = _state.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun setState(state: OrbState) {
        _state.value = state
    }

    internal fun setRunning(running: Boolean) {
        _running.value = running
    }
}

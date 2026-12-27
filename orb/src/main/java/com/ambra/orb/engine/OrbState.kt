package com.ambra.orb.engine

enum class OrbState(val label: String) {
    DORMANT("Dormant"),
    LISTENING("Listening"),
    PROCESSING("Thinking"),
    SPEAKING("Speaking"),
    ERROR("Error");

    fun next(): OrbState = entries[(ordinal + 1) % entries.size]
}

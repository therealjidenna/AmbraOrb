package com.ambra.orb.assistant

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false,
    val failed: Boolean = false
)

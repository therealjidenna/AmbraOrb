package com.ambra.orb.assistant

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** Produces a reply as a stream of text pieces. Phase 3 swaps in the backend version. */
interface AssistantEngine {
    fun reply(history: List<ChatMessage>): Flow<String>
}

/** Offline engine: it says plainly that no AI is connected yet. */
class OfflineAssistantEngine @Inject constructor() : AssistantEngine {
    override fun reply(history: List<ChatMessage>): Flow<String> = flow {
        val question = history.lastOrNull { it.fromUser }?.text.orEmpty()
        val answer = "I received: \"$question\". My AI brain isn't connected yet. " +
            "That arrives in Phase 3."
        delay(700)
        answer.split(" ").forEachIndexed { index, word ->
            emit(if (index == 0) word else " $word")
            delay(55)
        }
    }
}

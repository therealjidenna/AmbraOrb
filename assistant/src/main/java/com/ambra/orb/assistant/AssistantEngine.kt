package com.ambra.orb.assistant

import com.ambra.orb.ai.AiClient
import com.ambra.orb.ai.ChatTurn
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Produces a reply as a stream of text pieces. */
interface AssistantEngine {
    fun reply(history: List<ChatMessage>): Flow<String>
}

/** Sends the recent conversation to the Ambra Orb backend. */
class BackendAssistantEngine @Inject constructor(private val client: AiClient) : AssistantEngine {
    override fun reply(history: List<ChatMessage>): Flow<String> {
        var total = 0
        val recent = history
            .filter { !it.failed && it.text.isNotBlank() }
            .takeLast(20)
            .map { ChatTurn(it.fromUser, it.text.take(4000)) }
            .asReversed()
            .takeWhile { total += it.text.length; total <= 20_000 }
            .asReversed()
        return client.stream(recent)
    }
}

package com.ambra.orb.assistant

import com.ambra.orb.engine.OrbController
import com.ambra.orb.engine.OrbState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** One conversation shared by the floating panel and the full-screen view. Kept in memory. */
@Singleton
class ConversationRepository @Inject constructor(
    private val engine: AssistantEngine,
    private val orb: OrbController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var replyJob: Job? = null
    private var nextId = 0L

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _busy.value) return

        _messages.update { it + ChatMessage(nextId++, fromUser = true, text = clean) }
        val history = _messages.value
        val replyId = nextId++
        _messages.update { it + ChatMessage(replyId, fromUser = false, text = "", streaming = true) }
        _busy.value = true
        orb.setState(OrbState.PROCESSING)

        replyJob = scope.launch {
            var failed = false
            try {
                engine.reply(history).collect { piece ->
                    orb.setState(OrbState.SPEAKING)
                    edit(replyId) { it.copy(text = it.text + piece) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
                edit(replyId) { it.copy(text = "Something went wrong. Please try again.") }
            } finally {
                edit(replyId) { it.copy(text = it.text.ifEmpty { "Stopped." }, streaming = false) }
                _busy.value = false
                orb.setState(if (failed) OrbState.ERROR else OrbState.DORMANT)
            }
        }
    }

    fun stop() {
        replyJob?.cancel()
    }

    fun clear() {
        stop()
        _messages.value = emptyList()
    }

    private fun edit(id: Long, change: (ChatMessage) -> ChatMessage) {
        _messages.update { list -> list.map { if (it.id == id) change(it) else it } }
    }
}

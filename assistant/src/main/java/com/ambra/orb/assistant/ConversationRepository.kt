package com.ambra.orb.assistant

import com.ambra.orb.ai.AiException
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** One conversation shared by the panel and full screen, saved on the phone. */
@Singleton
class ConversationRepository @Inject constructor(
    private val engine: AssistantEngine,
    private val orb: OrbController,
    private val dao: HistoryDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val writes = Mutex()
    private var replyJob: Job? = null
    private var nextId = 0L

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val loading: Job = scope.launch {
        val saved = runCatching { dao.recent() }.getOrDefault(emptyList())
        _messages.value = saved.map { ChatMessage(it.id, it.fromUser, it.text, failed = it.failed) }
        nextId = (saved.lastOrNull()?.id ?: -1L) + 1
    }

    /** Returns true if the message was accepted. */
    fun send(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || _busy.value || !loading.isCompleted) return false

        val question = ChatMessage(nextId++, fromUser = true, text = clean)
        _messages.update { it + question }
        write { dao.save(question.toEntity()) }
        answer()
        return true
    }

    /** Replaces a failed last reply with a fresh attempt. */
    fun retry() {
        val last = _messages.value.lastOrNull() ?: return
        if (_busy.value || !last.failed) return
        _messages.update { it.dropLast(1) }
        write { dao.delete(last.id) }
        answer()
    }

    fun stop() {
        replyJob?.cancel()
    }

    fun clear() {
        stop()
        _messages.value = emptyList()
        write { dao.deleteAll() }
    }

    private fun answer() {
        val history = _messages.value
        val replyId = nextId++
        _messages.update { it + ChatMessage(replyId, fromUser = false, text = "", streaming = true) }
        _busy.value = true
        orb.setState(OrbState.PROCESSING)

        replyJob = scope.launch {
            var error = false
            try {
                engine.reply(history).collect { piece ->
                    orb.setState(OrbState.SPEAKING)
                    edit(replyId) { it.copy(text = it.text + piece) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = true
                val reason = (e as? AiException)?.message ?: "Something went wrong."
                edit(replyId) {
                    val partial = if (it.text.isEmpty()) "" else it.text + "\n\n"
                    it.copy(text = partial + reason, failed = true)
                }
            } finally {
                edit(replyId) {
                    if (it.text.isEmpty()) it.copy(text = "Stopped.", streaming = false, failed = true)
                    else it.copy(streaming = false)
                }
                _messages.value.find { it.id == replyId }?.let { reply ->
                    write { dao.save(reply.toEntity()) }
                }
                _busy.value = false
                orb.setState(if (error) OrbState.ERROR else OrbState.DORMANT)
            }
        }
    }

    /** Database writes run one at a time, in the order they were requested. */
    private fun write(block: suspend () -> Unit) {
        scope.launch { writes.withLock { runCatching { block() } } }
    }

    private fun edit(id: Long, change: (ChatMessage) -> ChatMessage) {
        _messages.update { list -> list.map { if (it.id == id) change(it) else it } }
    }

    private fun ChatMessage.toEntity() = MessageEntity(id, fromUser, text, failed)
}

package com.ambra.orb.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambra.orb.engine.OrbController
import com.ambra.orb.engine.OrbVisual

internal val Gold = Color(0xFFFFC83D)
internal val Bubble = Color(0xFF1C1C1E)
internal val Muted = Color(0xFF8E8E93)

private val suggestions = listOf(
    "What can you do?",
    "Help me plan my day",
    "Explain something simply"
)

@Composable
internal fun ChatScreen(
    repository: ConversationRepository,
    orb: OrbController,
    onClose: () -> Unit,
    onExpand: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val messages by repository.messages.collectAsState()
    val busy by repository.busy.collectAsState()
    val state by orb.state.collectAsState()
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.scrollToItem(0)
    }

    fun submit() {
        if (repository.send(draft)) draft = ""
    }

    Column(modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbVisual(state, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Ambra", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(state.label, color = Muted, fontSize = 12.sp)
            }
            HeaderButton("New") { repository.clear() }
            if (onExpand != null) HeaderButton("Expand", onExpand)
            HeaderButton("Done", onClose)
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("How can I help?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    suggestions.forEach { suggestion ->
                        Text(
                            suggestion, color = Gold, fontSize = 14.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, Gold.copy(alpha = 0.35f), CircleShape)
                                .clickable { repository.send(suggestion) }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)
                ) {
                    items(messages.asReversed(), key = { it.id }) { message ->
                        Column {
                            MessageBubble(message)
                            if (message.failed && !busy && message.id == messages.last().id) {
                                HeaderButton("Try again") { repository.retry() }
                            }
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.Bottom) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(4000) },
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Gold),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier.weight(1f),
                decorationBox = { field ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Bubble)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        if (draft.isEmpty()) Text("Ask Ambra", color = Muted, fontSize = 16.sp)
                        field()
                    }
                }
            )
            Text(
                if (busy) "■" else "↑",
                color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (busy || draft.isNotBlank()) Gold else Muted)
                    .clickable { if (busy) repository.stop() else submit() }
                    .padding(top = 9.dp)
            )
        }
    }
}

@Composable
private fun HeaderButton(label: String, onClick: () -> Unit) {
    Text(
        label, color = Gold, fontSize = 15.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp)
    )
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Text(
            if (message.streaming && message.text.isEmpty()) "•••" else message.text,
            color = if (message.fromUser) Color.Black else Color.White,
            fontSize = 16.sp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (message.fromUser) Gold else Bubble)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

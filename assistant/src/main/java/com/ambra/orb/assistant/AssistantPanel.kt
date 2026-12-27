package com.ambra.orb.assistant

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ambra.orb.engine.OrbController
import com.ambra.orb.engine.OrbPanelContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The floating glass panel that opens from the orb. */
class AssistantPanel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: ConversationRepository,
    private val orb: OrbController
) : OrbPanelContent {

    @Composable
    override fun Content(onClose: () -> Unit) {
        val slide = remember { Animatable(1f) }
        LaunchedEffect(Unit) { slide.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f)) }
        val context = LocalContext.current

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClose),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Use all the height when the keyboard or landscape leaves little room.
            val fraction = if (maxHeight < 560.dp) 1f else 0.68f
            val shape = RoundedCornerShape(30.dp)
            Box(
                Modifier
                    .padding(8.dp)
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(fraction)
                    .graphicsLayer { translationY = slide.value * size.height }
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(Color(0xE61A1710), Color(0xF5000000))))
                    .border(1.dp, Gold.copy(alpha = 0.35f), shape)
                    // Stops taps inside the panel from closing it.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
            ) {
                ChatScreen(
                    repository = repository,
                    orb = orb,
                    onClose = onClose,
                    onExpand = {
                        context.startActivity(
                            Intent(appContext, AssistantActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        onClose()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

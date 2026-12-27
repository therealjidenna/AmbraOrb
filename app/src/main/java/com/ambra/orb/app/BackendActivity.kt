package com.ambra.orb.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambra.orb.ai.AiClient
import com.ambra.orb.ai.BackendSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

private val Gold = Color(0xFFFFC83D)
private val Card = Color(0xFF1C1C1E)
private val Muted = Color(0xFF8E8E93)

@AndroidEntryPoint
class BackendActivity : ComponentActivity() {

    @Inject lateinit var settings: BackendSettings
    @Inject lateinit var client: AiClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keeps the token out of screenshots and the recent-apps preview.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent { Screen() }
    }

    @Composable
    private fun Screen() {
        var url by remember { mutableStateOf(settings.savedUrl()) }
        var token by remember { mutableStateOf("") }
        var status by remember {
            mutableStateOf(if (settings.load() != null) "A token is saved." else "Not set up yet.")
        }
        var testing by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("‹ Back", color = Gold, fontSize = 17.sp, modifier = Modifier.clickable { finish() })
            Text("AI connection", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Field(url, "https://your-worker.workers.dev", false) { url = it }
            Field(token, "Access token", true) { token = it }
            Button(if (testing) "Testing…" else "Save and test") {
                if (testing) return@Button
                val error = settings.save(url, token)
                if (error != null) {
                    status = error
                } else {
                    token = ""
                    testing = true
                    scope.launch {
                        status = client.testConnection() ?: "Connected ✓"
                        testing = false
                    }
                }
            }
            Text(status, color = Muted, fontSize = 15.sp)
            Text(
                "Remove connection", color = Gold, fontSize = 15.sp,
                modifier = Modifier.clickable {
                    settings.clear()
                    url = ""
                    token = ""
                    status = "Removed."
                }
            )
            Text(
                "Your messages are sent to your own server for replies. " +
                    "Chat history is kept on this phone until you tap New.",
                color = Muted, fontSize = 13.sp
            )
        }
    }

    @Composable
    private fun Field(value: String, hint: String, secret: Boolean, onChange: (String) -> Unit) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
            cursorBrush = SolidColor(Gold),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Card).padding(16.dp)) {
                    if (value.isEmpty()) Text(hint, color = Muted, fontSize = 16.sp)
                    field()
                }
            }
        )
    }

    @Composable
    private fun Button(label: String, onClick: () -> Unit) {
        Text(
            label, color = Color.Black, fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Gold)
                .clickable(onClick = onClick)
                .padding(vertical = 16.dp)
        )
    }
}

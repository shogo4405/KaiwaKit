package com.haishinkit.kaiwakit.sample

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.haishinkit.kaiwakit.conversation.ConversationProvider
import com.haishinkit.kaiwakit.gemini.GeminiSessionConfiguration

class MainActivity : ComponentActivity() {
    private lateinit var conversation: ConversationController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        conversation = ConversationController(applicationContext)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SampleScreen()
                }
            }
        }
    }

    @Suppress("ktlint:standard:function-naming")
    @Composable
    private fun SampleScreen() {
        var provider by remember { mutableStateOf(ConversationProvider.OPENAI) }
        var model by remember { mutableStateOf(GeminiSessionConfiguration.DEFAULT_MODEL) }
        var credentialKind by remember { mutableStateOf(CredentialKind.API_KEY) }
        var credential by remember { mutableStateOf("") }
        var permissionDenied by remember { mutableStateOf(false) }
        var browserUnavailable by remember { mutableStateOf(false) }
        var showSignInInfo by remember { mutableStateOf(false) }
        val microphonePermission =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                permissionDenied = !granted
                // Do not begin a call from a late permission result after backgrounding.
                if (granted && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    conversation.start(credential.trim(), credentialKind, provider, model)
                }
            }
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_kaiwa_foreground),
                        contentDescription = null,
                        modifier =
                            Modifier.size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colorResource(R.color.kaiwa_icon_background)),
                    )
                    Text(
                        "KaiwaKit",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Text(
                    "Use headphones to talk with OpenAI or Gemini. Calls end when you leave this screen.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SamplePanel("Connection") {
                    Text("AI service", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.selectableGroup()) {
                        ConversationProvider.entries.forEach { choice ->
                            Row(
                                Modifier.weight(1f).heightIn(min = 48.dp).selectable(
                                    selected = provider == choice,
                                    enabled = !conversation.active,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (provider != choice) {
                                            provider = choice
                                            credential = ""
                                            credentialKind = CredentialKind.API_KEY
                                            showSignInInfo = false
                                            browserUnavailable = false
                                        }
                                    },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = provider == choice, onClick = null, enabled = !conversation.active)
                                Text(choice.displayName)
                            }
                        }
                    }
                    if (provider == ConversationProvider.GEMINI) {
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("Gemini Live model") },
                            singleLine = true,
                            enabled = !conversation.active,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text("Credential", style = MaterialTheme.typography.labelLarge)
                    Column(Modifier.selectableGroup()) {
                        CredentialKind.entries.forEach { kind ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                    selected = credentialKind == kind,
                                    enabled = !conversation.active,
                                    role = Role.RadioButton,
                                    onClick = {
                                        if (credentialKind != kind) {
                                            credentialKind = kind
                                            credential = ""
                                        }
                                    },
                                ).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = credentialKind == kind, onClick = null, enabled = !conversation.active)
                                Text(kind.label(provider), modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = credential,
                        onValueChange = { credential = it },
                        label = { Text(credentialKind.fieldLabel(provider)) },
                        supportingText = {
                            Text(
                                if (credentialKind == CredentialKind.API_KEY) {
                                    "Paste a key from your ${provider.displayName} API account."
                                } else {
                                    "Paste a fresh client secret from your backend."
                                },
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        enabled = !conversation.active,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Credentials stay in memory. API usage is billed separately from ChatGPT.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(
                        enabled = !conversation.active,
                        onClick = {
                            try {
                                startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        (
                                            if (provider == ConversationProvider.OPENAI) {
                                                "https://platform.openai.com/api-keys"
                                            } else {
                                                "https://aistudio.google.com/apikey"
                                            }
                                        ).toUri(),
                                    ),
                                )
                                browserUnavailable = false
                            } catch (_: ActivityNotFoundException) {
                                browserUnavailable = true
                            }
                        },
                    ) { Text("Open ${provider.displayName} API keys") }
                    if (browserUnavailable) {
                        Text("No browser is available. Open your service’s API-key page on another device.")
                    }
                    if (provider == ConversationProvider.OPENAI) {
                        TextButton(
                            onClick = { showSignInInfo = !showSignInInfo },
                        ) { Text("About ChatGPT sign-in") }
                    }
                    if (provider == ConversationProvider.OPENAI && showSignInInfo) {
                        Text(
                            "Sign in to OpenAI in your browser to create an API key, then paste it here. " +
                                "The documented ChatGPT sign-in flow covers the Responses API; " +
                                "Realtime voice access is not confirmed for that flow.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                SamplePanel("Conversation") {
                    Text(
                        text = if (permissionDenied) "Microphone permission is required." else conversation.status,
                        color =
                            if (permissionDenied || conversation.failed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (conversation.active && conversation.muted) {
                        Text("Microphone muted", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(8.dp),
                            enabled =
                                conversation.active ||
                                    (
                                        credential.isNotBlank() &&
                                            (provider != ConversationProvider.GEMINI || model.isNotBlank())
                                    ),
                            onClick = {
                                if (conversation.active) {
                                    conversation.stop()
                                } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    permissionDenied = false
                                    conversation.start(credential.trim(), credentialKind, provider, model)
                                } else {
                                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        ) { Text(if (conversation.active) "End conversation" else "Start conversation") }
                        if (conversation.active) {
                            OutlinedButton(
                                onClick = conversation::toggleMute,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(if (conversation.muted) "Unmute microphone" else "Mute microphone")
                            }
                        }
                    }
                }
                SamplePanel("Transcript") {
                    if (conversation.transcript.isBlank()) {
                        Text(
                            "Your conversation will appear here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        SelectionContainer { Text(conversation.transcript) }
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enableEdgeToEdge()
    }

    override fun onStop() {
        conversation.stop()
        super.onStop()
    }

    override fun onDestroy() {
        conversation.dispose()
        super.onDestroy()
    }
}

// Astryx semantic tokens: https://astryx.atmeta.com/docs/tokens
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF1B1B1B),
        onPrimary = Color.White,
        background = Color(0xFFF1F1F1),
        onBackground = Color.Black,
        surface = Color.White,
        surfaceContainer = Color.White,
        onSurface = Color.Black,
        onSurfaceVariant = Color(0xFF474747),
        outline = Color(0xFF6A6A6A),
        outlineVariant = Color(0x0F000000),
        error = Color(0xFF76000C),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFF1F1F1),
        onPrimary = Color(0xFF111111),
        background = Color(0xFF1B1B1B),
        onBackground = Color.White,
        surface = Color(0xFF262626),
        surfaceContainer = Color(0xFF262626),
        onSurface = Color.White,
        onSurfaceVariant = Color(0xFF9E9E9E),
        outline = Color(0xFF9E9E9E),
        outlineVariant = Color(0x1AFFFFFF),
        error = Color(0xFFFFC4BE),
    )

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SamplePanel(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

package com.haishinkit.kaiwakit.sample

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
        var settingsOpen by remember { mutableStateOf(false) }
        var settingsProvider by remember { mutableStateOf(ConversationProvider.OPENAI) }
        var callProvider by remember { mutableStateOf(ConversationProvider.OPENAI) }
        val settings = remember { mutableStateMapOf<ConversationProvider, ServiceSettings>() }
        val provider = if (settingsOpen) settingsProvider else callProvider
        val entry = settings[provider] ?: ServiceSettings()
        val available =
            ConversationProvider.entries.filter { choice ->
                settings[choice]?.canCall(choice) == true
            }
        val selected = callProvider.takeIf { it in available } ?: available.firstOrNull()
        val credentialKind = entry.kind
        val credential = entry.credential
        val model = entry.model
        var permissionDenied by remember { mutableStateOf(false) }
        var browserUnavailable by remember(provider) { mutableStateOf(false) }
        var showSignInInfo by remember(provider) { mutableStateOf(false) }
        var pendingRequest by remember { mutableStateOf<ConnectionRequest?>(null) }
        var checkResult by remember { mutableStateOf<Pair<ConversationProvider, Boolean>?>(null) }

        fun update(value: ServiceSettings) {
            settings[provider] = value.copy(verified = false)
            checkResult = null
        }

        fun start(request: ConnectionRequest) {
            if (request.checkOnly) checkResult = null
            conversation.start(
                request.settings.credential.trim(),
                request.settings.kind,
                request.provider,
                request.settings.model,
                checkOnly = request.checkOnly,
                onChecked = { ok ->
                    settings[request.provider] = request.settings.copy(verified = ok)
                    checkResult = request.provider to ok
                },
            )
        }
        val microphonePermission =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                val request = pendingRequest
                pendingRequest = null
                permissionDenied = !granted
                if (granted && request != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    start(request)
                }
            }

        fun requestConnection(request: ConnectionRequest) {
            if (pendingRequest != null || conversation.active) return
            permissionDenied = false
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                start(request)
            } else {
                pendingRequest = request
                microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        BackHandler(enabled = settingsOpen) {
            if (!conversation.active && pendingRequest == null) settingsOpen = false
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
                        if (settingsOpen) R.string.api_settings.localized() else "KaiwaKit",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (settingsOpen) {
                        TextButton(
                            onClick = { settingsOpen = false },
                            enabled = !conversation.active && pendingRequest == null,
                        ) { Text(R.string.done.localized()) }
                    } else {
                        IconButton(
                            onClick = {
                                settingsProvider = selected ?: callProvider
                                settingsOpen = true
                            },
                            enabled = !conversation.active && pendingRequest == null,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_settings),
                                contentDescription = R.string.api_settings.localized(),
                            )
                        }
                    }
                }
                if (!settingsOpen) {
                    Text(
                        R.string.intro_android.localized(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (settingsOpen) {
                    SamplePanel(R.string.connection.localized()) {
                        Text(R.string.service.localized(), style = MaterialTheme.typography.labelLarge)
                        Column(Modifier.selectableGroup()) {
                            ConversationProvider.entries.chunked(2).forEach { choices ->
                                Row {
                                    choices.forEach { choice ->
                                        Row(
                                            Modifier.weight(1f).heightIn(min = 48.dp).selectable(
                                                selected = provider == choice,
                                                enabled = !conversation.active,
                                                role = Role.RadioButton,
                                                onClick = { settingsProvider = choice },
                                            ),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RadioButton(selected = provider == choice, onClick = null, enabled = !conversation.active)
                                            Text(choice.displayName)
                                        }
                                    }
                                }
                            }
                        }
                        if (provider == ConversationProvider.GEMINI) {
                            OutlinedTextField(
                                value = model,
                                onValueChange = { update(entry.copy(model = it)) },
                                label = { Text(R.string.gemini_model.localized()) },
                                singleLine = true,
                                enabled = !conversation.active,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(R.string.credential.localized(), style = MaterialTheme.typography.labelLarge)
                        Column(Modifier.selectableGroup()) {
                            CredentialKind.entries.forEach { kind ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                        selected = credentialKind == kind,
                                        enabled = !conversation.active,
                                        role = Role.RadioButton,
                                        onClick = {
                                            if (credentialKind != kind) {
                                                update(entry.copy(kind = kind, credential = ""))
                                            }
                                        },
                                    ).padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = credentialKind == kind, onClick = null, enabled = !conversation.active)
                                    Text(kind.label(provider).localized(), modifier = Modifier.padding(start = 12.dp))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = credential,
                            onValueChange = { update(entry.copy(credential = it)) },
                            label = {
                                Text(
                                    if (provider != ConversationProvider.ELEVEN_LABS && credentialKind == CredentialKind.API_KEY) {
                                        R.string.provider_key.localized(
                                            provider.displayName,
                                        )
                                    } else {
                                        credentialKind.label(provider).localized()
                                    },
                                )
                            },
                            supportingText = {
                                Text(
                                    when {
                                        provider == ConversationProvider.ELEVEN_LABS -> R.string.elevenlabs_credential_help.localized()
                                        credentialKind == CredentialKind.API_KEY -> R.string.key_help.localized(provider.displayName)
                                        else -> R.string.secret_help.localized()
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
                            R.string.credential_memory.localized(),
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
                                                when (provider) {
                                                    ConversationProvider.OPENAI -> "https://platform.openai.com/api-keys"
                                                    ConversationProvider.GEMINI -> "https://aistudio.google.com/apikey"
                                                    ConversationProvider.GROK -> "https://console.x.ai/"
                                                    ConversationProvider.ELEVEN_LABS -> "https://elevenlabs.io/app/agents"
                                                }
                                            ).toUri(),
                                        ),
                                    )
                                    browserUnavailable = false
                                } catch (_: ActivityNotFoundException) {
                                    browserUnavailable = true
                                }
                            },
                        ) {
                            Text(
                                if (provider == ConversationProvider.ELEVEN_LABS) {
                                    R.string.open_elevenlabs_agents.localized()
                                } else {
                                    R.string.open_api_keys.localized(provider.displayName)
                                },
                            )
                        }
                        if (browserUnavailable) {
                            Text(R.string.browser_unavailable.localized())
                        }
                        if (provider == ConversationProvider.OPENAI) {
                            TextButton(
                                onClick = { showSignInInfo = !showSignInInfo },
                            ) { Text(R.string.sign_in_about.localized()) }
                        }
                        if (provider == ConversationProvider.OPENAI && showSignInInfo) {
                            Text(
                                R.string.sign_in_info.localized(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (settingsOpen) {
                    if (entry.kind == CredentialKind.API_KEY) {
                        Text(R.string.muted_check_info.localized(), style = MaterialTheme.typography.bodySmall)
                        if (entry.verified) Text(R.string.connection_verified.localized())
                        if (conversation.active) {
                            Text(R.string.checking_connection.localized())
                            OutlinedButton(onClick = conversation::stop) { Text(R.string.cancel.localized()) }
                        } else {
                            Button(
                                enabled = entry.isComplete(provider) && pendingRequest == null,
                                onClick = { requestConnection(ConnectionRequest(provider, entry, checkOnly = true)) },
                            ) { Text(R.string.check_connection.localized()) }
                        }
                        if (checkResult == (provider to false)) {
                            Text(
                                R.string.check_failed.localized(),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Text(R.string.short_lived_check.localized())
                    }
                    if (permissionDenied) Text(R.string.mic_required.localized(), color = MaterialTheme.colorScheme.error)
                }
                if (!settingsOpen) {
                    if (available.isEmpty()) {
                        TextButton(onClick = { settingsOpen = true }) { Text(R.string.setup_service.localized()) }
                    } else {
                        ScrollableTabRow(selectedTabIndex = available.indexOf(selected).coerceAtLeast(0), edgePadding = 0.dp) {
                            available.forEach { choice ->
                                Tab(
                                    selected = choice == selected,
                                    enabled = !conversation.active && pendingRequest == null,
                                    onClick = { callProvider = choice },
                                    text = { Text(choice.displayName) },
                                )
                            }
                        }
                    }
                    SamplePanel(R.string.conversation.localized()) {
                        Text(
                            text = if (permissionDenied) R.string.mic_required.localized() else conversation.status,
                            color =
                                if (permissionDenied || conversation.failed) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        if (conversation.active && conversation.muted) {
                            Text(R.string.muted.localized(), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(8.dp),
                                enabled = conversation.active || (selected != null && pendingRequest == null),
                                onClick = {
                                    if (conversation.active) {
                                        conversation.stop()
                                    } else if (selected != null) {
                                        requestConnection(ConnectionRequest(selected, settings.getValue(selected), checkOnly = false))
                                    }
                                },
                            ) { Text(if (conversation.active) R.string.end.localized() else R.string.start.localized()) }
                            if (conversation.active) {
                                OutlinedButton(
                                    onClick = conversation::toggleMute,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(if (conversation.muted) R.string.unmute.localized() else R.string.mute.localized())
                                }
                            }
                        }
                    }
                    SamplePanel(R.string.transcript.localized()) {
                        if (conversation.transcript.isBlank()) {
                            Text(
                                R.string.transcript_placeholder.localized(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            SelectionContainer { Text(conversation.transcript) }
                        }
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

private data class ServiceSettings(
    val credential: String = "",
    val kind: CredentialKind = CredentialKind.API_KEY,
    val model: String = GeminiSessionConfiguration.DEFAULT_MODEL,
    val verified: Boolean = false,
) {
    fun isComplete(provider: ConversationProvider): Boolean =
        credential.isNotBlank() && (provider != ConversationProvider.GEMINI || model.isNotBlank())

    fun canCall(provider: ConversationProvider): Boolean = isComplete(provider) && (verified || kind == CredentialKind.CLIENT_SECRET)
}

private data class ConnectionRequest(
    val provider: ConversationProvider,
    val settings: ServiceSettings,
    val checkOnly: Boolean,
)

@Composable
private fun Int.localized(vararg args: Any): String = androidx.compose.ui.res.stringResource(this, *args)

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

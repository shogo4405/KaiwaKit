package com.haishinkit.kaiwakit.sample

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.haishinkit.kaiwakit.RealtimeClientSecrets
import com.haishinkit.kaiwakit.RealtimeRequestException
import com.haishinkit.kaiwakit.RealtimeSessionConfiguration
import com.haishinkit.kaiwakit.conversation.ConversationEvent
import com.haishinkit.kaiwakit.conversation.ConversationProvider
import com.haishinkit.kaiwakit.conversation.ConversationSession
import com.haishinkit.kaiwakit.conversation.ConversationState
import com.haishinkit.kaiwakit.conversation.OpenAIConversationSession
import com.haishinkit.kaiwakit.conversation.Speaker
import com.haishinkit.kaiwakit.elevenlabs.ElevenLabsConversationSession
import com.haishinkit.kaiwakit.elevenlabs.ElevenLabsCredential
import com.haishinkit.kaiwakit.gemini.GeminiConversationSession
import com.haishinkit.kaiwakit.gemini.GeminiCredentialKind
import com.haishinkit.kaiwakit.gemini.GeminiSessionConfiguration
import com.haishinkit.kaiwakit.grok.GrokConversationSession
import com.haishinkit.kaiwakit.grok.GrokSessionConfiguration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Foreground-only sample. Switching services never reuses the previous service's credential. */
internal class ConversationController(private val context: Context) {
    var status by mutableStateOf(context.getString(R.string.ready))
        private set
    var active by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var transcript by mutableStateOf("")
        private set
    var muted by mutableStateOf(false)
        private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var call: Job? = null
    private var session: ConversationSession? = null

    fun start(
        credential: String,
        credentialKind: CredentialKind,
        provider: ConversationProvider,
        model: String,
        checkOnly: Boolean,
        onChecked: (Boolean) -> Unit,
    ) {
        if (call != null || credential.isBlank()) return
        active = true
        failed = false
        muted = false
        if (!checkOnly) transcript = ""
        status = context.getString(R.string.connecting_to, provider.displayName)
        call =
            scope.launch(start = CoroutineStart.LAZY) {
                val manager = context.getSystemService(AudioManager::class.java)
                val oldMode = manager.mode
                var current: ConversationSession? = null
                try {
                    manager.mode = AudioManager.MODE_IN_COMMUNICATION
                    val conversation: ConversationSession =
                        when (provider) {
                            ConversationProvider.OPENAI ->
                                OpenAIConversationSession(
                                    context,
                                    RealtimeSessionConfiguration({
                                        if (credentialKind == CredentialKind.API_KEY) {
                                            RealtimeClientSecrets.create(credential)
                                        } else {
                                            credential
                                        }
                                    }),
                                )
                            ConversationProvider.ELEVEN_LABS ->
                                ElevenLabsConversationSession(
                                    context,
                                    if (credentialKind == CredentialKind.API_KEY) {
                                        ElevenLabsCredential.AgentId(credential)
                                    } else {
                                        ElevenLabsCredential.SignedUrl(credential)
                                    },
                                )
                            ConversationProvider.GROK ->
                                GrokConversationSession(context, GrokSessionConfiguration(credentialProvider = { credential }))
                            ConversationProvider.GEMINI ->
                                GeminiConversationSession(
                                    context,
                                    GeminiSessionConfiguration(
                                        credentialProvider = { credential },
                                        credentialKind =
                                            if (credentialKind == CredentialKind.API_KEY) {
                                                GeminiCredentialKind.API_KEY
                                            } else {
                                                GeminiCredentialKind.EPHEMERAL_TOKEN
                                            },
                                        model = model.trim(),
                                    ),
                                )
                        }
                    current = conversation
                    session = conversation
                    if (checkOnly) {
                        conversation.setMicrophoneEnabled(false)
                        conversation.connect()
                        onChecked(true)
                    } else {
                        coroutineScope {
                            val transcriptJob =
                                launch {
                                    conversation.events.collect { event ->
                                        if (event is ConversationEvent.Transcript && event.isFinal) {
                                            val role =
                                                if (event.speaker == Speaker.USER) {
                                                    context.getString(R.string.you)
                                                } else {
                                                    provider.displayName
                                                }
                                            transcript = (transcript + "$role: ${event.text}\n\n").takeLast(32_000)
                                        }
                                    }
                                }
                            conversation.connect()
                            status = context.getString(R.string.connected_to, provider.displayName)
                            conversation.state.first { it == ConversationState.CLOSED }
                            conversation.failure.value?.let { throw it }
                            transcriptJob.cancel()
                            status = context.getString(R.string.stopped)
                        }
                    }
                } catch (_: CancellationException) {
                    status = context.getString(R.string.stopped)
                } catch (cause: RealtimeRequestException) {
                    if (checkOnly) onChecked(false)
                    failed = true
                    status =
                        when (cause.statusCode) {
                            401 -> context.getString(R.string.rejected)
                            403 -> context.getString(R.string.no_access)
                            429 -> context.getString(R.string.rate_limit)
                            else -> context.getString(R.string.http_failure, cause.statusCode)
                        }
                } catch (_: Exception) {
                    if (checkOnly) onChecked(false)
                    failed = true
                    status = context.getString(R.string.provider_failure, provider.displayName)
                } finally {
                    withContext(NonCancellable) {
                        try {
                            current?.close()
                        } finally {
                            manager.mode = oldMode
                        }
                    }
                    if (checkOnly) status = context.getString(R.string.ready)
                    session = null
                    muted = false
                    active = false
                    call = null
                }
            }
        call?.start()
    }

    fun toggleMute() {
        muted = !muted
        session?.setMicrophoneEnabled(!muted)
    }

    fun stop() {
        call?.cancel()
    }

    fun dispose() {
        scope.cancel()
    }
}

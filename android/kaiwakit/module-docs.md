# Module kaiwakit

Native Kotlin APIs for OpenAI Realtime, Gemini Live, Grok Speech to Speech, and ElevenLabs Agents.

Use `ConversationSession` for a shared connection lifecycle, microphone mute,
transcripts, and interruption events. `OpenAIConversationSession` uses WebRTC;
`GeminiConversationSession`, `GrokConversationSession`, and `ElevenLabsConversationSession` use WebSocket.
The host application grants microphone permission and configures audio routing.
Create a new session for each call and close it when the call ends.

The lower-level `RealtimeSession` API exposes OpenAI-specific events and media
streams for applications that manage their own audio pipeline.

## Shared SDK API

`OpenAIConversationSession`, `GeminiConversationSession`, `GrokConversationSession`, and `ElevenLabsConversationSession` implement
`ConversationSession`. They own capture/playback; the host owns permission and
audio routing. Subscribe to `events` and `failure` before connecting. Transcript
text is cumulative for each segment; show `isFinal` events for completed text.

```kotlin
val session: ConversationSession = GeminiConversationSession(
    context,
    GeminiSessionConfiguration(credentialProvider = { backend.fetchGeminiEphemeralToken() },
        credentialKind = GeminiCredentialKind.EPHEMERAL_TOKEN),
)
session.connect()
session.setMicrophoneEnabled(false)
session.close()
```

Create a fresh session per call. Use `OpenAIConversationSession(context,
RealtimeSessionConfiguration(...))` for OpenAI with the same lifecycle.

For Grok, fetch an [xAI ephemeral token](https://docs.x.ai/developers/model-capabilities/audio/ephemeral-tokens)
from your backend for each call. An interruption clears queued audio locally.
Grok may retain the full response in the provider-side conversation history.

```kotlin
val session: ConversationSession = GrokConversationSession(
    context,
    GrokSessionConfiguration(credentialProvider = { backend.fetchGrokEphemeralToken() }),
)
```

For ElevenLabs, use a public agent ID or a backend-issued signed WebSocket URL
with `ElevenLabsConversationSession`. Configure the agent for 16 kHz PCM input and
PCM output, and enable user transcript and agent response events for captions. Agent response
transcripts can include generated words still queued when playback is interrupted.

## Lower-level OpenAI SDK usage

```kotlin
val session = RealtimeSession(
    context,
    RealtimeSessionConfiguration(
        clientSecretProvider = { backend.fetchFreshRealtimeClientSecret() },
    ),
)
```

For local development, `clientSecretProvider = { RealtimeClientSecrets.create(apiKey) }`
provides the same API-key flow as the sample. This helper mints a fresh audio
credential; it does not store the key. HTTP failures expose a safe
`RealtimeRequestException.statusCode` without the server response body.

The host requests microphone permission and configures `AudioManager` for
communication. Configure the capture mixer for 48 kHz mono **before** registering
`session.outgoing`:

```kotlin
val mixer = MediaMixer(context)
mixer.audioMixerSettings = AudioMixerSettings(sampleRate = 48_000, channels = 1)
mixer.registerOutput(session.outgoing)
```

HaishinKit.kt 0.21.2 defaults to a 48 kHz stereo mix and propagates that format to
the outgoing stream at registration. The output format cannot be changed after
capture starts or an output is registered. A plain `AudioSource` must already
provide PCM in the mixer's output format. If a custom capture source or wrapper
has a different input format, implement `PcmAudioSource` and expose its actual
`audioFormat` (or forward the wrapped source's format) so the mixer can convert
it correctly. `AudioRecordSource` already implements this interface.

Use a 48 kHz capture source for mono voice and subscribe to `session.events`
before `connect()`.
Incoming audio plays through `session.incoming` without attaching a video view.
`connect()` returns when the audio track, data channel, and media pipelines are
ready. Begin capture after it returns.

`state` and `failure` are `StateFlow`s. `events` is a non-replaying `SharedFlow`;
unknown event types and fields remain accessible through `RealtimeEvent.payload`.
Use `send(JsonObject)` to send client events. Audio travels over the Opus media
track, not JSON messages. Slow event consumers cause a reported failure rather
than unbounded buffering.

On stop or transport failure, stop capture, call `session.close()`, unregister the
outgoing stream, release the microphone/mixer, and restore the previous audio
mode. `close()` cancels connection setup and waits for transport/media cleanup.
It does not own the host's microphone. Create a new session for each call. The native sample demonstrates the complete foreground lifecycle.


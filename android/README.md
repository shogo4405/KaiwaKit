# 🤖 KaiwaKit for Android

Native Kotlin voice conversations with **OpenAI Realtime**, **Gemini Live**, **Grok Speech to Speech**, and **ElevenLabs Agents**.
The SDK and Jetpack Compose sample build independently of the Swift package.

Grok and ElevenLabs are available on the development branch. The published 1.1.0 package includes OpenAI and Gemini.

## 📦 Library

Install through JitPack using the [root README](../README.md). Detailed API and
integration guidance live in [Dokka](https://shogo4405.github.io/KaiwaKit/android/),
generated automatically from version tags.

- Android 10 / API 29+.
- OpenAI uses WebRTC. Gemini, Grok, and ElevenLabs use WebSocket.
- HaishinKit.kt 0.21.2 provides `RtcDuplexSession` and `RtcWebSocket`.

## 🖼️ Sample

1. Open `android/` in Android Studio and select the `app` run configuration.
2. Choose OpenAI, Gemini, Grok, or ElevenLabs, then enter the requested credential. ElevenLabs uses a public agent ID or a backend-issued signed WebSocket URL and requires 16 kHz PCM input and PCM output.
3. For Gemini, choose a Live model available to your account.
4. Start the conversation and grant microphone permission. Use **Mute** or **Stop** as needed.

Credentials and transcripts stay in memory. Leaving the foreground ends the call.
Use headphones while evaluating echo behavior; device audio quality still needs
real-device testing.

## 🛠️ Development

Use JDK 17+, Android SDK 37, and a physical device for audio testing. HaishinKit.kt
is downloaded from JitPack; a local checkout, NDK, or CMake is not required.

```sh
./gradlew ktlintCheck :kaiwakit:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

See [documentation and publication setup](../docs/README.md) for API generation
and publishing. The SDK uses the shared `ConversationSession` lifecycle; the
sample owns microphone permission and communication audio routing.

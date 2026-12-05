# <img src="Examples/Shared/Assets.xcassets/KaiwaMark.imageset/KaiwaMark.png" width="36" height="36" alt="" /> KaiwaKit

[日本語](README.ja.md)

[![Stars](https://img.shields.io/github/stars/shogo4405/KaiwaKit?style=social)](https://github.com/shogo4405/KaiwaKit/stargazers)
[![SwiftPM](https://img.shields.io/badge/SwiftPM-supported-F05138?logo=swift&logoColor=white)](Package.swift)
[![JitPack](https://jitpack.io/v/shogo4405/KaiwaKit.svg)](https://jitpack.io/#shogo4405/KaiwaKit)
[![macOS](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml/badge.svg?branch=main)](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml)
[![Android](https://github.com/shogo4405/KaiwaKit/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/shogo4405/KaiwaKit/actions/workflows/android.yml)
[![API docs](https://github.com/shogo4405/KaiwaKit/actions/workflows/documentation.yml/badge.svg)](https://github.com/shogo4405/KaiwaKit/actions/workflows/documentation.yml)
[![License](https://img.shields.io/badge/License-BSD%203--Clause-blue.svg)](LICENSE)

**Built entirely with AI, for AI voice applications.**

Native Swift and Kotlin libraries for real-time voice conversations with **OpenAI Realtime**, **Gemini Live**, **Grok Speech to Speech**, and **ElevenLabs Agents**, built on HaishinKit.

Grok and ElevenLabs are available on the development branch. The published 1.1.0 packages and sample release include OpenAI and Gemini.

## ✨ Features

- OpenAI over WebRTC, with Gemini, Grok, and ElevenLabs over WebSocket.
- A shared conversation API for connection lifecycle, mute, transcripts, and interruptions.
- Full-duplex microphone capture and AI audio playback, with lower-level OpenAI events available when needed.

## 📦 Installation

The examples below use **1.1.0**. Use the `main` branch in SwiftPM or
`main-SNAPSHOT` in JitPack only for development snapshots.

### 🍎 Swift Package Manager

In Xcode, add `https://github.com/shogo4405/KaiwaKit` as a package dependency, or use:

```swift
.package(url: "https://github.com/shogo4405/KaiwaKit", from: "1.1.0")
```

Add the `KaiwaKit` product to your target. Requires Swift 6 and iOS 15+ or macOS 12+; see [Package.swift](Package.swift) for all supported platforms.

### 🤖 Android · JitPack

Add JitPack to `dependencyResolutionManagement.repositories` in `settings.gradle.kts`:

```kotlin
maven { url = uri("https://jitpack.io") }
```

Then add the library to your app:

```kotlin
implementation("com.github.shogo4405:KaiwaKit:1.1.0")
```

Requires Android 10 / API 29+. Android and Apple are separate native SDKs; KMP/CMP is not required.

## 📚 API documentation

- [Swift · DocC](https://shogo4405.github.io/KaiwaKit/swift/documentation/kaiwakit/)
- [Android · Dokka](https://shogo4405.github.io/KaiwaKit/android/)

API references are generated and published when a tag is pushed. See
[documentation generation](docs/README.md) for local builds and manual previews,
and the [changelog](CHANGELOG.md) for release and migration notes.

## 🖼️ Examples

- [Apple](Examples/): SwiftUI voice-chat sample for iOS 16+ and macOS 13.5+. Open `Examples/Examples.xcodeproj` and select **Kaiwa Example**.
- [Android](android/README.md): Jetpack Compose voice-chat sample. Open `android/` in Android Studio.

Download the Apple Silicon app from [GitHub Releases](https://github.com/shogo4405/KaiwaKit/releases). Development snapshots are also available as the **KaiwaKit-macOS-arm64** artifact in [macOS builds](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml).

Open API settings from the gear icon to configure OpenAI, Gemini, Grok, or ElevenLabs. Check the connection when using an API key, then select a service on the conversation screen. Short-lived credentials are checked when the call starts. The sample follows the system language (Japanese or English). For Grok in a client app, use an [xAI ephemeral token](https://docs.x.ai/developers/model-capabilities/audio/ephemeral-tokens) issued by your backend. For ElevenLabs, use a public agent ID or a backend-issued signed WebSocket URL. The agent must use 16 kHz PCM input and PCM output.

![KaiwaKit macOS conversation screen in dark mode](docs/images/macos-conversation-en.png)

*The macOS sample’s conversation screen. The gear icon opens API settings.*

## 🛠️ Development

Use `Examples/LocalDevelopment.xcworkspace` to work with a neighboring HaishinKit.swift checkout. Android downloads HaishinKit.kt from JitPack. See [build and verification instructions](docs/README.md#-verification).

This is an experimental library. Test audio quality on your target devices and use headphones while evaluating echo behavior.

## 📄 License

BSD-3-Clause

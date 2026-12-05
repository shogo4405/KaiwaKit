# <img src="Examples/Shared/Assets.xcassets/KaiwaMark.imageset/KaiwaMark.png" width="36" height="36" alt="" /> KaiwaKit

[English](README.md)

[![Stars](https://img.shields.io/github/stars/shogo4405/KaiwaKit?style=social)](https://github.com/shogo4405/KaiwaKit/stargazers)
[![SwiftPM](https://img.shields.io/badge/SwiftPM-supported-F05138?logo=swift&logoColor=white)](Package.swift)
[![JitPack](https://jitpack.io/v/shogo4405/KaiwaKit.svg)](https://jitpack.io/#shogo4405/KaiwaKit)
[![macOS](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml/badge.svg?branch=main)](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml)
[![Android](https://github.com/shogo4405/KaiwaKit/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/shogo4405/KaiwaKit/actions/workflows/android.yml)
[![API docs](https://github.com/shogo4405/KaiwaKit/actions/workflows/documentation.yml/badge.svg)](https://github.com/shogo4405/KaiwaKit/actions/workflows/documentation.yml)
[![License](https://img.shields.io/badge/License-BSD%203--Clause-blue.svg)](LICENSE)

**KaiwaKit は、AI 音声アプリのために、すべて AI で開発したライブラリです。**

HaishinKit を基盤に、**OpenAI Realtime**、**Gemini Live**、**Grok Speech to Speech**、**ElevenLabs Agents** を使ったリアルタイム音声会話を実装できる、Swift と Kotlin のネイティブライブラリです。

Grok と ElevenLabs は開発ブランチで利用できます。公開済みの 1.1.0 のパッケージとサンプルは OpenAI と Gemini に対応しています。

## ✨ 主な機能

- OpenAI には WebRTC、Gemini、Grok、ElevenLabs には WebSocket で接続できます。
- 共通の会話 API で、接続の開始・終了、ミュート、文字起こし、割り込みを扱えます。
- マイク入力と AI の音声再生を同時に行えます。必要に応じて OpenAI の低レベルイベントも利用できます。

## 📦 インストール

以下の例はリリース版 **1.1.0** を使います。SwiftPM の `main` ブランチと JitPack の `main-SNAPSHOT` は開発版を試すときに使えます。

### 🍎 Swift Package Manager

Xcode で `https://github.com/shogo4405/KaiwaKit` をパッケージ依存関係に追加するか、`Package.swift` に以下を記述します。

```swift
.package(url: "https://github.com/shogo4405/KaiwaKit", from: "1.1.0")
```

対象ターゲットに `KaiwaKit` プロダクトを追加します。Swift 6 と、iOS 15 以降または macOS 12 以降が必要です。対応プラットフォームの一覧は [Package.swift](Package.swift) を参照してください。

### 🤖 Android · JitPack

`settings.gradle.kts` の `dependencyResolutionManagement.repositories` に JitPack を追加します。

```kotlin
maven { url = uri("https://jitpack.io") }
```

アプリの依存関係にライブラリを追加します。

```kotlin
implementation("com.github.shogo4405:KaiwaKit:1.1.0")
```

Android 10（API 29）以降が必要です。Android 版と Apple 版はそれぞれネイティブ SDK として利用でき、Kotlin Multiplatform や Compose Multiplatform は不要です。

## 📚 API ドキュメント

- [Swift · DocC](https://shogo4405.github.io/KaiwaKit/swift/documentation/kaiwakit/)
- [Android · Dokka](https://shogo4405.github.io/KaiwaKit/android/)

タグを push すると API リファレンスが生成・公開されます。ローカルでの生成とプレビューは [ドキュメント生成手順](docs/README.md)、リリース情報と移行時の注意点は [変更履歴](CHANGELOG.md) を参照してください。

## 🖼️ サンプルアプリ

- [Apple](Examples/) — SwiftUI の音声会話サンプルです。iOS 16 以降と macOS 13.5 以降に対応しています。Xcode で `Examples/Examples.xcodeproj` を開き、**Kaiwa Example** スキームを選択します。
- [Android](android/README.md) — Jetpack Compose の音声会話サンプルです。Android Studio で `android/` を開きます。

Apple Silicon 版のアプリは [GitHub Releases](https://github.com/shogo4405/KaiwaKit/releases) からダウンロードできます。開発版は [macOS ビルド](https://github.com/shogo4405/KaiwaKit/actions/workflows/macos.yml) の **KaiwaKit-macOS-arm64** アーティファクトとして入手できます。

歯車アイコンから API 設定を開き、OpenAI、Gemini、Grok、ElevenLabs のいずれかを設定します。API キーは設定画面で接続を確認し、会話画面でサービスを選びます。短期認証情報は通話開始時に確認します。表示はシステム言語に合わせて日本語または英語に切り替わります。クライアントアプリで Grok を使う場合は、バックエンドで発行した [xAI の短期トークン](https://docs.x.ai/developers/model-capabilities/audio/ephemeral-tokens) を使います。 ElevenLabs では公開エージェント ID またはバックエンドが発行した署名付き WebSocket URL を使います。エージェントの入力音声は 16 kHz PCM、出力音声は PCM に設定します。

![日本語のダークモードで表示した KaiwaKit macOS の会話画面](docs/images/macos-conversation-ja.png)

*macOS サンプルの会話画面。右上の歯車アイコンから API 設定を開けます。*

## 🛠️ 開発

隣のディレクトリにチェックアウトした HaishinKit.swift と一緒に開発するには、`Examples/LocalDevelopment.xcworkspace` を使います。Android 版は JitPack から HaishinKit.kt を取得します。詳しくは [ビルドと検証の手順](docs/README.md#-verification) を参照してください。

このライブラリは実験段階です。対象端末で音質を確認し、エコーを評価するときはヘッドホンを使用してください。

## 📄 ライセンス

BSD-3-Clause

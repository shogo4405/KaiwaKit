import AVFoundation
import KaiwaKit
import SwiftUI
#if os(iOS)
import UIKit
#endif

@MainActor
final class ContentViewModel: ObservableObject {
    enum CredentialKind: String, CaseIterable, Identifiable {
        case apiKey, shortLivedToken
        var id: String { rawValue }
        func label(_ provider: ConversationProvider) -> LocalizedStringKey {
            if provider == .elevenLabs { return self == .apiKey ? "Public agent ID" : "Signed WebSocket URL" }
            return self == .apiKey ? "API key (local development)" : (provider == .openAI ? "Realtime client secret" : "Ephemeral token")
        }
    }
    @Published private(set) var state: ConversationState = .idle
    @Published private(set) var lines = ""
    @Published private(set) var errorMessage: String?
    @Published private(set) var muted = false
    struct Settings {
        var credential = ""
        var kind = CredentialKind.apiKey
        var model = GeminiSessionConfiguration.defaultModel
        var verified = false

        func isComplete(for provider: ConversationProvider) -> Bool {
            !credential.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
                (provider != .gemini || !model.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
        }
    }

    @Published var showSettings = false
    @Published var settingsProvider = ConversationProvider.openAI
    @Published var provider = ConversationProvider.openAI
    @Published private(set) var settings: [ConversationProvider: Settings] = [:]
    @Published private(set) var checkingProvider: ConversationProvider?
    @Published private(set) var checkError: (provider: ConversationProvider, message: String)?
    private var callProvider = ConversationProvider.openAI

    var active: Bool { state == .connecting || state == .connected || state == .closing }
    var availableProviders: [ConversationProvider] {
        ConversationProvider.allCases.filter {
            let value = settings[$0, default: Settings()]
            return value.isComplete(for: $0) && (value.verified || value.kind == .shortLivedToken)
        }
    }
    var canConnect: Bool { !active && availableProviders.contains(provider) }

    func update(_ provider: ConversationProvider, _ change: (inout Settings) -> Void) {
        guard !active else { return }
        var value = settings[provider, default: Settings()]
        change(&value)
        value.verified = false
        settings[provider] = value
        checkError = nil
        selectAvailableProvider()
    }

    private func selectAvailableProvider() {
        if !availableProviders.contains(provider), let first = availableProviders.first {
            provider = first
        }
    }

    var status: String {
        switch state {
        case .idle, .closed: String(localized: "Disconnected")
        case .connecting: String(localized: "Connecting…")
        case .connected: String(localized: "Listening to \(callProvider.name)")
        case .closing: String(localized: "Disconnecting…")
        }
    }
    private var session: (any ConversationSession)?
    private var callTask: Task<Void, Never>?
    func connect() {
        guard canConnect else { return }
        start(provider, checking: false)
    }

    func checkConnection(_ provider: ConversationProvider) {
        guard !active, let value = settings[provider], value.kind == .apiKey,
              value.isComplete(for: provider) else { return }
        checkingProvider = provider
        checkError = nil
        start(provider, checking: true)
    }

    private func start(_ selectedProvider: ConversationProvider, checking: Bool) {
        let settings = settings[selectedProvider, default: Settings()]
        let value = settings.credential.trimmingCharacters(in: .whitespacesAndNewlines)
        let selectedKind = settings.kind
        let selectedModel = settings.model.trimmingCharacters(in: .whitespacesAndNewlines)
        callProvider = selectedProvider
        if !checking {
            lines = ""
            errorMessage = nil
        }
        muted = checking
        state = .connecting
        callTask = Task {
            var conversation: (any ConversationSession)?
            do {
                guard await AVCaptureDevice.requestAccess(for: .audio) else { throw CallError.microphonePermission }
                try Task.checkCancellation()
                #if os(iOS)
                let audioSession = AVAudioSession.sharedInstance()
                try audioSession.setCategory(.playAndRecord, mode: .voiceChat, options: [.defaultToSpeaker, .allowBluetoothHFP])
                try audioSession.setActive(true)
                UIApplication.shared.isIdleTimerDisabled = true
                #endif
                let current: any ConversationSession
                switch selectedProvider {
                case .openAI:
                    current = OpenAIConversationSession(configuration: RealtimeSessionConfiguration(
                        apiKey: selectedKind == .apiKey ? value : nil,
                        clientSecret: selectedKind == .shortLivedToken ? value : nil))
                case .grok:
                    current = GrokConversationSession(configuration: GrokSessionConfiguration(credential: value))
                case .elevenLabs:
                    let credential: ElevenLabsCredential
                    if selectedKind == .apiKey {
                        credential = .agentID(value)
                    } else {
                        guard let url = URL(string: value) else { throw URLError(.badURL) }
                        credential = .signedURL(url)
                    }
                    current = ElevenLabsConversationSession(credential: credential)
                case .gemini:
                    current = GeminiConversationSession(configuration: GeminiSessionConfiguration(
                        credential: selectedKind == .apiKey ? .apiKey(value) : .ephemeralToken(value), model: selectedModel))
                }
                conversation = current; session = current
                if checking { await current.setMicrophoneEnabled(false) }
                let events = current.events
                try await current.connect()
                try Task.checkCancellation()
                if checking {
                    self.settings[selectedProvider]?.verified = true
                    selectAvailableProvider()
                } else {
                    state = .connected
                }
                if !checking {
                    for try await event in events {
                        try Task.checkCancellation()
                        if case .transcript(let speaker, let text, let isFinal) = event, isFinal {
                            let role = speaker == .user ? String(localized: "You") : selectedProvider.name
                            lines = String((lines + "\(role): \(text)\n\n").suffix(32_000))
                        }
                    }
                }
            } catch {
                if !Task.isCancelled {
                    let message = (error as? CallError)?.errorDescription ??
                        String(localized: "Connection failed. Check the network, credentials, and model.")
                    if checking {
                        self.settings[selectedProvider]?.verified = false
                        checkError = (selectedProvider, message)
                        selectAvailableProvider()
                    } else {
                        errorMessage = message
                    }
                }
            }
            state = .closing
            await conversation?.close()
            session = nil
            #if os(iOS)
            UIApplication.shared.isIdleTimerDisabled = false
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            #endif
            state = .closed; muted = false; checkingProvider = nil; callTask = nil
        }
    }
    func toggleMute() {
        muted.toggle()
        let enabled = !muted
        Task { await session?.setMicrophoneEnabled(enabled) }
    }
    func close() { guard callTask != nil else { return }; state = .closing; callTask?.cancel(); Task { await session?.close() } }
    private enum CallError: LocalizedError {
        case microphonePermission
        var errorDescription: String? { String(localized: "Allow microphone access in System Settings to start a voice conversation.") }
    }
}

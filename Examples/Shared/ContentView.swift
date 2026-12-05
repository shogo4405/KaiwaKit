import SwiftUI
import KaiwaKit

struct ContentView: View {
    @StateObject private var model = ContentViewModel()
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.colorScheme) private var colorScheme

    // Astryx semantic tokens: https://astryx.atmeta.com/docs/tokens
    private var dark: Bool { colorScheme == .dark }
    private var pageColor: Color { Color(white: Double(dark ? 0x1B : 0xF1) / 255) }
    private var surface: Color { Color(white: Double(dark ? 0x26 : 0xFF) / 255) }
    private var accent: Color { Color(white: Double(dark ? 0xF1 : 0x1B) / 255) }
    private var onAccent: Color { dark ? Color(white: 17.0 / 255) : .white }
    private var secondaryText: Color { Color(white: Double(dark ? 0x9E : 0x47) / 255) }
    private var outline: Color { dark ? .white.opacity(0.10) : .black.opacity(0.06) }
    private var panelShape: RoundedRectangle { RoundedRectangle(cornerRadius: 12) }

    var body: some View {
        compactLayout
        #if os(macOS)
        .frame(minWidth: 480, minHeight: 560)
        #endif
        .sheet(isPresented: $model.showSettings) {
            ScrollView { connectionPanel.padding(20) }
            #if os(macOS)
            .frame(width: 480, height: 520)
            #endif
            .interactiveDismissDisabled(model.active)
        }
        .background(pageColor.ignoresSafeArea())
        .tint(accent)
        .onDisappear { model.close() }
        .onChange(of: scenePhase) { phase in
            if phase == .background { model.close() }
        }
    }

    private var compactLayout: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                header
                serviceTabs
                if !model.active { sessionPanel }
                transcript
                    .background(surface, in: panelShape)
                    .overlay { panelShape.strokeBorder(outline).allowsHitTesting(false) }
            }
            .frame(maxWidth: 560)
            .padding(20)
            .frame(maxWidth: .infinity)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if model.active {
                sessionPanel
                    .frame(maxWidth: 560)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 8)
                    .frame(maxWidth: .infinity)
                    .background(pageColor)
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 12) {
                Image("KaiwaMark")
                    .resizable()
                    .frame(width: 40, height: 40)
                    .clipShape(RoundedRectangle(cornerRadius: 10))
                    .accessibilityHidden(true)
                Text("KaiwaKit")
                    .font(.largeTitle.bold())
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button {
                    model.settingsProvider = model.provider
                    model.showSettings = true
                } label: {
                    Image(systemName: "gearshape")
                        .frame(minWidth: 44, minHeight: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("API settings")
                .disabled(model.active)
            }
            Text("Talk with OpenAI, Gemini, Grok, or ElevenLabs. Responses use an AI-generated voice.")
                .foregroundStyle(secondaryText)
        }
    }

    private var serviceTabs: some View {
        Group {
            if model.availableProviders.isEmpty {
                Button("Set up an AI service") { model.showSettings = true }
                    .buttonStyle(.bordered)
            } else {
                Picker("AI service", selection: $model.provider) {
                    ForEach(model.availableProviders) { provider in
                        Text(provider.name).tag(provider)
                    }
                }
                .pickerStyle(.segmented)
                .disabled(model.active)
            }
        }
    }

    private func apiKeysURL(for provider: ConversationProvider) -> URL {
        switch provider {
        case .openAI: URL(string: "https://platform.openai.com/api-keys")!
        case .gemini: URL(string: "https://aistudio.google.com/apikey")!
        case .grok: URL(string: "https://console.x.ai/")!
        case .elevenLabs: URL(string: "https://elevenlabs.io/app/agents")!
        }
    }

    private var connectionPanel: some View {
        let provider = model.settingsProvider
        let settings = model.settings[provider, default: .init()]
        return VStack(alignment: .leading, spacing: 16) {
            HStack {
                Text("API settings").font(.title2.bold())
                Spacer()
                Button("Done") { model.showSettings = false }.disabled(model.active)
            }
            Group {
                Picker("AI service", selection: $model.settingsProvider) {
                    ForEach(ConversationProvider.allCases) { provider in
                        Text(provider.name).tag(provider)
                    }
                }
                .pickerStyle(.menu)
                if provider == .gemini {
                    TextField("Gemini Live model", text: settingBinding(provider, \.model))
                        .textFieldStyle(.roundedBorder)
                        .autocorrectionDisabled()
                }
                Picker("Credential", selection: Binding(
                    get: { model.settings[provider, default: .init()].kind },
                    set: { kind in model.update(provider) { $0.kind = kind; $0.credential = "" } }
                )) {
                    ForEach(ContentViewModel.CredentialKind.allCases) { kind in
                        Text(kind.label(provider)).tag(kind)
                    }
                }
                .pickerStyle(.menu)
                SecureField("Enter your credential", text: settingBinding(provider, \.credential))
                    .textFieldStyle(.roundedBorder)
                    .autocorrectionDisabled()
            }
            .disabled(model.active)

            Text("Credentials stay in memory. Provider API usage charges apply.")
                .font(.footnote)
                .foregroundStyle(secondaryText)
            Link(destination: apiKeysURL(for: provider)) {
                if provider == .elevenLabs { Text("Open ElevenLabs Agents") }
                else { Text("Open \(provider.name) API keys") }
            }
            .disabled(model.active)
            if provider == .openAI {
                DisclosureGroup("About ChatGPT sign-in") {
                    Text("ChatGPT sign-in is documented for the Responses API. This sample uses an API key or a short-lived credential for Realtime.")
                        .font(.footnote)
                }
            }
            if settings.kind == .apiKey {
                Text("A connection check opens a brief session with the microphone muted.")
                    .font(.footnote)
                if settings.verified {
                    Label("Connection verified", systemImage: "checkmark.circle")
                }
                if model.checkingProvider == provider {
                    ProgressView("Checking connection…")
                    Button("Cancel") { model.close() }
                } else {
                    Button("Check connection") { model.checkConnection(provider) }
                        .buttonStyle(.borderedProminent)
                        .disabled(!settings.isComplete(for: provider) || model.active)
                }
            } else {
                Text("Short-lived credentials are checked when you start a conversation.")
                    .font(.footnote)
            }
            if model.checkError?.provider == provider, let message = model.checkError?.message {
                Text(message).foregroundStyle(.red)
            }
        }
    }

    private func settingBinding(
        _ provider: ConversationProvider,
        _ field: WritableKeyPath<ContentViewModel.Settings, String>
    ) -> Binding<String> {
        Binding(
            get: { model.settings[provider, default: .init()][keyPath: field] },
            set: { value in model.update(provider) { $0[keyPath: field] = value } }
        )
    }

    private var sessionPanel: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Conversation")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            HStack(spacing: 8) {
                if model.state == .connecting || model.state == .closing {
                    ProgressView()
                        .controlSize(.small)
                        .accessibilityHidden(true)
                } else {
                    Image(systemName: model.state == .connected && !model.muted ? "mic.fill" : "mic.slash")
                        .foregroundStyle(accent)
                        .accessibilityHidden(true)
                }
                if model.state == .connected && model.muted {
                    Text("Microphone muted")
                } else {
                    Text(model.status)
                }
            }
            .font(.subheadline.weight(.semibold))
            if let errorMessage = model.errorMessage {
                Label(errorMessage, systemImage: "exclamationmark.circle")
                    .foregroundStyle(.red)
                    .textSelection(.enabled)
            }
            if model.active {
                Button { model.toggleMute() } label: {
                    Text(model.muted ? LocalizedStringKey("Unmute microphone") : LocalizedStringKey("Mute microphone"))
                        .frame(minHeight: 32)
                }
                    .disabled(model.state != .connected)
                    .buttonStyle(.bordered)
                    .controlSize(.large)
                Button(role: .destructive) { model.close() } label: {
                    Text("End conversation")
                        .frame(minHeight: 32)
                }
                    .disabled(model.state == .closing)
                    .buttonStyle(.bordered)
                    .controlSize(.large)
            } else {
                Button { model.connect() } label: {
                    Text("Start conversation")
                        .font(.body.weight(.semibold))
                        .foregroundStyle(onAccent)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background(accent, in: RoundedRectangle(cornerRadius: 8))
                        .opacity(model.canConnect ? 1 : 0.45)
                }
                .buttonStyle(.plain)
                .disabled(!model.canConnect)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(surface, in: panelShape)
        .overlay { panelShape.strokeBorder(outline).allowsHitTesting(false) }
    }

    private var transcript: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Transcript")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            if model.lines.isEmpty {
                Text("Your conversation will appear here.")
                    .foregroundStyle(secondaryText)
            } else {
                Text(model.lines)
                    .textSelection(.enabled)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

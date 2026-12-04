import SwiftUI
import KaiwaKit

struct ContentView: View {
    @StateObject private var model = ContentViewModel()
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.colorScheme) private var colorScheme

    private let primary = Color(red: 0.0, green: 0.39, blue: 0.35)

    private var accent: Color {
        colorScheme == .dark ? Color(red: 0.38, green: 0.87, blue: 0.80) : primary
    }

    var body: some View {
        Group {
            #if os(macOS)
            GeometryReader { geometry in
                if geometry.size.width >= 760 {
                    wideLayout
                } else {
                    compactLayout
                }
            }
            .frame(minWidth: 480, minHeight: 560)
            #else
            compactLayout
            #endif
        }
        .background(accent.opacity(0.07).ignoresSafeArea())
        .tint(accent)
        .onDisappear { model.close() }
        .onChange(of: scenePhase) { phase in
            if phase == .background { model.close() }
        }
    }

    #if os(macOS)
    private var wideLayout: some View {
        VStack(alignment: .leading, spacing: 24) {
            header
            HStack(alignment: .top, spacing: 20) {
                ScrollView {
                    connectionPanel
                        .padding(4)
                }
                .frame(width: 330)
                VStack(spacing: 16) {
                    sessionPanel
                    ScrollView { transcript }
                        .frame(maxHeight: .infinity)
                        .background(.background, in: RoundedRectangle(cornerRadius: 18))
                }
            }
        }
        .padding(24)
    }
    #endif

    private var compactLayout: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                header
                connectionPanel
                if !model.active { sessionPanel }
                transcript
                    .background(.background, in: RoundedRectangle(cornerRadius: 18))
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
                    .background(.background)
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 6) {
            Label("KaiwaKit", systemImage: "waveform")
                .font(.largeTitle.bold())
                .accessibilityAddTraits(.isHeader)
            Text("Talk with OpenAI or Gemini. Responses use an AI-generated voice.")
                .foregroundStyle(.secondary)
        }
    }

    private var connectionPanel: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Connection")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            Picker("Service", selection: $model.provider) {
                ForEach(ConversationProvider.allCases) { provider in
                    Text(provider.name).tag(provider)
                }
            }
            .pickerStyle(.segmented)
            if model.provider == .gemini {
                TextField("Gemini Live model", text: $model.model)
                    .textFieldStyle(.roundedBorder)
                    .autocorrectionDisabled()
            }
            Picker("Credential", selection: $model.credentialKind) {
                ForEach(ContentViewModel.CredentialKind.allCases) { kind in
                    Text(kind.label(model.provider)).tag(kind)
                }
            }
            .pickerStyle(.menu)
            SecureField("Enter your credential", text: $model.credential)
                .textFieldStyle(.roundedBorder)
                .autocorrectionDisabled()
            Text("Credentials stay in memory. Provider API usage charges apply.")
                .font(.footnote)
                .foregroundStyle(.secondary)
            Link("Open \(model.provider.name) API keys", destination: model.apiKeysURL)
            if model.provider == .openAI {
                DisclosureGroup("About ChatGPT sign-in") {
                    Text("The documented ChatGPT sign-in flow supports the Responses API. Realtime access through that flow is not confirmed. This sample uses an API key or a short-lived Realtime client secret.")
                        .font(.footnote)
                        .padding(.top, 4)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.background, in: RoundedRectangle(cornerRadius: 18))
        .disabled(model.active)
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
                Text(model.state == .connected && model.muted ? "Microphone muted" : model.status)
            }
            .font(.subheadline.weight(.semibold))
            if let errorMessage = model.errorMessage {
                Label(errorMessage, systemImage: "exclamationmark.circle")
                    .foregroundStyle(.red)
                    .textSelection(.enabled)
            }
            if model.active {
                Button { model.toggleMute() } label: {
                    Text(model.muted ? "Unmute microphone" : "Mute microphone")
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
                        .frame(maxWidth: .infinity, minHeight: 32)
                }
                .disabled(!model.canConnect)
                .buttonStyle(.borderedProminent)
                .tint(primary)
                .controlSize(.large)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.background, in: RoundedRectangle(cornerRadius: 18))
    }

    private var transcript: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Transcript")
                .font(.title2.bold())
                .accessibilityAddTraits(.isHeader)
            if model.lines.isEmpty {
                Text("Your conversation will appear here.")
                    .foregroundStyle(.secondary)
            } else {
                Text(model.lines)
                    .textSelection(.enabled)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

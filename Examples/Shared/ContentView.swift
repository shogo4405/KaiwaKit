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
        .background(pageColor.ignoresSafeArea())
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
                        .background(surface, in: panelShape)
                        .overlay { panelShape.strokeBorder(outline).allowsHitTesting(false) }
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
            }
            Text("Talk with OpenAI or Gemini. Responses use an AI-generated voice.")
                .foregroundStyle(secondaryText)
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
                .foregroundStyle(secondaryText)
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
        .background(surface, in: panelShape)
        .overlay { panelShape.strokeBorder(outline).allowsHitTesting(false) }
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

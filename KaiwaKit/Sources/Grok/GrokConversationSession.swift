import Foundation

/// Configuration for the Grok Speech to Speech API. Obtain ephemeral tokens on
/// your server for a client application.
public struct GrokSessionConfiguration: Sendable {
    public static let defaultModel = "grok-voice-latest"

    let credential: String
    public let model: String

    /// The bearer credential is an ephemeral token or an xAI API key for local development.
    public init(credential: String, model: String = Self.defaultModel) {
        self.credential = credential
        self.model = model
    }
}

/// A Grok voice call over WebSocket. The caller owns microphone permission and audio routing.
@MainActor
public final class GrokConversationSession: ConversationSession {
    private let session: PCMConversationSession
    public var state: ConversationState { session.state }
    public var events: AsyncThrowingStream<ConversationEvent, any Error> { session.events }

    public init(configuration: GrokSessionConfiguration) {
        let socket = URLSessionGeminiSocket()
        session = PCMConversationSession(
            socket: socket, audio: AppleGeminiAudio(),
            open: { try await socket.open(GrokWire.request(configuration)) },
            setup: GrokWire.setup,
            encodeAudio: GrokWire.audio,
            decode: GrokWire.decode
        )
    }

    public func connect() async throws { try await session.connect() }
    public func setMicrophoneEnabled(_ enabled: Bool) async { await session.setMicrophoneEnabled(enabled) }
    public func close() async { await session.close() }
}

import Foundation

/// A Gemini Live voice session. The host grants microphone permission and configures its audio route.
@MainActor
public final class GeminiConversationSession: ConversationSession {
    private let session: PCMConversationSession
    public var state: ConversationState { session.state }
    public var events: AsyncThrowingStream<ConversationEvent, any Error> { session.events }

    public convenience init(configuration: GeminiSessionConfiguration) {
        self.init(configuration: configuration, socket: URLSessionGeminiSocket(), audio: AppleGeminiAudio())
    }

    init(configuration: GeminiSessionConfiguration, socket: any GeminiSocket, audio: any GeminiAudio) {
        session = PCMConversationSession(
            socket: socket, audio: audio,
            open: { try await socket.open(GeminiWire.url(configuration.credential)) },
            setup: { try GeminiWire.setup(configuration.model) },
            encodeAudio: GeminiWire.audio,
            decode: GeminiWire.decode
        )
    }

    public func connect() async throws { try await session.connect() }
    public func setMicrophoneEnabled(_ enabled: Bool) async { await session.setMicrophoneEnabled(enabled) }
    public func close() async { await session.close() }
}

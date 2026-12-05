import Foundation

/// Use a public ElevenLabs agent ID or a short-lived signed WebSocket URL issued by your server.
public enum ElevenLabsCredential: Sendable {
    case agentID(String)
    case signedURL(URL)
}

/// A voice call with a configured ElevenLabs agent. Supports 16 kHz PCM capture and PCM playback.
@MainActor
public final class ElevenLabsConversationSession: ConversationSession {
    private let session: PCMConversationSession
    public var state: ConversationState { session.state }
    public var events: AsyncThrowingStream<ConversationEvent, any Error> { session.events }

    public init(credential: ElevenLabsCredential) {
        let socket = URLSessionGeminiSocket()
        let audio = AppleGeminiAudio()
        session = PCMConversationSession(
            socket: socket, audio: audio,
            open: { try await socket.open(ElevenLabsWire.url(credential)) },
            setup: { ElevenLabsWire.setup },
            encodeAudio: ElevenLabsWire.audio,
            decode: ElevenLabsWire.Decoder().decode,
            configurePlayback: { try audio.setPlaybackSampleRate(Double($0)) },
            drainPlayback: { await audio.drainPlayback() }
        )
    }

    public func connect() async throws { try await session.connect() }
    public func setMicrophoneEnabled(_ enabled: Bool) async { await session.setMicrophoneEnabled(enabled) }
    public func close() async { await session.close() }
}

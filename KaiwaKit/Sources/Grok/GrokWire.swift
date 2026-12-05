import Foundation

enum GrokWire {
    static func request(_ configuration: GrokSessionConfiguration) throws -> URLRequest {
        let credential = configuration.credential.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !credential.isEmpty else { throw RealtimeError.missingCredential }
        guard credential.utf8.allSatisfy({ (33...126).contains($0) }) else { throw ConversationError.protocolMessage }
        let model = configuration.model.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !model.isEmpty else { throw ConversationError.protocolMessage }
        var components = URLComponents()
        components.scheme = "wss"
        components.host = "api.x.ai"
        components.path = "/v1/realtime"
        components.queryItems = [URLQueryItem(name: "model", value: model)]
        components.percentEncodedQuery = components.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
        guard let url = components.url else { throw ConversationError.protocolMessage }
        var request = URLRequest(url: url)
        request.setValue("Bearer \(credential)", forHTTPHeaderField: "Authorization")
        return request
    }

    static func setup() throws -> String {
        try encode([
            "type": "session.update",
            "session": [
                "voice": "eve",
                "turn_detection": ["type": "server_vad"],
                "audio": [
                    "input": [
                        "format": ["type": "audio/pcm", "rate": 16_000],
                        "transcription": ["model": "grok-transcribe"]
                    ],
                    "output": ["format": ["type": "audio/pcm", "rate": 24_000]]
                ]
            ]
        ])
    }

    static func audio(_ bytes: Data) throws -> String {
        try encode(["type": "input_audio_buffer.append", "audio": bytes.base64EncodedString()])
    }

    static func decode(_ text: String, assistantPlaying: Bool = false) throws -> PCMConversationMessage {
        guard text.utf8.count <= 1024 * 1024 else { throw ConversationError.protocolMessage }
        guard let event = try JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any],
              let type = event["type"] as? String else { throw ConversationError.protocolMessage }
        var message = PCMConversationMessage()
        switch type {
        case "session.updated":
            message.setupComplete = true
        case "response.output_audio.delta", "response.audio.delta":
            guard let delta = event["delta"] as? String, let bytes = Data(base64Encoded: delta), bytes.count.isMultiple(of: 2) else {
                throw ConversationError.protocolMessage
            }
            message.audio = [bytes]
        case "conversation.item.input_audio_transcription.completed":
            message.input = event["transcript"] as? String
            message.inputFinished = true
        case "response.output_audio_transcript.done", "response.audio_transcript.done":
            message.output = event["transcript"] as? String
            message.outputFinished = true
        case "input_audio_buffer.speech_started":
            message.interrupted = assistantPlaying
        case "response.done":
            let response = event["response"] as? [String: Any]
            if response?["status"] as? String == "failed" { throw ConversationError.connection }
        case "error":
            throw ConversationError.connection
        default:
            break
        }
        return message
    }

    private static func encode(_ message: [String: Any]) throws -> String {
        String(decoding: try JSONSerialization.data(withJSONObject: message), as: UTF8.self)
    }
}

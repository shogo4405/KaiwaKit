import Foundation

enum ElevenLabsWire {
    private static let host = "api.elevenlabs.io"
    private static let signedHosts = [
        host, "api.eu.residency.elevenlabs.io", "api.in.residency.elevenlabs.io", "api.sg.residency.elevenlabs.io"
    ]
    private static let path = "/v1/convai/conversation"
    static let setup = #"{"type":"conversation_initiation_client_data"}"#

    static func url(_ credential: ElevenLabsCredential) throws -> URL {
        switch credential {
        case .agentID(let value):
            let id = value.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !id.isEmpty else { throw RealtimeError.missingCredential }
            var url = URLComponents()
            url.scheme = "wss"
            url.host = host
            url.path = path
            url.queryItems = [URLQueryItem(name: "agent_id", value: id)]
            url.percentEncodedQuery = url.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
            guard let result = url.url else { throw ConversationError.protocolMessage }
            return result
        case .signedURL(let url):
            guard let parts = URLComponents(url: url, resolvingAgainstBaseURL: false),
                  parts.scheme == "wss", let host = parts.host, signedHosts.contains(host), parts.percentEncodedPath == path,
                  parts.user == nil, parts.password == nil, parts.port == nil || parts.port == 443,
                  parts.fragment == nil else {
                throw ConversationError.protocolMessage
            }
            return url
        }
    }

    static func audio(_ bytes: Data) throws -> String {
        try encode(["user_audio_chunk": bytes.base64EncodedString()])
    }

    final class Decoder {
        private var lastInterruptionID: Int?

        func decode(_ text: String) throws -> PCMConversationMessage {
            guard text.utf8.count <= 1024 * 1024,
                  let event = try JSONSerialization.jsonObject(with: Data(text.utf8)) as? [String: Any],
                  let type = event["type"] as? String else { throw ConversationError.protocolMessage }
            var message = PCMConversationMessage()
            switch type {
            case "conversation_initiation_metadata":
                guard let metadata = event["conversation_initiation_metadata_event"] as? [String: Any],
                      metadata["user_input_audio_format"] as? String == "pcm_16000",
                      let format = metadata["agent_output_audio_format"] as? String,
                      format.hasPrefix("pcm_"), let sampleRate = Int(format.dropFirst(4)),
                      [8_000, 16_000, 22_050, 24_000, 32_000, 44_100, 48_000].contains(sampleRate) else {
                    throw ConversationError.protocolMessage
                }
                message.playbackSampleRate = sampleRate
                message.setupComplete = true
            case "audio":
                let audio = event["audio_event"] as? [String: Any]
                guard let id = audio?["event_id"] as? Int else { throw ConversationError.protocolMessage }
                if let lastInterruptionID, id <= lastInterruptionID { break }
                guard let body = audio?["audio_base_64"] as? String, let bytes = Data(base64Encoded: body),
                      bytes.count.isMultiple(of: 2) else { throw ConversationError.protocolMessage }
                message.audio = [bytes]
            case "user_transcript":
                let transcript = event["user_transcription_event"] as? [String: Any]
                message.input = transcript?["user_transcript"] as? String
                message.inputFinished = true
            case "agent_response":
                let response = event["agent_response_event"] as? [String: Any]
                message.output = response?["agent_response"] as? String
                message.outputFinished = true
            case "interruption":
                guard let interruption = event["interruption_event"] as? [String: Any],
                      let id = interruption["event_id"] as? Int else { throw ConversationError.protocolMessage }
                if let lastInterruptionID, id <= lastInterruptionID { break }
                lastInterruptionID = id
                message.interrupted = true
            case "ping":
                guard let ping = event["ping_event"] as? [String: Any], let eventID = ping["event_id"] as? Int else {
                    throw ConversationError.protocolMessage
                }
                message.reply = try ElevenLabsWire.encode(["type": "pong", "event_id": eventID])
            case "client_error", "error":
                throw ConversationError.connection
            default:
                break
            }
            return message
        }
    }

    private static func encode(_ value: [String: Any]) throws -> String {
        String(decoding: try JSONSerialization.data(withJSONObject: value), as: UTF8.self)
    }
}

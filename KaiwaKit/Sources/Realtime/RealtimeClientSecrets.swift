enum RealtimeClientSecrets {
    static let endpoint: String = "https://api.openai.com/v1/realtime/client_secrets"

    static let manualAPIKeyRequest = Request(
        expiresAfter: .init(anchor: "created_at", seconds: 600),
        session: .init(type: "realtime", model: "gpt-realtime-2.1")
    )

    struct Request: Codable, Sendable {
        struct ExpiresAfter: Codable, Sendable {
            let anchor: String
            let seconds: Int
        }
        struct Session: Codable, Sendable {
            let type: String
            let model: String
            var instructions: String = "You are a friendly assistant."
            var outputModalities: [String] = ["audio"]
        }
        let expiresAfter: ExpiresAfter
        let session: Session
    }

    struct Response: Codable, Sendable {
        let value: String
    }
}

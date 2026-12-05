import Foundation
import Testing
@testable import KaiwaKit

struct ElevenLabsWireTests {
    @Test func restrictsSignedURLsToTheAgentEndpoint() throws {
        let signed = try #require(URL(string: "wss://api.elevenlabs.io/v1/convai/conversation?conversation_signature=test"))
        #expect(try ElevenLabsWire.url(.signedURL(signed)) == signed)
        let agent = try ElevenLabsWire.url(.agentID("agent+test"))
        #expect(agent.query == "agent_id=agent%2Btest")
        let unsafe = try #require(URL(string: "wss://example.com/v1/convai/conversation"))
        #expect(throws: ConversationError.self) { try ElevenLabsWire.url(.signedURL(unsafe)) }
    }

    @Test func decodesFormatsAudioAndHeartbeat() throws {
        let metadata = #"{"type":"conversation_initiation_metadata","conversation_initiation_metadata_event":{"user_input_audio_format":"pcm_16000","agent_output_audio_format":"pcm_44100"}}"#
        let ready = try ElevenLabsWire.decode(metadata)
        #expect(ready.setupComplete && ready.playbackSampleRate == 44_100)
        #expect(throws: ConversationError.self) {
            try ElevenLabsWire.decode(metadata.replacingOccurrences(of: "pcm_16000", with: "ulaw_8000"))
        }
        let audio = try ElevenLabsWire.decode(#"{"type":"audio","audio_event":{"audio_base_64":"AQI="}}"#)
        #expect(audio.audio == [Data([1, 2])])
        let ping = try ElevenLabsWire.decode(#"{"type":"ping","ping_event":{"event_id":7}}"#)
        let reply = try #require(ping.reply)
        let pong = try #require(JSONSerialization.jsonObject(with: Data(reply.utf8)) as? [String: Any])
        #expect(pong["event_id"] as? Int == 7 && pong["type"] as? String == "pong")
    }
}

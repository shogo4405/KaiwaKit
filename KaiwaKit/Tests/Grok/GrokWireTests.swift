import Foundation
import Testing
@testable import KaiwaKit

struct GrokWireTests {
    @Test func authorizationIsOnlyInTheHeader() throws {
        let request = try GrokWire.request(.init(credential: "test-token", model: "model+value"))
        let url = try #require(request.url)
        #expect(url.scheme == "wss")
        #expect(url.host == "api.x.ai")
        #expect(url.path == "/v1/realtime")
        #expect(url.query == "model=model%2Bvalue")
        #expect(request.value(forHTTPHeaderField: "Authorization") == "Bearer test-token")
    }

    @Test func decodesReadinessAudioTranscriptsAndInterruption() throws {
        #expect(try GrokWire.decode(#"{"type":"session.updated"}"#).setupComplete)
        #expect(try GrokWire.decode(#"{"type":"response.output_audio.delta","delta":"AQI="}"#).audio == [Data([1, 2])])
        let input = try GrokWire.decode(#"{"type":"conversation.item.input_audio_transcription.completed","transcript":"Hi"}"#)
        #expect(input.input == "Hi" && input.inputFinished)
        let output = try GrokWire.decode(#"{"type":"response.output_audio_transcript.done","transcript":"Hello"}"#)
        #expect(output.output == "Hello" && output.outputFinished)
        let speechStart = #"{"type":"input_audio_buffer.speech_started"}"#
        #expect(try !GrokWire.decode(speechStart).interrupted)
        #expect(try GrokWire.decode(speechStart, assistantPlaying: true).interrupted)
        #expect(throws: ConversationError.self) {
            try GrokWire.decode(#"{"type":"response.output_audio.delta","delta":"AQ=="}"#)
        }
    }
}

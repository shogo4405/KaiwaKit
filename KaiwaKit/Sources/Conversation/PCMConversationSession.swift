import Foundation

@MainActor
final class PCMConversationSession: ConversationSession {
    private(set) var state: ConversationState = .idle
    var events: AsyncThrowingStream<ConversationEvent, any Error> { output.stream }
    private let open: () async throws -> Void
    private let setup: () throws -> String
    private let encodeAudio: (Data) throws -> String
    private let drainPlayback: (() async -> Void)?
    private let configurePlayback: (Int) throws -> Void
    private let decode: (String) throws -> PCMConversationMessage
    private let socket: any GeminiSocket
    private let audio: any GeminiAudio
    private let output = ConversationEvents()
    private var receiver: Task<Void, Never>?
    private var sender: Task<Void, Never>?
    private var ready: AsyncThrowingStream<Bool, any Error>.Continuation?
    private var pendingMessages: [PCMConversationMessage] = []
    private var inputText = ""
    private var outputText = ""

    init(
        socket: any GeminiSocket, audio: any GeminiAudio,
        open: @escaping () async throws -> Void,
        setup: @escaping () throws -> String,
        encodeAudio: @escaping (Data) throws -> String,
        decode: @escaping (String) throws -> PCMConversationMessage,
        configurePlayback: @escaping (Int) throws -> Void = { _ in },
        drainPlayback: (() async -> Void)? = nil
    ) {
        self.socket = socket
        self.audio = audio
        self.open = open
        self.setup = setup
        self.encodeAudio = encodeAudio
        self.decode = decode
        self.configurePlayback = configurePlayback
        self.drainPlayback = drainPlayback
    }

    func connect() async throws {
        guard state == .idle else { throw ConversationError.closed }
        state = .connecting
        let readiness = AsyncThrowingStream<Bool, any Error>(bufferingPolicy: .bufferingOldest(1)) { ready = $0 }
        do {
            try await open()
            guard state == .connecting else { throw ConversationError.closed }
            receiver = Task { [weak self] in
                guard let self else { return }
                do {
                    while !Task.isCancelled {
                        let message = try decode(await socket.receive())
                        guard state == .connecting || state == .connected else { return }
                        if let reply = message.reply { try await socket.send(reply) }
                        guard state == .connecting || state == .connected else { return }
                        if message.setupComplete && state == .connecting {
                            if let sampleRate = message.playbackSampleRate { try configurePlayback(sampleRate) }
                            ready?.yield(true)
                            ready?.finish()
                        }
                        if state == .connecting {
                            guard pendingMessages.count < 64 else { throw ConversationError.overflow }
                            pendingMessages.append(message)
                        } else { try handle(message) }
                    }
                } catch {
                    guard !Task.isCancelled, state != .closed else { return }
                    if state == .connected, let reason = error as? ConversationError, reason == .closed {
                        sender?.cancel()
                        await drainPlayback?()
                        await close()
                        return
                    }
                    ready?.finish(throwing: error)
                    output.finish(error)
                    await close()
                }
            }
            try await socket.send(setup())
            try await withThrowingTaskGroup(of: Void.self) { group in
                group.addTask {
                    var iterator = readiness.makeAsyncIterator()
                    guard try await iterator.next() != nil else { throw ConversationError.closed }
                }
                group.addTask {
                    try await Task.sleep(nanoseconds: 30_000_000_000)
                    throw ConversationError.timeout
                }
                defer { group.cancelAll() }
                try await group.next()
            }
            try Task.checkCancellation()
            guard state == .connecting else { throw ConversationError.closed }
            let capture = try audio.start()
            sender = Task { [weak self] in
                guard let self else { return }
                do {
                    for try await bytes in capture {
                        try Task.checkCancellation()
                        try await socket.send(encodeAudio(bytes))
                    }
                } catch {
                    guard !Task.isCancelled, state != .closed else { return }
                    // The receive loop owns playback drain after a remote normal close.
                    if state == .connected, let reason = error as? ConversationError, reason == .closed { return }
                    output.finish(error)
                    await close()
                }
            }
            state = .connected
            for message in pendingMessages { try handle(message) }
            pendingMessages.removeAll()
        } catch { output.finish(error); await close(); throw error }
    }
    func setMicrophoneEnabled(_ enabled: Bool) async { audio.setMicrophoneEnabled(enabled) }
    func close() async {
        guard state != .closed else { return }
        state = .closing
        ready?.finish(throwing: ConversationError.closed)
        receiver?.cancel(); sender?.cancel()
        receiver = nil; sender = nil
        socket.close(); audio.close()
        pendingMessages.removeAll()
        output.finish()
        state = .closed
    }
    private func handle(_ message: PCMConversationMessage) throws {
        if message.interrupted { audio.interrupt(); try output.emit(.interrupted) }
        else { for bytes in message.audio { try audio.play(bytes) } }
        if let text = message.input { guard inputText.utf8.count + text.utf8.count <= 65536 else { throw ConversationError.overflow }; inputText += text; try output.emit(.transcript(speaker: .user, text: inputText, isFinal: false)) }
        if let text = message.output { guard outputText.utf8.count + text.utf8.count <= 65536 else { throw ConversationError.overflow }; outputText += text; try output.emit(.transcript(speaker: .assistant, text: outputText, isFinal: false)) }
        if message.inputFinished || message.turnComplete || message.interrupted {
            if !inputText.isEmpty { try output.emit(.transcript(speaker: .user, text: inputText, isFinal: true)) }
            inputText = ""
        }
        if message.outputFinished || message.turnComplete || message.interrupted {
            if !outputText.isEmpty { try output.emit(.transcript(speaker: .assistant, text: outputText, isFinal: true)) }
            outputText = ""
        }
    }
}

struct PCMConversationMessage: Sendable {
    var setupComplete = false
    var playbackSampleRate: Int?
    var reply: String?
    var audio: [Data] = []
    var input: String?
    var output: String?
    var inputFinished = false
    var outputFinished = false
    var turnComplete = false
    var interrupted = false
}

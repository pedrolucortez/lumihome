import Foundation
#if canImport(CryptoKit)
import CryptoKit
#else
import Crypto
#endif

/// As únicas ações que o Mac aceita. Qualquer outro tipo é recusado.
public enum DeckActionType: String, Codable, CaseIterable {
    case openApp = "open_app"
    case playPause = "media_play_pause"
    case next = "media_next"
    case previous = "media_previous"
    case mute
    case volumeUp = "volume_up"
    case volumeDown = "volume_down"
    case lock
    case switchApp = "switch_app"
    case runShortcut = "run_shortcut"
    case openChromeTab = "open_chrome_tab"
    case openChromeBookmark = "open_chrome_bookmark"
    case locateDevice = "locate_device"
}

public struct DeckListItem: Codable, Equatable {
    public var id: String
    public var name: String
    public var icon: String?
    public init(id: String, name: String) {
        self.id = id
        self.name = name
    }
}

public struct DeckState: Codable, Equatable {
    public var volume: Int?
    public var muted: Bool?
    public var front: String?
    public var running: [String]
    public var time: String?
    public var battery: Int?
    public init(volume: Int? = nil, muted: Bool? = nil, front: String? = nil, running: [String] = [],
                time: String? = nil, battery: Int? = nil) {
        self.volume = volume
        self.muted = muted
        self.front = front
        self.running = running
        self.time = time
        self.battery = battery
    }
}

/// O que a sessão precisa do computador. Todas as chamadas chegam na fila que entrega os quadros.
public protocol DeckHost: AnyObject {
    var macId: String { get }
    var macName: String { get }
    var state: DeckState { get }
    func key(forDevice id: String) -> Data?
    /// Código ainda válido, ou nil quando o pareamento está fechado.
    func activePairingCode() -> String?
    func pairingAttemptFailed()
    func completePairing(device: String, name: String, key: Data) -> Bool
    /// Devolve nil em caso de sucesso ou a mensagem de erro para o tablet.
    func perform(_ action: DeckActionType, value: String?, completion: @escaping (String?) -> Void)
    func list(_ what: String, completion: @escaping ([DeckListItem]) -> Void)
}

/// Uma conexão vista do Mac: aperto de mão, pareamento e comandos.
public final class DeckServerSession {
    private enum Phase { case hello, pairing(String), session(String), closed }
    private struct Incoming: Decodable {
        var t: String
        var id: Int?
        var name: String?
        var action: String?
        var value: String?
        var what: String?
    }
    private struct Outgoing: Encodable {
        var t: String
        var id: Int?
        var ok: Bool?
        var error: String?
        var key: String?
        var items: [DeckListItem]?
        var state: DeckState?
    }

    private weak var host: DeckHost?
    private let write: (Data) -> Void
    private let close: () -> Void
    private var phase = Phase.hello
    private var channel: SecureChannel?
    private var decoder = FrameDecoder()
    private var lastState: DeckState?

    /// Tablet autenticado nesta conexão.
    public private(set) var deviceId: String?
    public var onAuthenticated: (() -> Void)?

    public init(host: DeckHost, write: @escaping (Data) -> Void, close: @escaping () -> Void) {
        self.host = host
        self.write = write
        self.close = close
    }

    public func receive(_ data: Data) {
        do {
            for frame in try decoder.append(data) {
                if case .closed = phase { return }
                try handle(frame)
            }
        } catch {
            if case .pairing = phase { host?.pairingAttemptFailed() }
            end()
        }
    }

    public func push(_ state: DeckState) {
        guard deviceId != nil, state != lastState else { return }
        lastState = state
        send(Outgoing(t: "state", state: state))
    }

    public func end() {
        if case .closed = phase { return }
        phase = .closed
        channel = nil
        close()
    }

    private func handle(_ frame: Data) throws {
        switch phase {
        case .hello: try answerHello(frame)
        case .pairing(let device): try pair(device, frame)
        case .session(let device): try command(device, frame)
        case .closed: break
        }
    }

    private func answerHello(_ frame: Data) throws {
        guard let host, let hello = try? JSONDecoder().decode(ClientHello.self, from: frame),
              hello.v == 1, UUID(uuidString: hello.device) != nil else { throw DeckError.badHello }
        let secret: (Data) -> Data
        switch hello.mode {
        case "pair":
            guard let code = host.activePairingCode() else { return refuse("pairing_closed") }
            secret = { DeckCrypto.pairingSecret(code: code, salt: $0) }
        case "session":
            guard let key = host.key(forDevice: hello.device) else { return refuse("unknown_device") }
            secret = { _ in key }
        default: throw DeckError.badHello
        }
        let ephemeral = P256.KeyAgreement.PrivateKey()
        let reply = try JSONEncoder().encode(ServerHello(
            v: 1, eph: ephemeral.publicKey.x963Representation.base64EncodedString(), mac: host.macId, name: host.macName))
        channel = try DeckHandshake.serverChannel(
            privateKey: ephemeral, clientEphemeral: hello.eph, clientHello: frame, serverHello: reply, secret: secret)
        phase = hello.mode == "pair" ? .pairing(hello.device) : .session(hello.device)
        write(FrameDecoder.encode(reply))
    }

    private func refuse(_ reason: String) {
        if let body = try? JSONEncoder().encode(["error": reason]) { write(FrameDecoder.encode(body)) }
        end()
    }

    private func decode(_ frame: Data) throws -> Incoming {
        guard let channel else { throw DeckError.badFrame }
        let plain = try channel.open(frame)
        guard let message = try? JSONDecoder().decode(Incoming.self, from: plain) else { throw DeckError.badFrame }
        return message
    }

    private func pair(_ device: String, _ frame: Data) throws {
        let message = try decode(frame)
        // O código conferiu e pode ter sido gasto em outra conexão enquanto isso.
        guard let host, message.t == "pair", host.activePairingCode() != nil else { return end() }
        let key = DeckCrypto.randomKey()
        let name = String((message.name ?? "Tablet").prefix(60))
        guard host.completePairing(device: device, name: name, key: key) else {
            send(Outgoing(t: "error", error: "O Mac não conseguiu guardar a credencial."))
            return end()
        }
        send(Outgoing(t: "paired", key: key.base64EncodedString()))
        end()
    }

    private func command(_ device: String, _ frame: Data) throws {
        let message = try decode(frame)
        guard let host else { return end() }
        if deviceId == nil {
            deviceId = device
            onAuthenticated?()
            push(host.state)
        }
        switch message.t {
        case "hello": break
        case "ping": send(Outgoing(t: "pong"))
        case "cmd":
            let id = message.id
            guard let action = message.action.flatMap(DeckActionType.init(rawValue:)) else {
                return send(Outgoing(t: "result", id: id, ok: false, error: "Ação não permitida neste Mac."))
            }
            host.perform(action, value: message.value) { [weak self] error in
                self?.send(Outgoing(t: "result", id: id, ok: error == nil, error: error))
            }
        case "list":
            let id = message.id
            host.list(message.what ?? "") { [weak self] items in
                self?.send(Outgoing(t: "list", id: id, items: items))
            }
        default: break
        }
    }

    private func send(_ message: Outgoing) {
        guard let channel, let body = try? JSONEncoder().encode(message),
              let sealed = try? channel.seal(body) else { return }
        write(FrameDecoder.encode(sealed))
    }
}

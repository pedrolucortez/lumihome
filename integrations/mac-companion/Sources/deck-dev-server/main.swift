// Servidor de desenvolvimento para Linux: usa o DeckCore real com um Mac simulado.
// Permite testar o aplicativo Android sem um Mac. Uso: deck-dev-server CODIGO8 [porta]
import DeckCore
import Foundation
#if canImport(Glibc)
import Glibc
#endif

final class FakeMac: DeckHost {
    let macId = "00000000-0000-4000-8000-00000000c0de"
    let macName = "Mac simulado"
    let code: String
    var keys: [String: Data] = [:]
    var state = DeckState(volume: 40, muted: false, front: "com.apple.Safari", running: ["com.apple.Safari"])

    init(code: String) { self.code = code }
    func key(forDevice id: String) -> Data? { keys[id] }
    func activePairingCode() -> String? { code }
    func pairingAttemptFailed() { log("pareamento recusado") }
    func completePairing(device: String, name: String, key: Data) -> Bool {
        keys[device] = key
        log("pareado: \(name)")
        return true
    }
    func perform(_ action: DeckActionType, value: String?, completion: @escaping (String?) -> Void) {
        log("acao: \(action.rawValue) \(value ?? "")")
        switch action {
        case .mute: state.muted = !(state.muted ?? false)
        case .volumeUp: state.volume = min(100, (state.volume ?? 0) + 6)
        case .volumeDown: state.volume = max(0, (state.volume ?? 0) - 6)
        case .openApp:
            guard let value, value != "nao.instalado" else { return completion("Este aplicativo não está instalado no Mac.") }
            state.front = value
            if !state.running.contains(value) { state.running.append(value) }
        default: break
        }
        completion(nil)
    }
    func list(_ what: String, completion: @escaping ([DeckListItem]) -> Void) {
        completion(what == "apps"
            ? [.init(id: "com.apple.Notes", name: "Notas"), .init(id: "com.apple.Safari", name: "Safari")]
            : [.init(id: "Modo foco", name: "Modo foco"), .init(id: "Encerrar expediente", name: "Encerrar expediente")])
    }
}

func log(_ text: String) {
    print(text)
    fflush(stdout)
}

let arguments = CommandLine.arguments
guard arguments.count >= 2 else { fatalError("uso: deck-dev-server CODIGO8 [porta]") }
let port = UInt16(arguments.count > 2 ? arguments[2] : "47800")!
let mac = FakeMac(code: arguments[1])
let queue = DispatchQueue(label: "deck")
signal(SIGPIPE, SIG_IGN)

let listener = socket(AF_INET, Int32(SOCK_STREAM.rawValue), 0)
var yes: Int32 = 1
setsockopt(listener, SOL_SOCKET, SO_REUSEADDR, &yes, socklen_t(MemoryLayout<Int32>.size))
var address = sockaddr_in()
address.sin_family = sa_family_t(AF_INET)
address.sin_port = port.bigEndian
let bound = withUnsafePointer(to: &address) {
    $0.withMemoryRebound(to: sockaddr.self, capacity: 1) { bind(listener, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) }
}
guard bound == 0, listen(listener, 8) == 0 else { fatalError("porta \(port) indisponivel") }
log("escutando em \(port)")

while true {
    let client = accept(listener, nil, nil)
    guard client >= 0 else { continue }
    var session: DeckServerSession!
    session = DeckServerSession(
        host: mac,
        write: { data in data.withUnsafeBytes { _ = send(client, $0.baseAddress, $0.count, 0) } },
        close: { shutdown(client, Int32(SHUT_WR)) })
    session.onAuthenticated = { log("sessao autenticada") }
    Thread.detachNewThread { [session] in
        var buffer = [UInt8](repeating: 0, count: 65536)
        while true {
            let count = recv(client, &buffer, buffer.count, 0)
            guard count > 0 else { break }
            let data = Data(buffer[0..<count])
            queue.sync {
                session!.receive(data)
                session!.push(mac.state)
            }
        }
        queue.sync { session!.end() }
        close(client)
    }
}

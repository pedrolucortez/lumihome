import DeckCore
import Foundation
import Network

/// Escuta na rede local, anuncia o Mac por Bonjour e entrega os bytes às sessões. Usa a fila principal.
final class DeckServer {
    static let port: NWEndpoint.Port = 47800
    private static let maxConnections = 8

    private final class Client {
        let connection: NWConnection
        var session: DeckServerSession!
        var lastHeard = Date()
        init(_ connection: NWConnection) { self.connection = connection }
    }

    var onStatus: ((String?) -> Void)?
    var onConnections: ((Int) -> Void)?

    private unowned let host: DeckHost
    private var listener: NWListener?
    private var clients: [ObjectIdentifier: Client] = [:]
    private var sweeper: Timer?
    private var retry: DispatchWorkItem?

    init(host: DeckHost) { self.host = host }

    func start() {
        retry?.cancel()
        let tcp = NWProtocolTCP.Options()
        tcp.noDelay = true
        tcp.enableKeepalive = true
        let parameters = NWParameters(tls: nil, tcp: tcp)
        parameters.allowLocalEndpointReuse = true
        do {
            let listener = try NWListener(using: parameters, on: Self.port)
            listener.service = NWListener.Service(
                name: host.macName, type: "_lumideck._tcp", txtRecord: NWTXTRecord(["id": host.macId]))
            listener.stateUpdateHandler = { [weak self, weak listener] state in
                guard let self, let listener, self.listener === listener else { return }
                switch state {
                case .ready: self.onStatus?(nil)
                case .failed(let error): self.failed(error)
                default: break
                }
            }
            listener.newConnectionHandler = { [weak self] in self?.accept($0) }
            self.listener = listener
            listener.start(queue: .main)
        } catch {
            failed(error)
        }
        if sweeper == nil {
            sweeper = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in self?.sweep() }
        }
    }

    func restart() {
        listener?.cancel()
        listener = nil
        clients.values.forEach { $0.session.end() }
        start()
    }

    func broadcast(_ state: DeckState) { clients.values.forEach { $0.session.push(state) } }

    func disconnect(device: String) {
        clients.values.filter { $0.session.deviceId == device }.forEach { $0.session.end() }
    }

    private func failed(_ error: Error) {
        listener?.cancel()
        listener = nil
        onStatus?("Não foi possível escutar na porta \(Self.port): \(error.localizedDescription)")
        let work = DispatchWorkItem { [weak self] in self?.start() }
        retry = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 5, execute: work)
    }

    private func accept(_ connection: NWConnection) {
        guard clients.count < Self.maxConnections else { return connection.cancel() }
        let client = Client(connection)
        let id = ObjectIdentifier(client)
        client.session = DeckServerSession(
            host: host,
            write: { [weak connection] data in
                connection?.send(content: data, completion: .contentProcessed { error in
                    if error != nil { connection?.cancel() }
                })
            },
            close: { [weak self, weak connection] in
                // Envia o que falta (por exemplo, a credencial recém-criada) antes de encerrar.
                connection?.send(content: nil, contentContext: .finalMessage, isComplete: true,
                                 completion: .contentProcessed { _ in connection?.cancel() })
                self?.remove(id)
            })
        client.session.onAuthenticated = { [weak self] in self?.reportConnections() }
        clients[id] = client
        connection.stateUpdateHandler = { [weak client] state in
            switch state {
            case .failed, .cancelled: client?.session.end()
            default: break
            }
        }
        connection.start(queue: .main)
        read(client)
    }

    private func read(_ client: Client) {
        client.connection.receive(minimumIncompleteLength: 1, maximumLength: 64 * 1024) {
            [weak self, weak client] data, _, complete, error in
            guard let self, let client else { return }
            if let data, !data.isEmpty {
                client.lastHeard = Date()
                client.session.receive(data)
            }
            if complete || error != nil { client.session.end() } else { self.read(client) }
        }
    }

    /// O tablet envia um sinal a cada 15 s. Quem não se autentica tem 10 s.
    private func sweep() {
        for client in clients.values {
            let limit: TimeInterval = client.session.deviceId == nil ? 10 : 45
            if Date().timeIntervalSince(client.lastHeard) > limit { client.session.end() }
        }
    }

    private func remove(_ id: ObjectIdentifier) {
        guard let client = clients.removeValue(forKey: id) else { return }
        // A conexão mantém o cliente vivo até terminar de enviar.
        let connection = client.connection
        DispatchQueue.main.asyncAfter(deadline: .now() + 2) { connection.cancel() }
        reportConnections()
    }

    private func reportConnections() {
        onConnections?(Set(clients.values.compactMap { $0.session.deviceId }).count)
    }
}

enum LocalNetwork {
    /// Primeiro IPv4 de uma interface en*, para quem precisar digitar o endereço no tablet.
    static func ipv4Address() -> String? {
        var list: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&list) == 0 else { return nil }
        defer { freeifaddrs(list) }
        var next = list
        while let item = next?.pointee {
            defer { next = item.ifa_next }
            guard let address = item.ifa_addr, address.pointee.sa_family == UInt8(AF_INET),
                  String(cString: item.ifa_name).hasPrefix("en") else { continue }
            var text = [CChar](repeating: 0, count: Int(NI_MAXHOST))
            if getnameinfo(address, socklen_t(address.pointee.sa_len), &text, socklen_t(text.count),
                           nil, 0, NI_NUMERICHOST) == 0 {
                return String(cString: text)
            }
        }
        return nil
    }
}

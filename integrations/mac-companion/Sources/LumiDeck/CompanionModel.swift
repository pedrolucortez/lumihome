import AppKit
import ApplicationServices
import Combine
import DeckCore
import ServiceManagement

/// Estado do companion. Tudo aqui roda na fila principal, inclusive as conexões.
final class CompanionModel: ObservableObject, DeckHost {
    @Published private(set) var connectedCount = 0
    @Published private(set) var serverError: String?
    @Published private(set) var pairingCode: String?
    @Published private(set) var devices: [PairedDevice] = []
    @Published private(set) var accessibilityGranted = AXIsProcessTrusted()
    @Published private(set) var launchAtLogin = SMAppService.mainApp.status == .enabled
    @Published private(set) var loginError: String?
    @Published var shortcutsAllowed: Bool {
        didSet { UserDefaults.standard.set(shortcutsAllowed, forKey: "shortcutsAllowed") }
    }

    let macId: String
    let macName = Host.current().localizedName ?? "Mac"
    private let keychain = KeychainStore()
    private let actions = MacActions()
    private var server: DeckServer?
    private var failedAttempts = 0
    private var pairingExpiry: Timer?
    private var stateTimer: Timer?
    private var activity: NSObjectProtocol?
    private var observers: [NSObjectProtocol] = []

    init() {
        let defaults = UserDefaults.standard
        defaults.register(defaults: ["shortcutsAllowed": true])
        shortcutsAllowed = defaults.bool(forKey: "shortcutsAllowed")
        if let saved = defaults.string(forKey: "macId") {
            macId = saved
        } else {
            macId = UUID().uuidString
            defaults.set(macId, forKey: "macId")
        }
        devices = keychain.devices()

        let server = DeckServer(host: self)
        server.onStatus = { [weak self] in self?.serverError = $0 }
        server.onConnections = { [weak self] in self?.connectionsChanged($0) }
        self.server = server
        server.start()

        let workspace = NSWorkspace.shared.notificationCenter
        for name in [NSWorkspace.didActivateApplicationNotification,
                     NSWorkspace.didLaunchApplicationNotification,
                     NSWorkspace.didTerminateApplicationNotification] {
            observers.append(workspace.addObserver(forName: name, object: nil, queue: .main) { [weak self] note in
                if name == NSWorkspace.didActivateApplicationNotification,
                   let app = note.userInfo?[NSWorkspace.applicationUserInfoKey] as? NSRunningApplication {
                    self?.actions.applicationActivated(app)
                }
                self?.broadcast()
            })
        }
        // Ao acordar, o anúncio na rede e a porta podem ter morrido com a interface.
        observers.append(workspace.addObserver(forName: NSWorkspace.didWakeNotification, object: nil, queue: .main) {
            [weak self] _ in self?.server?.restart()
        })
    }

    var statusText: String {
        if serverError != nil { return "Parado" }
        return connectedCount > 0 ? "Tablet conectado" : "Aguardando tablet"
    }

    var localAddress: String? { LocalNetwork.ipv4Address() }

    // MARK: Ajustes

    func refreshPermissions() {
        accessibilityGranted = AXIsProcessTrusted()
        launchAtLogin = SMAppService.mainApp.status == .enabled
    }

    func requestAccessibility() {
        let prompt = kAXTrustedCheckOptionPrompt.takeUnretainedValue() as String
        accessibilityGranted = AXIsProcessTrustedWithOptions([prompt: true] as CFDictionary)
    }

    func setLaunchAtLogin(_ enabled: Bool) {
        do {
            if enabled { try SMAppService.mainApp.register() } else { try SMAppService.mainApp.unregister() }
            loginError = nil
        } catch {
            loginError = "Não foi possível alterar: \(error.localizedDescription)"
        }
        launchAtLogin = SMAppService.mainApp.status == .enabled
    }

    func remove(_ device: PairedDevice) {
        keychain.remove(device.id)
        devices = keychain.devices()
        server?.disconnect(device: device.id)
    }

    // MARK: Pareamento

    func startPairing() {
        failedAttempts = 0
        pairingCode = DeckCrypto.newPairingCode()
        pairingExpiry?.invalidate()
        pairingExpiry = Timer.scheduledTimer(withTimeInterval: 120, repeats: false) { [weak self] _ in
            self?.stopPairing()
        }
    }

    func stopPairing() {
        pairingExpiry?.invalidate()
        pairingExpiry = nil
        pairingCode = nil
    }

    func activePairingCode() -> String? { pairingCode }

    func pairingAttemptFailed() {
        failedAttempts += 1
        if failedAttempts >= 5 { stopPairing() }
    }

    func completePairing(device: String, name: String, key: Data) -> Bool {
        guard keychain.save(id: device, name: name, key: key) else { return false }
        stopPairing()
        devices = keychain.devices()
        return true
    }

    func key(forDevice id: String) -> Data? { keychain.key(for: id) }

    // MARK: Comandos

    var state: DeckState { actions.state() }

    func perform(_ action: DeckActionType, value: String?, completion: @escaping (String?) -> Void) {
        if action == .runShortcut && !shortcutsAllowed {
            return completion("Os Atalhos estão desativados no companion do Mac.")
        }
        actions.perform(action, value: value) { [weak self] error in
            completion(error)
            self?.broadcast()
        }
    }

    func list(_ what: String, completion: @escaping ([DeckListItem]) -> Void) {
        if what.hasPrefix("chrome_bookmarks:") {
            let query = String(what.dropFirst("chrome_bookmarks:".count))
            DispatchQueue.global(qos: .userInitiated).async {
                let bookmarks = ChromeTabs.bookmarks(query)
                DispatchQueue.main.async { completion(bookmarks) }
            }
            return
        }
        if what.hasPrefix("icon:") {
            actions.applicationIcon(bundleId: String(what.dropFirst(5)), completion: completion)
            return
        }
        switch what {
        case "apps": actions.installedApps(completion: completion)
        case "chrome_profiles": completion(ChromeTabs.profiles())
        case "find_devices": FindMyControl.devices(completion: completion)
        case "shortcuts" where shortcutsAllowed: actions.shortcuts(completion: completion)
        default: completion([])
        }
    }

    // MARK: Estado

    private func broadcast() {
        guard connectedCount > 0 else { return }
        server?.broadcast(actions.state())
    }

    private func connectionsChanged(_ count: Int) {
        connectedCount = count
        if count > 0, stateTimer == nil {
            // Só consulta o volume enquanto há um tablet olhando; a sessão envia apenas o que mudou.
            stateTimer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in self?.broadcast() }
            activity = ProcessInfo.processInfo.beginActivity(
                options: .userInitiatedAllowingIdleSystemSleep, reason: "Tablet conectado")
        } else if count == 0 {
            stateTimer?.invalidate()
            stateTimer = nil
            if let activity { ProcessInfo.processInfo.endActivity(activity) }
            activity = nil
        }
    }
}

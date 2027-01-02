import AppKit
import ApplicationServices
import DeckCore

/// Executa no macOS as ações da lista permitida. Chamado sempre na fila principal.
final class MacActions {
    private static let audioError = "A saída de som atual não permite ajustar o volume."
    private static let accessibilityError = "Permita Acessibilidade ao Lumi Deck nos Ajustes do Mac."
    // NX_KEYTYPE_* de IOKit/hidsystem/ev_keymap.h
    private static let playKey = 16, nextKey = 17, previousKey = 18

    private var currentApp = NSWorkspace.shared.frontmostApplication
    private var previousApp: NSRunningApplication?

    func applicationActivated(_ app: NSRunningApplication) {
        guard app.activationPolicy == .regular, app.processIdentifier != currentApp?.processIdentifier else { return }
        previousApp = currentApp
        currentApp = app
    }

    func state() -> DeckState {
        DeckState(
            volume: AudioControl.volume.map { Int(($0 * 100).rounded()) },
            muted: AudioControl.muted,
            front: NSWorkspace.shared.frontmostApplication?.bundleIdentifier,
            running: Set(NSWorkspace.shared.runningApplications
            .filter { $0.activationPolicy == .regular }.compactMap(\.bundleIdentifier)).sorted(),
            time: DeviceInfo.time(), battery: DeviceInfo.battery())
    }

    func perform(_ action: DeckActionType, value: String?, completion: @escaping (String?) -> Void) {
        switch action {
        case .openApp: open(bundleId: value, completion: completion)
        case .playPause: completion(mediaKey(Self.playKey))
        case .next: completion(mediaKey(Self.nextKey))
        case .previous: completion(mediaKey(Self.previousKey))
        case .mute:
            let done = AudioControl.muted.map { AudioControl.setMuted(!$0) } ?? false
            completion(done ? nil : Self.audioError)
        case .volumeUp: completion(changeVolume(by: 0.0625))
        case .volumeDown: completion(changeVolume(by: -0.0625))
        case .lock: completion(lock())
        case .switchApp: open(bundleId: previousApp.flatMap { $0.isTerminated ? nil : $0.bundleIdentifier },
                              missing: "Ainda não há um aplicativo anterior.", completion: completion)
        case .runShortcut: run(shortcut: value ?? "", completion: completion)
        case .openChromeTab: completion(ChromeTabs.open(value))
        case .openChromeBookmark: completion(ChromeTabs.open(value))
        case .locateDevice: FindMyControl.locate(name: value ?? "", completion: completion)
        }
    }

    private func open(bundleId: String?, missing: String = "Este aplicativo não está instalado no Mac.",
                      completion: @escaping (String?) -> Void) {
        guard let bundleId, let url = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleId) else {
            return completion(missing)
        }
        let configuration = NSWorkspace.OpenConfiguration()
        configuration.activates = true
        NSWorkspace.shared.openApplication(at: url, configuration: configuration) { _, error in
            DispatchQueue.main.async { completion(error?.localizedDescription) }
        }
    }

    private func changeVolume(by step: Float) -> String? {
        guard let volume = AudioControl.volume, AudioControl.setVolume(volume + step) else { return Self.audioError }
        if step > 0, AudioControl.muted == true { _ = AudioControl.setMuted(false) }
        return nil
    }

    private func mediaKey(_ key: Int) -> String? {
        guard AXIsProcessTrusted() else { return Self.accessibilityError }
        for state in [0xA, 0xB] { // pressionada, solta
            NSEvent.otherEvent(
                with: .systemDefined, location: .zero, modifierFlags: .init(rawValue: UInt(state << 8)),
                timestamp: 0, windowNumber: 0, context: nil, subtype: 8,
                data1: key << 16 | state << 8, data2: -1)?.cgEvent?.post(tap: .cghidEventTap)
        }
        return nil
    }

    /// Atalho padrão do sistema: Control + Command + Q.
    private func lock() -> String? {
        guard AXIsProcessTrusted() else { return Self.accessibilityError }
        let source = CGEventSource(stateID: .hidSystemState)
        for down in [true, false] {
            let event = CGEvent(keyboardEventSource: source, virtualKey: 12, keyDown: down)
            event?.flags = [.maskControl, .maskCommand]
            event?.post(tap: .cghidEventTap)
        }
        return nil
    }

    // MARK: Atalhos

    func shortcuts(completion: @escaping ([DeckListItem]) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async {
            let names = Self.shortcutNames()
            DispatchQueue.main.async { completion(names.prefix(500).map { DeckListItem(id: $0, name: $0) }) }
        }
    }

    private static func shortcutNames() -> [String] {
        let process = Process()
        let output = Pipe()
        process.executableURL = URL(fileURLWithPath: "/usr/bin/shortcuts")
        process.arguments = ["list"]
        process.standardOutput = output
        process.standardError = FileHandle.nullDevice
        guard (try? process.run()) != nil else { return [] }
        let data = output.fileHandleForReading.readDataToEndOfFile()
        process.waitUntilExit()
        return String(decoding: data, as: UTF8.self).split(separator: "\n").map(String.init)
    }

    private func run(shortcut name: String, completion: @escaping (String?) -> Void) {
        var pending: ((String?) -> Void)? = completion
        let finish: (String?) -> Void = { error in
            DispatchQueue.main.async {
                pending?(error)
                pending = nil
            }
        }
        DispatchQueue.global(qos: .userInitiated).async {
            // Só executa um nome que o próprio Mac listou; o texto do tablet nunca vira opção de linha de comando.
            guard !name.hasPrefix("-"), Self.shortcutNames().contains(name) else {
                return finish("Atalho não encontrado no Mac.")
            }
            let process = Process()
            process.executableURL = URL(fileURLWithPath: "/usr/bin/shortcuts")
            process.arguments = ["run", name]
            process.standardInput = FileHandle.nullDevice
            process.standardOutput = FileHandle.nullDevice
            process.standardError = FileHandle.nullDevice
            process.terminationHandler = { finish($0.terminationStatus == 0 ? nil : "O atalho terminou com erro.") }
            do { try process.run() } catch { return finish("Não foi possível executar o atalho.") }
            // Atalhos longos continuam no Mac; o tablet só precisa saber que começou.
            DispatchQueue.main.asyncAfter(deadline: .now() + 5) { finish(nil) }
        }
    }

    // MARK: Aplicativos

    func applicationIcon(bundleId: String, completion: @escaping ([DeckListItem]) -> Void) {
        guard bundleId.count <= 255 else { return completion([]) }
        guard bundleId.allSatisfy({ $0.isLetter || $0.isNumber || ".-_".contains($0) }) else { return completion([]) }
        guard let url = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleId) else { return completion([]) }
        let icon = NSWorkspace.shared.icon(forFile: url.path)
        guard let bitmap = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: 48, pixelsHigh: 48,
            bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB,
            bytesPerRow: 0, bitsPerPixel: 0) else { return completion([]) }
        NSGraphicsContext.saveGraphicsState()
        NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: bitmap)
        icon.draw(in: NSRect(x: 0, y: 0, width: 48, height: 48))
        NSGraphicsContext.restoreGraphicsState()
        guard let png = bitmap.representation(using: .png, properties: [:]) else { return completion([]) }
        var item = DeckListItem(id: bundleId, name: "")
        item.icon = png.base64EncodedString()
        completion([item])
    }

    func installedApps(completion: @escaping ([DeckListItem]) -> Void) {
        DispatchQueue.global(qos: .userInitiated).async {
            let files = FileManager.default
            let folders = ["/Applications", "/Applications/Utilities", "/System/Applications",
                           "/System/Applications/Utilities", NSHomeDirectory() + "/Applications"]
            var urls = folders.flatMap { folder in
                (try? files.contentsOfDirectory(at: URL(fileURLWithPath: folder), includingPropertiesForKeys: nil)) ?? []
            }.filter { $0.pathExtension == "app" }
            // O Safari e o Finder ficam fora das pastas de aplicativos.
            urls += ["com.apple.Safari", "com.apple.finder"].compactMap {
                NSWorkspace.shared.urlForApplication(withBundleIdentifier: $0)
            }
            var found: [String: String] = [:]
            for url in urls {
                guard let id = Bundle(url: url)?.bundleIdentifier, found[id] == nil else { continue }
                let name = files.displayName(atPath: url.path)
                found[id] = name.hasSuffix(".app") ? String(name.dropLast(4)) : name
            }
            let items = found.map { DeckListItem(id: $0.key, name: $0.value) }
                .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            DispatchQueue.main.async { completion(Array(items.prefix(1000))) }
        }
    }
}

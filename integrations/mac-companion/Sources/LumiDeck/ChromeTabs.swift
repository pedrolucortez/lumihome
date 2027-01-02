import AppKit
import DeckCore

enum ChromeTabs {
    private struct Tab: Decodable {
        let url: String
        let profile: String
    }

    private static func profileNames() -> [String: String] {
        let state = URL(fileURLWithPath: NSHomeDirectory())
            .appendingPathComponent("Library/Application Support/Google/Chrome/Local State")
        guard let data = try? Data(contentsOf: state) else { return [:] }
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return [:] }
        guard let profile = root["profile"] as? [String: Any] else { return [:] }
        guard let cache = profile["info_cache"] as? [String: [String: Any]] else { return [:] }
        var names: [String: String] = [:]
        for (directory, info) in cache {
            guard validDirectory(directory) else { continue }
            names[directory] = (info["name"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? directory
        }
        return names
    }

    private static func validDirectory(_ directory: String) -> Bool {
        if directory == "Default" { return true }
        guard directory.hasPrefix("Profile ") else { return false }
        let number = directory.dropFirst(8)
        return !number.isEmpty && number.allSatisfy { $0.isASCII && $0.isNumber }
    }

    static func profiles() -> [DeckListItem] {
        profileNames().map { DeckListItem(id: $0.key, name: $0.value) }
            .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    static func open(_ value: String?) -> String? {
        guard let value else { return "Selecione um perfil do Chrome." }
        guard let tab = try? JSONDecoder().decode(Tab.self, from: Data(value.utf8)) else {
            return "Configuração da guia inválida."
        }
        guard tab.url.rangeOfCharacter(from: .controlCharacters) == nil else { return "URL inválida." }
        guard profileNames()[tab.profile] != nil else { return "Perfil do Chrome não encontrado." }
        guard let url = URLComponents(string: tab.url) else { return "URL inválida." }
        guard let scheme = url.scheme?.lowercased() else { return "Use uma URL HTTP ou HTTPS." }
        guard ["http", "https"].contains(scheme) else { return "Use uma URL HTTP ou HTTPS." }
        guard let host = url.host, !host.isEmpty else { return "URL inválida." }
        guard url.user == nil else { return "URL com credenciais não é aceita." }
        guard url.password == nil else { return "URL com credenciais não é aceita." }
        guard let chrome = NSWorkspace.shared.urlForApplication(withBundleIdentifier: "com.google.Chrome"),
              let executable = Bundle(url: chrome)?.executableURL else { return "Google Chrome não encontrado." }
        let process = Process()
        process.executableURL = executable
        process.arguments = ["--profile-directory=\(tab.profile)", tab.url]
        process.standardOutput = FileHandle.nullDevice
        process.standardError = FileHandle.nullDevice
        do { try process.run() } catch { return "Não foi possível abrir o Chrome." }
        return nil
    }
}

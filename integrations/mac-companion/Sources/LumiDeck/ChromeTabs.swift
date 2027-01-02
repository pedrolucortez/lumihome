import AppKit
import DeckCore

enum ChromeTabs {
    private struct Tab: Decodable {
        let url: String?
        let profile: String
        let bookmarkId: String?
    }

    private struct BookmarkQuery: Decodable {
        let profile: String
        let query: String
        let offset: Int
    }

    private struct BookmarkNode: Decodable {
        let id: String?
        let name: String?
        let type: String?
        let url: String?
        let children: [BookmarkNode]?
    }

    private struct BookmarkFile: Decodable {
        let roots: [String: BookmarkNode]
    }

    private struct Bookmark {
        let id: String
        let name: String
        let url: String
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

    private static func bookmarks(in profile: String) -> [Bookmark] {
        guard profileNames()[profile] != nil else { return [] }
        let file = URL(fileURLWithPath: NSHomeDirectory())
            .appendingPathComponent("Library/Application Support/Google/Chrome")
            .appendingPathComponent(profile).appendingPathComponent("Bookmarks")
        guard let data = try? Data(contentsOf: file) else { return [] }
        guard let bookmarks = try? JSONDecoder().decode(BookmarkFile.self, from: data) else { return [] }
        var result: [Bookmark] = []
        func visit(_ node: BookmarkNode, path: [String]) {
            if node.type == "url" {
                guard let id = node.id else { return }
                guard let url = node.url else { return }
                guard bookmarkURL(url) else { return }
                let name = node.name ?? url
                result.append(Bookmark(id: id, name: (path + [name]).joined(separator: " / "), url: url))
                return
            }
            let next = path + [node.name ?? "Pasta"]
            for child in node.children ?? [] { visit(child, path: next) }
        }
        for root in bookmarks.roots.values { visit(root, path: []) }
        return result.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    static func bookmarks(_ request: String) -> [DeckListItem] {
        guard let query = try? JSONDecoder().decode(BookmarkQuery.self, from: Data(request.utf8)) else { return [] }
        guard query.offset >= 0 else { return [] }
        let search = String(query.query.prefix(120))
        return bookmarks(in: query.profile)
            .filter { search.isEmpty || $0.name.localizedCaseInsensitiveContains(search) || $0.url.localizedCaseInsensitiveContains(search) }
            .dropFirst(query.offset).prefix(80).map { DeckListItem(id: $0.id, name: $0.name) }
    }

    private static func webURL(_ text: String) -> Bool {
        guard text.rangeOfCharacter(from: .controlCharacters) == nil else { return false }
        guard let url = URLComponents(string: text) else { return false }
        guard let scheme = url.scheme?.lowercased() else { return false }
        guard ["http", "https"].contains(scheme) else { return false }
        guard let host = url.host else { return false }
        guard !host.isEmpty else { return false }
        guard url.user == nil else { return false }
        guard url.password == nil else { return false }
        return true
    }

    private static func bookmarkURL(_ text: String) -> Bool {
        if webURL(text) { return true }
        guard text.rangeOfCharacter(from: .controlCharacters) == nil else { return false }
        guard let url = URLComponents(string: text) else { return false }
        guard url.user == nil else { return false }
        guard url.password == nil else { return false }
        if url.scheme?.lowercased() == "chrome" {
            return !(url.host ?? "").isEmpty
        }
        if url.scheme?.lowercased() == "file" {
            guard ["", "localhost"].contains(url.host ?? "") else { return false }
            return url.path.hasPrefix("/")
        }
        return false
    }

    static func open(_ value: String?) -> String? {
        guard let value else { return "Selecione um perfil do Chrome." }
        guard let tab = try? JSONDecoder().decode(Tab.self, from: Data(value.utf8)) else {
            return "Configuração da guia inválida."
        }
        guard profileNames()[tab.profile] != nil else { return "Perfil do Chrome não encontrado." }
        let target: String
        if let id = tab.bookmarkId {
            guard let bookmark = bookmarks(in: tab.profile).first(where: { $0.id == id }) else {
                return "Favorito não encontrado neste perfil."
            }
            target = bookmark.url
        } else {
            target = tab.url ?? ""
        }
        if tab.bookmarkId != nil {
            guard bookmarkURL(target) else { return "Tipo de favorito não suportado." }
        } else {
            guard webURL(target) else { return "Use uma URL HTTP ou HTTPS sem credenciais." }
        }
        guard let chrome = NSWorkspace.shared.urlForApplication(withBundleIdentifier: "com.google.Chrome"),
              let executable = Bundle(url: chrome)?.executableURL else { return "Google Chrome não encontrado." }
        let process = Process()
        process.executableURL = executable
        process.arguments = ["--profile-directory=\(tab.profile)", target]
        process.standardOutput = FileHandle.nullDevice
        process.standardError = FileHandle.nullDevice
        do { try process.run() } catch { return "Não foi possível abrir o Chrome." }
        return nil
    }
}

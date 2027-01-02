import AppKit
import ApplicationServices
import DeckCore

/// O Buscar expõe os dispositivos pela interface de Acessibilidade do macOS.
enum FindMyControl {
    private static let bundleId = "com.apple.findmy"
    private static let rowId = "ListEntityRow-ListEntityRow-ListEntityRow"
    private static let playNames = ["Reproduzir", "Play Sound", "Tocar", "Play"]

    private static func attribute(_ element: AXUIElement, _ name: String) -> CFTypeRef? {
        var value: CFTypeRef?
        guard AXUIElementCopyAttributeValue(element, name as CFString, &value) == .success else { return nil }
        return value
    }

    private static func string(_ element: AXUIElement, _ name: String) -> String {
        attribute(element, name) as? String ?? ""
    }

    private static func descendants(_ root: AXUIElement) -> [AXUIElement] {
        var pending = [root]
        var result: [AXUIElement] = []
        while let element = pending.popLast() {
            result.append(element)
            if result.count >= 2500 { break }
            let role = string(element, kAXRoleAttribute)
            if role == kAXImageRole { continue }
            if role == kAXStaticTextRole { continue }
            let children = attribute(element, kAXChildrenAttribute) as? [AXUIElement] ?? []
            pending.append(contentsOf: children.reversed())
        }
        return result
    }

    private static func deviceRows(_ elements: [AXUIElement]) -> [(String, AXUIElement)] {
        var seen = Set<String>()
        return elements.compactMap { element in
            guard string(element, kAXIdentifierAttribute).hasPrefix(rowId) else { return nil }
            let description = string(element, kAXDescriptionAttribute)
            let name = description.components(separatedBy: ", ").first ?? ""
            guard !name.isEmpty else { return nil }
            guard seen.insert(name).inserted else { return nil }
            return (name, element)
        }
    }

    private static func withDevices(_ completion: @escaping (AXUIElement, [(String, AXUIElement)]) -> Void,
                                    failure: @escaping () -> Void) {
        guard AXIsProcessTrusted() else { return failure() }
        guard let url = NSWorkspace.shared.urlForApplication(withBundleIdentifier: bundleId) else { return failure() }
        let configuration = NSWorkspace.OpenConfiguration()
        configuration.activates = true
        NSWorkspace.shared.openApplication(at: url, configuration: configuration) { app, _ in
            DispatchQueue.main.async {
                guard let app else { return failure() }
                let root = AXUIElementCreateApplication(app.processIdentifier)
                func poll(_ remaining: Int) {
                    let elements = descendants(root)
                    if remaining == 0 { return failure() }
                    if let tab = elements.first(where: {
                        let label = string($0, kAXDescriptionAttribute)
                        let role = string($0, kAXRoleAttribute)
                        guard ["AXRadioButton", "AXTab", "AXButton"].contains(role) else { return false }
                        return label == "Dispositivos" || label == "Devices"
                    }) {
                        let selected = (attribute(tab, kAXValueAttribute) as? NSNumber)?.boolValue == true
                        if selected {
                            let rows = deviceRows(elements)
                            if !rows.isEmpty { return completion(root, rows) }
                        } else {
                            _ = AXUIElementPerformAction(tab, kAXPressAction as CFString)
                        }
                    }
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { poll(remaining - 1) }
                }
                poll(16)
            }
        }
    }

    static func devices(completion: @escaping ([DeckListItem]) -> Void) {
        withDevices({ _, rows in
            completion(rows.map { DeckListItem(id: $0.0, name: $0.0) })
        }, failure: { completion([]) })
    }

    static func locate(name: String, completion: @escaping (String?) -> Void) {
        guard !name.isEmpty else { return completion("Selecione um dispositivo no Buscar.") }
        withDevices({ root, rows in
            guard let row = rows.first(where: { $0.0 == name })?.1 else {
                return completion("Dispositivo não encontrado no Buscar.")
            }
            if play(on: row) { return completion(nil) }
            guard AXUIElementPerformAction(row, kAXPressAction as CFString) == .success else {
                return completion("Não foi possível selecionar o dispositivo.")
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
                let elements = descendants(root)
                guard let selected = deviceRows(elements).first(where: { $0.0 == name })?.1 else {
                    return completion("Dispositivo não encontrado no Buscar.")
                }
                if play(on: selected) { return completion(nil) }
                let button = elements.first { element in
                    guard string(element, kAXRoleAttribute) == kAXButtonRole else { return false }
                    let label = string(element, kAXTitleAttribute)
                    let description = string(element, kAXDescriptionAttribute)
                    return playNames.contains(label) || playNames.contains(description)
                }
                guard let button else { return completion("O Buscar não ofereceu a opção de reproduzir som.") }
                let result = AXUIElementPerformAction(button, kAXPressAction as CFString)
                completion(result == .success ? nil : "Não foi possível reproduzir o som.")
            }
        }, failure: { completion("Permita Acessibilidade ao Lumi Deck e verifique o app Buscar.") })
    }

    private static func play(on element: AXUIElement) -> Bool {
        var actions: CFArray?
        guard AXUIElementCopyActionNames(element, &actions) == .success else { return false }
        guard let names = actions as? [String] else { return false }
        guard let action = names.first(where: { playNames.contains($0) }) else { return false }
        return AXUIElementPerformAction(element, action as CFString) == .success
    }
}

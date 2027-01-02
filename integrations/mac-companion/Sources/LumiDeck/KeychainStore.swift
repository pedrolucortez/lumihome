import Foundation
import Security

struct PairedDevice: Identifiable, Equatable {
    let id: String
    let name: String
}

/// Uma chave de 256 bits por tablet pareado, guardada no Keychain do usuário.
struct KeychainStore {
    private let service = "com.lumihome.deck.devices"

    private func query(_ id: String? = nil) -> [String: Any] {
        var query: [String: Any] = [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service]
        if let id { query[kSecAttrAccount as String] = id }
        return query
    }

    func save(id: String, name: String, key: Data) -> Bool {
        remove(id)
        var item = query(id)
        item[kSecAttrLabel as String] = name
        item[kSecValueData as String] = key
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        return SecItemAdd(item as CFDictionary, nil) == errSecSuccess
    }

    func key(for id: String) -> Data? {
        var request = query(id)
        request[kSecReturnData as String] = true
        request[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        guard SecItemCopyMatching(request as CFDictionary, &result) == errSecSuccess,
              let key = result as? Data, key.count == 32 else { return nil }
        return key
    }

    func devices() -> [PairedDevice] {
        var request = query()
        request[kSecReturnAttributes as String] = true
        request[kSecMatchLimit as String] = kSecMatchLimitAll
        var result: CFTypeRef?
        guard SecItemCopyMatching(request as CFDictionary, &result) == errSecSuccess,
              let items = result as? [[String: Any]] else { return [] }
        return items.compactMap { item in
            guard let id = item[kSecAttrAccount as String] as? String else { return nil }
            return PairedDevice(id: id, name: item[kSecAttrLabel as String] as? String ?? "Tablet")
        }.sorted { $0.name < $1.name }
    }

    func remove(_ id: String) { SecItemDelete(query(id) as CFDictionary) }
}

import SwiftUI
import HealthKit
import Security
import UIKit

private enum BridgeError: Error { case configuration, request, keychain }

private enum TokenStore {
    static let service = "LumiHealthBridge"
    static func save(_ token: String) throws {
        let key: [String: Any] = [kSecClass as String: kSecClassGenericPassword,
                                  kSecAttrService as String: service]
        SecItemDelete(key as CFDictionary)
        var item = key
        item[kSecValueData as String] = Data(token.utf8)
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        guard SecItemAdd(item as CFDictionary, nil) == errSecSuccess else { throw BridgeError.keychain }
    }
    static func read() -> String? {
        let query: [String: Any] = [kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service, kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne]
        var result: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }
}

@MainActor
final class HealthBridge: ObservableObject {
    static let shared = HealthBridge()
    private let store = HKHealthStore()
    private var observers: [HKObserverQuery] = []
    @Published var status = "Configure o servidor e autorize o acesso."
    private let steps = HKQuantityType(.stepCount)
    private let heart = HKQuantityType(.heartRate)
    private let sleep = HKCategoryType(.sleepAnalysis)

    func authorize() async {
        guard HKHealthStore.isHealthDataAvailable() else { status = "HealthKit indisponível."; return }
        do {
            try await store.requestAuthorization(toShare: [], read: [steps, heart, sleep])
            register()
            try await upload()
            status = "Resumo enviado. Atualizações em segundo plano dependem do iOS."
        } catch { status = "Falha na autorização ou no envio. Confira a configuração." }
    }

    func register() {
        guard HKHealthStore.isHealthDataAvailable(), observers.isEmpty else { return }
        for type in [steps as HKSampleType, heart as HKSampleType, sleep as HKSampleType] {
            let query = HKObserverQuery(sampleType: type, predicate: nil) { [weak self] _, completion, error in
                Task { @MainActor in
                    defer { completion() }
                    guard error == nil, let self else { return }
                    try? await self.upload()
                }
            }
            observers.append(query)
            store.execute(query)
            store.enableBackgroundDelivery(for: type, frequency: .hourly) { _, _ in }
        }
    }

    private func quantity(_ type: HKQuantityType, option: HKStatisticsOptions,
                          predicate: NSPredicate, unit: HKUnit) async throws -> Double? {
        try await withCheckedThrowingContinuation { continuation in
            let query = HKStatisticsQuery(quantityType: type, quantitySamplePredicate: predicate,
                                          options: option) { _, stats, error in
                if let error { continuation.resume(throwing: error); return }
                let value = option == .cumulativeSum ? stats?.sumQuantity() : stats?.averageQuantity()
                continuation.resume(returning: value?.doubleValue(for: unit))
            }
            store.execute(query)
        }
    }

    private func sleepMinutes(from start: Date, to end: Date) async throws -> Int? {
        let predicate = HKQuery.predicateForSamples(withStart: start, end: end)
        let samples: [HKCategorySample] = try await withCheckedThrowingContinuation { continuation in
            let query = HKSampleQuery(sampleType: sleep, predicate: predicate, limit: HKObjectQueryNoLimit,
                                      sortDescriptors: nil) { _, samples, error in
                if let error { continuation.resume(throwing: error); return }
                continuation.resume(returning: samples as? [HKCategorySample] ?? [])
            }
            store.execute(query)
        }
        let intervals = samples.filter { $0.value == 1 || $0.value == 3 || $0.value == 4 || $0.value == 5 }
            .map { (max(start, $0.startDate), min(end, $0.endDate)) }
            .filter { $0.1 > $0.0 }.sorted { $0.0 < $1.0 }
        guard !intervals.isEmpty else { return nil }
        var merged: [(Date, Date)] = []
        for interval in intervals {
            if let last = merged.last, interval.0 <= last.1 {
                merged[merged.count - 1].1 = max(last.1, interval.1)
            } else { merged.append(interval) }
        }
        return Int(merged.reduce(0.0) { $0 + $1.1.timeIntervalSince($1.0) } / 60)
    }

    func upload() async throws {
        guard let address = UserDefaults.standard.string(forKey: "endpoint"),
              let url = URL(string: address), url.scheme == "https",
              let token = TokenStore.read(), !token.isEmpty else { throw BridgeError.configuration }
        let now = Date()
        let day = Calendar.current.startOfDay(for: now)
        let predicate = HKQuery.predicateForSamples(withStart: day, end: now)
        let count = try await quantity(steps, option: .cumulativeSum, predicate: predicate, unit: .count())
        let bpm = try await quantity(heart, option: .discreteAverage, predicate: predicate,
                                     unit: HKUnit.count().unitDivided(by: .minute()))
        let minutes = try await sleepMinutes(from: now.addingTimeInterval(-86400), to: now)
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        let payload: [String: Any] = ["date": formatter.string(from: now),
            "steps": count.map { Int($0) } as Any? ?? NSNull(),
            "bpm": bpm.map { Int($0) } as Any? ?? NSNull(),
            "sleepMinutes": minutes as Any? ?? NSNull()]
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.timeoutInterval = 20
        request.setValue("Bearer " + token, forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try JSONSerialization.data(withJSONObject: payload)
        let (_, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else { throw BridgeError.request }
    }
}

@MainActor
final class BridgeDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        HealthBridge.shared.register()
        return true
    }
}

@main
struct LumiHealthBridgeApp: App {
    @UIApplicationDelegateAdaptor(BridgeDelegate.self) private var delegate
    @StateObject private var bridge = HealthBridge.shared
    @State private var endpoint = UserDefaults.standard.string(forKey: "endpoint") ?? ""
    @State private var token = ""
    var body: some Scene {
        WindowGroup {
            NavigationStack {
                Form {
                    TextField("URL HTTPS /summary", text: $endpoint)
                        .textInputAutocapitalization(.never).keyboardType(.URL).autocorrectionDisabled()
                    SecureField("Token de envio", text: $token)
                    Button("Salvar e autorizar") {
                        guard let url = URL(string: endpoint), url.scheme == "https", !token.isEmpty else {
                            bridge.status = "Informe URL HTTPS e token."; return
                        }
                        do {
                            try TokenStore.save(token)
                            UserDefaults.standard.set(endpoint, forKey: "endpoint")
                            token = ""
                            Task { await bridge.authorize() }
                        } catch { bridge.status = "Falha ao salvar token." }
                    }
                    Button("Enviar resumo agora") {
                        Task {
                            do { try await bridge.upload(); bridge.status = "Resumo enviado." }
                            catch { bridge.status = "Falha no envio." }
                        }
                    }
                    Text(bridge.status)
                }.navigationTitle("Lumi Saúde")
            }
        }
    }
}

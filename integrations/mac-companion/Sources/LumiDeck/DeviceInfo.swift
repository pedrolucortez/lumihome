import Foundation
import IOKit.ps

enum DeviceInfo {
    private static let clock: DateFormatter = {
        let formatter = DateFormatter()
        formatter.dateFormat = "HH:mm"
        return formatter
    }()
    private static var lastBatteryCheck = Date.distantPast
    private static var lastBattery: Int?

    static func time() -> String { clock.string(from: Date()) }

    // O companion consulta o estado a cada segundo.
    static func battery() -> Int? {
        let now = Date()
        if now.timeIntervalSince(lastBatteryCheck) < 15 { return lastBattery }
        lastBatteryCheck = now
        lastBattery = readBattery()
        return lastBattery
    }

    private static func readBattery() -> Int? {
        guard let info = IOPSCopyPowerSourcesInfo()?.takeRetainedValue() else { return nil }
        guard let sources = IOPSCopyPowerSourcesList(info)?.takeRetainedValue() as? [CFTypeRef] else { return nil }
        for source in sources {
            guard let properties = IOPSGetPowerSourceDescription(info, source)?.takeUnretainedValue() as? [String: Any] else { continue }
            guard properties[kIOPSTypeKey] as? String == kIOPSInternalBatteryType else { continue }
            guard let current = properties[kIOPSCurrentCapacityKey] as? Int else { continue }
            guard let maximum = properties[kIOPSMaxCapacityKey] as? Int else { continue }
            guard maximum > 0 else { continue }
            return min(100, max(0, current * 100 / maximum))
        }
        return nil
    }
}

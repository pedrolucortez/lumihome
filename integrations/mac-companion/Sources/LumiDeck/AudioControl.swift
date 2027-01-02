import AudioToolbox
import CoreAudio

/// Volume da saída de som atual. Monitores HDMI e algumas interfaces não têm volume por software.
enum AudioControl {
    private static func address(_ selector: AudioObjectPropertySelector,
                                _ scope: AudioObjectPropertyScope = kAudioDevicePropertyScopeOutput)
        -> AudioObjectPropertyAddress {
        AudioObjectPropertyAddress(mSelector: selector, mScope: scope, mElement: kAudioObjectPropertyElementMain)
    }

    private static func output() -> AudioDeviceID? {
        var property = address(kAudioHardwarePropertyDefaultOutputDevice, kAudioObjectPropertyScopeGlobal)
        var device = AudioDeviceID(0)
        var size = UInt32(MemoryLayout<AudioDeviceID>.size)
        let status = AudioObjectGetPropertyData(
            AudioObjectID(kAudioObjectSystemObject), &property, 0, nil, &size, &device)
        return status == noErr && device != 0 ? device : nil
    }

    private static func read<T>(_ selector: AudioObjectPropertySelector, _ initial: T) -> T? {
        guard let device = output() else { return nil }
        var property = address(selector)
        guard AudioObjectHasProperty(device, &property) else { return nil }
        var value = initial
        var size = UInt32(MemoryLayout<T>.size)
        return AudioObjectGetPropertyData(device, &property, 0, nil, &size, &value) == noErr ? value : nil
    }

    private static func write<T>(_ selector: AudioObjectPropertySelector, _ value: T) -> Bool {
        guard let device = output() else { return false }
        var property = address(selector)
        var settable = DarwinBoolean(false)
        guard AudioObjectHasProperty(device, &property),
              AudioObjectIsPropertySettable(device, &property, &settable) == noErr, settable.boolValue else { return false }
        var value = value
        return AudioObjectSetPropertyData(device, &property, 0, nil, UInt32(MemoryLayout<T>.size), &value) == noErr
    }

    static var volume: Float? { read(kAudioHardwareServiceDeviceProperty_VirtualMainVolume, Float32(0)) }
    static var muted: Bool? { read(kAudioDevicePropertyMute, UInt32(0)).map { $0 != 0 } }

    static func setVolume(_ value: Float) -> Bool {
        write(kAudioHardwareServiceDeviceProperty_VirtualMainVolume, Float32(min(max(value, 0), 1)))
    }

    static func setMuted(_ value: Bool) -> Bool { write(kAudioDevicePropertyMute, UInt32(value ? 1 : 0)) }
}

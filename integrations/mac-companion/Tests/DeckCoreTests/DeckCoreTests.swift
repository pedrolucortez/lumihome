import XCTest
@testable import DeckCore
#if canImport(CryptoKit)
import CryptoKit
#else
import Crypto
#endif

final class DeckCoreTests: XCTestCase {
    private func hex(_ text: String) -> Data {
        var data = Data()
        var index = text.startIndex
        while index < text.endIndex {
            let next = text.index(index, offsetBy: 2)
            data.append(UInt8(text[index..<next], radix: 16)!)
            index = next
        }
        return data
    }

    func testPairingSecretDependsOnCodeAndSalt() {
        let salt = Data("sal".utf8)
        let a = DeckCrypto.pairingSecret(code: "ABCD-EFGH", salt: salt, iterations: 10)
        XCTAssertEqual(a, DeckCrypto.pairingSecret(code: "abcdefgh", salt: salt, iterations: 10))
        XCTAssertNotEqual(a, DeckCrypto.pairingSecret(code: "ABCDEFGJ", salt: salt, iterations: 10))
        XCTAssertNotEqual(a, DeckCrypto.pairingSecret(code: "ABCDEFGH", salt: Data(), iterations: 10))
    }

    /// Mesmos valores de DeckProtocolTest.kt: se um lado mudar o protocolo, um dos dois testes quebra.
    func testVectorsSharedWithAndroid() throws {
        let mac = try P256.KeyAgreement.PrivateKey(
            rawRepresentation: hex("c6ef9c5d78ae012a011164acb397ce2088685d8f06bf9be0b283ab46476bee53"))
        let tablet = hex("04dad0b65394221cf9b051e1feca5787d098dfe637fc90b9ef945d0c3772581180"
            + "5271a0461cdb8252d61f1c456fa3e59ab1f45b33accf5f58389e0577b8990bb3")
        let clientHello = Data("client-hello".utf8), serverHello = Data("server-hello".utf8)
        let channel = try DeckHandshake.serverChannel(
            privateKey: mac, clientEphemeral: tablet.base64EncodedString(),
            clientHello: clientHello, serverHello: serverHello,
            secret: { DeckCrypto.pairingSecret(code: "ABCD-EFGH", salt: $0) })
        XCTAssertEqual(try channel.seal(Data("ola".utf8)).map { String(format: "%02x", $0) }.joined(), Self.macSealed)
        XCTAssertEqual(try channel.open(hex(Self.tabletSealed)), Data("ola".utf8))
    }
    static let macSealed = "a47f16bcff21ac0fb968ac9ddabce23d269d95"
    static let tabletSealed = "9acbb3bcda87c279bbbe6765f15c1d0c790c8d"

    func testFramesSplitAndJoined() throws {
        let bytes = FrameDecoder.encode(Data("um".utf8)) + FrameDecoder.encode(Data("dois".utf8))
        var decoder = FrameDecoder()
        var frames: [Data] = []
        for byte in bytes { frames += try decoder.append(Data([byte])) }
        XCTAssertEqual(frames, [Data("um".utf8), Data("dois".utf8)])
        var hostile = FrameDecoder()
        XCTAssertThrowsError(try hostile.append(Data([0xFF, 0xFF, 0xFF, 0xFF])))
    }

    func testUnknownDeviceAndClosedPairingAreRefused() {
        for (mode, reason) in [("session", "unknown_device"), ("pair", "pairing_closed")] {
            let host = StubHost()
            var output = Data(), closed = false
            let session = DeckServerSession(host: host, write: { output += $0 }, close: { closed = true })
            session.receive(FrameDecoder.encode(Data(
                "{\"v\":1,\"mode\":\"\(mode)\",\"device\":\"\(UUID().uuidString)\",\"eph\":\"AA==\"}".utf8)))
            XCTAssertTrue(String(decoding: output, as: UTF8.self).contains(reason))
            XCTAssertTrue(closed)
        }
    }

    func testWrongCodeCountsAsFailedAttempt() {
        let host = StubHost()
        host.code = "ABCDEFGH"
        var closed = false
        let session = DeckServerSession(host: host, write: { _ in }, close: { closed = true })
        let eph = P256.KeyAgreement.PrivateKey().publicKey.x963Representation.base64EncodedString()
        session.receive(FrameDecoder.encode(Data(
            "{\"v\":1,\"mode\":\"pair\",\"device\":\"\(UUID().uuidString)\",\"eph\":\"\(eph)\"}".utf8)))
        session.receive(FrameDecoder.encode(Data(count: 40)))
        XCTAssertEqual(host.failures, 1)
        XCTAssertTrue(closed)
        XCTAssertNil(session.deviceId)
    }
}

private final class StubHost: DeckHost {
    var code: String?
    var failures = 0
    let macId = "mac", macName = "Mac"
    var state = DeckState()
    func key(forDevice id: String) -> Data? { nil }
    func activePairingCode() -> String? { code }
    func pairingAttemptFailed() { failures += 1 }
    func completePairing(device: String, name: String, key: Data) -> Bool { false }
    func perform(_ action: DeckActionType, value: String?, completion: @escaping (String?) -> Void) {}
    func list(_ what: String, completion: @escaping ([DeckListItem]) -> Void) {}
}

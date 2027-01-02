import Foundation
#if canImport(CryptoKit)
import CryptoKit
#else
import Crypto
#endif

public enum DeckError: Error, Equatable {
    case badHello
    case badFrame
    case notAuthentic
}

public enum DeckCrypto {
    public static let pairingIterations = 100_000
    /// 32 símbolos sem 0/O e 1/I: cada caractere vale 5 bits.
    static let codeAlphabet = Array("23456789ABCDEFGHJKLMNPQRSTUVWXYZ")

    /// Código de 8 caracteres (40 bits). É a senha do pareamento, por isso não pode ser só 6 dígitos:
    /// quem interceptasse o pareamento testaria todos antes de o código vencer.
    public static func newPairingCode() -> String {
        var random = SystemRandomNumberGenerator()
        return String((0..<8).map { _ in codeAlphabet.randomElement(using: &random)! })
    }

    public static func normalize(code: String) -> String {
        String(code.uppercased().filter { codeAlphabet.contains($0) })
    }

    public static func randomKey() -> Data {
        SymmetricKey(size: .bits256).withUnsafeBytes { Data($0) }
    }

    /// PBKDF2-HMAC-SHA256 com saída de um bloco (32 bytes).
    public static func pairingSecret(code: String, salt: Data, iterations: Int = pairingIterations) -> Data {
        let keyed = HMAC<SHA256>(key: SymmetricKey(data: Data(normalize(code: code).utf8)))
        var mac = keyed
        mac.update(data: salt + Data([0, 0, 0, 1]))
        var block = Array(mac.finalize())
        var result = block
        for _ in 1..<iterations {
            var next = keyed
            next.update(data: block)
            block = Array(next.finalize())
            for i in 0..<32 { result[i] ^= block[i] }
        }
        return Data(result)
    }

    public static func transcript(clientHello: Data, serverHello: Data) -> Data {
        var hash = SHA256()
        for part in [clientHello, serverHello] {
            hash.update(data: bigEndian(UInt32(part.count)))
            hash.update(data: part)
        }
        return Data(hash.finalize())
    }

    static func directionKey(shared: Data, secret: Data, transcript: Data, info: String) -> SymmetricKey {
        HKDF<SHA256>.deriveKey(
            inputKeyMaterial: SymmetricKey(data: shared + secret),
            salt: transcript, info: Data(info.utf8), outputByteCount: 32
        )
    }

    static func bigEndian<T: FixedWidthInteger>(_ value: T) -> Data {
        withUnsafeBytes(of: value.bigEndian) { Data($0) }
    }
}

/// Canal cifrado de uma conexão. Cada direção tem sua chave e um contador como nonce,
/// então mensagens repetidas, removidas ou fora de ordem são recusadas.
public final class SecureChannel {
    private let sendKey: SymmetricKey
    private let receiveKey: SymmetricKey
    private var sent: UInt64 = 0
    private var received: UInt64 = 0

    init(sendKey: SymmetricKey, receiveKey: SymmetricKey) {
        self.sendKey = sendKey
        self.receiveKey = receiveKey
    }

    private static func nonce(_ counter: UInt64) throws -> AES.GCM.Nonce {
        try AES.GCM.Nonce(data: Data(count: 4) + DeckCrypto.bigEndian(counter))
    }

    public func seal(_ plain: Data) throws -> Data {
        let box = try AES.GCM.seal(plain, using: sendKey, nonce: Self.nonce(sent))
        sent += 1
        return box.ciphertext + box.tag
    }

    public func open(_ sealed: Data) throws -> Data {
        guard sealed.count >= 16 else { throw DeckError.badFrame }
        do {
            let box = try AES.GCM.SealedBox(
                nonce: Self.nonce(received), ciphertext: sealed.dropLast(16), tag: sealed.suffix(16))
            let plain = try AES.GCM.open(box, using: receiveKey)
            received += 1
            return plain
        } catch {
            throw DeckError.notAuthentic
        }
    }
}

public struct ClientHello: Codable {
    public var v: Int
    public var mode: String
    public var device: String
    public var eph: String
}

public struct ServerHello: Codable {
    public var v: Int
    public var eph: String
    public var mac: String
    public var name: String
}

public enum DeckHandshake {
    /// Chaves de sessão para o lado do Mac. `secret` é a chave do tablet pareado ou a derivada do código.
    public static func serverChannel(
        privateKey: P256.KeyAgreement.PrivateKey, clientEphemeral: String,
        clientHello: Data, serverHello: Data, secret: (Data) -> Data
    ) throws -> SecureChannel {
        guard let raw = Data(base64Encoded: clientEphemeral),
              let peer = try? P256.KeyAgreement.PublicKey(x963Representation: raw) else { throw DeckError.badHello }
        let shared = try privateKey.sharedSecretFromKeyAgreement(with: peer).withUnsafeBytes { Data($0) }
        let transcript = DeckCrypto.transcript(clientHello: clientHello, serverHello: serverHello)
        let psk = secret(transcript)
        return SecureChannel(
            sendKey: DeckCrypto.directionKey(shared: shared, secret: psk, transcript: transcript, info: "lumideck/1 s2c"),
            receiveKey: DeckCrypto.directionKey(shared: shared, secret: psk, transcript: transcript, info: "lumideck/1 c2s")
        )
    }
}

/// Quadros no TCP: tamanho em 4 bytes big-endian seguido do conteúdo.
public struct FrameDecoder {
    public static let maxFrame = 256 * 1024
    private var buffer = Data()

    public init() {}

    public mutating func append(_ data: Data) throws -> [Data] {
        buffer.append(data)
        var frames: [Data] = []
        while buffer.count >= 4 {
            let size = buffer.prefix(4).reduce(0) { $0 << 8 | Int($1) }
            guard size > 0, size <= Self.maxFrame else { throw DeckError.badFrame }
            guard buffer.count >= 4 + size else { break }
            frames.append(Data(buffer.dropFirst(4).prefix(size)))
            buffer = Data(buffer.dropFirst(4 + size))
        }
        return frames
    }

    public static func encode(_ payload: Data) -> Data {
        DeckCrypto.bigEndian(UInt32(payload.count)) + payload
    }
}

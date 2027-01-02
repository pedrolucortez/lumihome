// swift-tools-version:5.9
import PackageDescription

// DeckCore não depende de nada do macOS: também compila em Linux, onde é testado
// com swift-crypto (mesma API do CryptoKit). O aplicativo em si só existe no macOS.
#if os(macOS)
let coreDependencies: [Target.Dependency] = []
let packageDependencies: [Package.Dependency] = []
let platformTargets: [Target] = [
    .executableTarget(name: "LumiDeck", dependencies: ["DeckCore"]),
]
#else
let coreDependencies: [Target.Dependency] = [.product(name: "Crypto", package: "swift-crypto")]
let packageDependencies: [Package.Dependency] = [
    .package(url: "https://github.com/apple/swift-crypto.git", "3.0.0"..<"4.0.0"),
]
let platformTargets: [Target] = [
    .executableTarget(name: "deck-dev-server", dependencies: ["DeckCore"]),
]
#endif

let package = Package(
    name: "LumiDeck",
    platforms: [.macOS(.v13)],
    dependencies: packageDependencies,
    targets: [
        .target(name: "DeckCore", dependencies: coreDependencies),
        .testTarget(name: "DeckCoreTests", dependencies: ["DeckCore"]),
    ] + platformTargets
)

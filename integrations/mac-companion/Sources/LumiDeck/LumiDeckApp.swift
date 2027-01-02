import SwiftUI

@main
struct LumiDeckApp: App {
    @StateObject private var model = CompanionModel()

    var body: some Scene {
        MenuBarExtra {
            CompanionView(model: model)
        } label: {
            Image(systemName: model.connectedCount > 0 ? "square.grid.2x2.fill" : "square.grid.2x2")
                .accessibilityLabel("Lumi Deck")
        }
        .menuBarExtraStyle(.window)
    }
}

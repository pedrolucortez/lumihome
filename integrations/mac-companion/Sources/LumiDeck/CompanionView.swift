import SwiftUI

struct CompanionView: View {
    @ObservedObject var model: CompanionModel

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Lumi Deck").font(.headline)
                Spacer()
                Circle().fill(statusColor)
                    .frame(width: 8, height: 8)
                Text(model.statusText).font(.caption).foregroundStyle(.secondary)
            }
            if let error = model.serverError {
                Text(error).font(.caption).foregroundStyle(.red).fixedSize(horizontal: false, vertical: true)
            }
            Divider()
            pairing
            if !model.devices.isEmpty {
                Divider()
                ForEach(model.devices) { device in
                    HStack {
                        Text(device.name).lineLimit(1)
                        Spacer()
                        Button("Remover") { model.remove(device) }.controlSize(.small)
                    }
                }
            }
            Divider()
            if !model.accessibilityGranted {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Teclas de mídia e bloqueio precisam da permissão de Acessibilidade.")
                        .font(.caption).fixedSize(horizontal: false, vertical: true)
                    Button("Permitir Acessibilidade…") { model.requestAccessibility() }.controlSize(.small)
                }
            }
            Toggle("Permitir executar Atalhos", isOn: $model.shortcutsAllowed)
            Toggle("Abrir ao iniciar o Mac", isOn: Binding(
                get: { model.launchAtLogin }, set: { model.setLaunchAtLogin($0) }))
            if let error = model.loginError { Text(error).font(.caption).foregroundStyle(.red) }
            Divider()
            Button("Encerrar Lumi Deck") { NSApplication.shared.terminate(nil) }
        }
        .toggleStyle(.switch)
        .padding(14)
        .frame(width: 300)
        .onAppear { model.refreshPermissions() }
    }

    private var statusColor: Color {
        if model.serverError != nil { return .red }
        return model.connectedCount > 0 ? .green : .secondary
    }

    @ViewBuilder private var pairing: some View {
        if let code = model.pairingCode {
            VStack(alignment: .leading, spacing: 4) {
                Text("Digite no tablet:").font(.caption).foregroundStyle(.secondary)
                Text("\(String(code.prefix(4)))-\(String(code.suffix(4)))")
                    .font(.system(size: 28, weight: .semibold, design: .monospaced)).textSelection(.enabled)
                HStack {
                    Text("Vale por 2 minutos").font(.caption).foregroundStyle(.secondary)
                    Spacer()
                    Button("Cancelar") { model.stopPairing() }.controlSize(.small)
                }
                if let address = model.localAddress {
                    Text("Endereço deste Mac: \(address)").font(.caption).foregroundStyle(.secondary)
                }
            }
        } else {
            Button("Parear tablet…") { model.startPairing() }
        }
    }
}

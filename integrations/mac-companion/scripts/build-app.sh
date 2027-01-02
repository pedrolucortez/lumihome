#!/bin/bash
# Compila e monta "build/Lumi Deck.app". Requer as ferramentas de linha de comando do Xcode.
# SIGN_IDENTITY="Apple Development: ..." mantém as permissões entre compilações; sem ela, a assinatura é local.
set -euo pipefail
cd "$(dirname "$0")/.."
swift build -c release --product LumiDeck
app="build/Lumi Deck.app"
rm -rf "$app"
mkdir -p "$app/Contents/MacOS"
cp "$(swift build -c release --show-bin-path)/LumiDeck" "$app/Contents/MacOS/LumiDeck"
cat > "$app/Contents/Info.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleIdentifier</key><string>com.lumihome.deck</string>
    <key>CFBundleName</key><string>Lumi Deck</string>
    <key>CFBundleExecutable</key><string>LumiDeck</string>
    <key>CFBundlePackageType</key><string>APPL</string>
    <key>CFBundleShortVersionString</key><string>1.0.0</string>
    <key>CFBundleVersion</key><string>1</string>
    <key>LSMinimumSystemVersion</key><string>13.0</string>
    <key>LSUIElement</key><true/>
    <key>NSLocalNetworkUsageDescription</key><string>Recebe os comandos do tablet pareado na sua rede.</string>
    <key>NSBonjourServices</key><array><string>_lumideck._tcp</string></array>
</dict>
</plist>
PLIST
codesign --force --sign "${SIGN_IDENTITY:--}" "$app"
echo "Pronto: $PWD/$app"

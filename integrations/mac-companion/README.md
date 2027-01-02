# Lumi Deck para macOS

Aplicativo da barra de menus que recebe os comandos da aba **Stream Deck** do Lumi Home pela rede local. Requer macOS 13 ou mais recente.

## Instalar

Com as ferramentas de linha de comando do Xcode (`xcode-select --install`):

```bash
bash scripts/build-app.sh
cp -R "build/Lumi Deck.app" /Applications/
open "/Applications/Lumi Deck.app"
```

Sem `SIGN_IDENTITY`, a assinatura é local e muda a cada compilação: o macOS volta a pedir Acessibilidade e acesso ao Keychain. Para evitar, use um certificado seu: `SIGN_IDENTITY="Apple Development: …" bash scripts/build-app.sh`.

## Parear

1. No Mac, abra o Lumi Deck na barra de menus e clique em **Parear tablet…**.
2. No tablet, abra **Trabalho → Stream Deck → Parear Mac**, escolha o Mac e digite o código.

O código vale por 2 minutos, para um único tablet, e é cancelado após 5 tentativas erradas. Se o Mac não aparecer na lista, digite o endereço mostrado abaixo do código.

## Permissões

| Ação | Permissão no Mac |
| --- | --- |
| Abrir e alternar aplicativos, volume, mudo | Nenhuma |
| Play/Pause, próxima, anterior, bloquear | Acessibilidade |
| Executar Atalhos | Opção **Permitir executar Atalhos**; cada Atalho pode pedir as suas |
| Localizar dispositivo | Acessibilidade para selecionar o dispositivo e reproduzir o som no Buscar |

Para abrir uma guia, crie um botão **Abrir guia no Chrome**, escolha o perfil e informe uma URL HTTP ou HTTPS. Os nomes dos perfis vêm do Chrome instalado no Mac.
Para abrir um favorito, escolha **Favorito do Chrome**, selecione o perfil e busque pelo nome, pasta ou endereço. O botão guarda o identificador do favorito e abre seu endereço atual. A lista inclui endereços HTTP, HTTPS, chrome e arquivos locais.

Para localizar um iPhone, crie um botão **Localizar dispositivo** e selecione o nome na lista do Buscar. O Lumi Deck abre o Buscar e usa seus controles de Acessibilidade. A lista depende do idioma português ou inglês e da interface disponível na versão do macOS.
Ao tocar em um botão antigo que executa o Atalho **Localizar iPhone**, o editor abre para escolher e salvar o dispositivo.

O firewall do macOS precisa aceitar conexões para o Lumi Deck (porta TCP 47800).

## Segurança

- Só as ações de `DeckActionType` são aceitas. Não há execução de comandos livres; um Atalho só roda se o próprio Mac o listar.
- Cada conexão usa chaves P-256 efêmeras combinadas com o segredo do pareamento, HKDF-SHA256 e AES-256-GCM com contador por direção.
- A chave de cada tablet fica no Keychain do Mac e, no Android, cifrada pelo Android Keystore. **Remover** no menu revoga o tablet na hora.
- Um tablet pareado pode abrir qualquer aplicativo e executar qualquer Atalho do usuário. Use a opção de Atalhos se isso for demais.

## Desenvolvimento

| Pasta | Conteúdo |
| --- | --- |
| `Sources/DeckCore` | Protocolo, criptografia e sessão. Sem dependência do macOS |
| `Sources/LumiDeck` | Aplicativo: rede, Keychain, áudio, ações e interface |
| `Sources/deck-dev-server` | Mac simulado para Linux, usado para testar o Android |

O lado Android do protocolo está em `app/src/main/java/com/personalcontrol/center/integrations/deck`. Os dois testes usam os mesmos vetores: ao mudar o protocolo, altere os dois lados.

```bash
swift test                      # no Mac
```

Sem um Mac, com Docker:

```bash
docker run --rm -v "$PWD:/src" -v lumideck-build:/build -w /src swift:5.10 swift test --scratch-path /build
docker run --rm -p 47800:47800 -v lumideck-build:/build swift:5.10 /build/debug/deck-dev-server ABCDEFGH
# na raiz do repositório, com o servidor aberto:
DECK_DEV_SERVER=127.0.0.1:47800:ABCDEFGH ./gradlew :app:testDebugUnitTest --tests '*DeckProtocolTest*'
```

No emulador Android, o endereço do servidor é `10.0.2.2`.

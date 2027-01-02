# Lumi Home

Aplicativo Android em Kotlin e Jetpack Compose para centralizar a casa inteligente e o painel pessoal em uma interface de paisagem. O Lumi Home é a tela inicial. O painel clássico continua disponível pelo menu **Trabalho**.

## Recursos

- **Início** com acesso aos ambientes, agenda e reprodução.
- **Casa e Automações** com dispositivos, cenas, scripts e regras do Home Assistant.
- **Câmeras** com cards padronizados, vídeo Tapo via RTSP e imagens de câmeras do Home Assistant.
- **Agenda** com calendário mensal, compromissos do dia e lembretes em duas colunas.
- **Música e Ambiente** com player Spotify e controles de mídia do Home Assistant.
- **Saúde** com perfis Pedro e Paulo, Apple Saúde e Google Fit via Health Connect.
- **Rotinas** com hábitos locais e **Lumi** para comandos de voz.
- **Trabalho** abre o painel existente com Spotify, Agenda, Redmine, Lembretes, Codex, Muse e Dot.
- **Config** reúne brilho, descanso, papel de parede, proteção OLED e animações.

## Integrações

### Home Assistant

Em **Config** ou em **Ajustes → Home Assistant**, informe a URL e um token de longa duração do Home Assistant. Depois de conectar, escolha os dispositivos de cada ambiente. O estado é atualizado em tempo real. Sem escolha manual, a associação é feita pelo nome.

### Tapo

Em **Câmeras**, configure cada uma das duas câmeras com IP ou nome de rede (há um botão **Buscar na rede**) e a conta da câmera criada no aplicativo Tapo em Configurações avançadas. O suporte depende do modelo e da disponibilidade de RTSP. O Android precisa alcançar a câmera pela rede. Consulte a [documentação da TP-Link](https://www.tp-link.com/latam/support/faq/2680/).

### Saúde

- **Pedro** pode importar o XML do Apple Saúde ou usar o auxiliar iOS com um servidor HTTPS privado para sincronização. Consulte o [guia do auxiliar](integrations/apple-health/README.md).
- **Paulo** lê dados do Google Fit compartilhados com o Health Connect no Android, mediante autorização.

### Serviços do painel

| Serviço | Configuração |
| --- | --- |
| Spotify | MediaSession local ou OAuth PKCE |
| Google Calendar | Calendário Android com permissão de leitura ou OAuth |
| Redmine | URL do servidor e API Key |
| Lembretes | Microsoft Graph com OAuth |
| Codex | API de uso e importação local de sessões JSONL |
| Muse e Dot | Endpoints autorizados, importação ou FCM conforme a integração |

Prefira HTTPS para conexões remotas. Tokens de conexão protegidos pelo armazenamento seguro do app usam o Android Keystore.

### Stream Deck

No tema Mesa, a aba **Stream Deck** da barra lateral controla um Mac pela rede local: abrir aplicativos, mídia, volume, bloqueio e Atalhos. Nos outros temas, abra pelo Spotlight. Toque executa, segurar e soltar edita, segurar e arrastar reorganiza. O Mac precisa do [Lumi Deck](integrations/mac-companion/README.md).

### Redmine no painel Trabalho

- **Consultar** pesquisa tarefas no servidor, inclusive fechadas, e abre o Kanban por status. Use **Subtarefas** para explorar agrupamentos.
- **Histórico de horas** consulta e corrige apontamentos pessoais por período ou tarefa. No Redmine Demander, é possível registrar início e fim.
- No detalhe, **Editar e anexar** altera o título e a contextualização ou envia um arquivo. **Mover ou copiar** permite escolher a sprint e o agrupador de destino.
- Em **Consultar → Movidesk**, salve sua chave individual do MCP técnico da Demander. A mesma chave habilita a consulta de histórico em **IA**. Para vincular um ticket, consulte-o e confirme o ID da tarefa Redmine.

## Desenvolvimento

O painel Trabalho oferece os temas Industrial OLED, StandBy Clássico e **Mesa**.
Selecione Mesa em **Configurações → Tema da interface**.
O tema Mesa usa navegação lateral e cartões compactos para o painel, player,
agenda, configurações e Redmine. A cor principal e o papel de parede podem ser
selecionados nas configurações do Mesa.

Requisitos incluem JDK 17, Android SDK com API 36 e Gradle Wrapper. O dispositivo-alvo é o Samsung Galaxy A16 4G (SM-A165M).

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew :app:assembleRelease
```

O build release atual usa a chave de assinatura debug definida em `app/build.gradle.kts`. Configure uma chave própria antes de distribuir o aplicativo publicamente.

## Instalação via ADB

```bash
adb devices
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n com.personalcontrol.center/.MainActivity
```

A opção `-r` preserva os dados quando a assinatura instalada é compatível.

## Documentação

- [Lumi Home](docs/lumi-home.md)
- [Sincronização Apple Saúde](integrations/apple-health/README.md)
- [Lumi Deck para macOS](integrations/mac-companion/README.md)

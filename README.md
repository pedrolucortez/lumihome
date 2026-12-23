# Personal Control Center

Aplicativo Android nativo (Kotlin + Jetpack Compose) inspirado no **Apple StandBy**, projetado para permanecer em orientação paisagem exibindo sete serviços pessoais em uma interface grafite OLED otimizada para baixo consumo de bateria.

## Dispositivo-alvo validado

- **Samsung Galaxy A16 4G (`SM-A165M`)**
- Android **17** (API **37**) · One UI **9.0**
- MediaTek Helio G99 (`arm64-v8a`)
- `1080 × 2340 px` · `450 dpi` (`832 × 384 dp` em paisagem) · `60/90 Hz`

## Stack & Arquitetura

- **Arquitetura:** MVVM + Clean Architecture + Offline-First (Room como fonte única de verdade)
- **UI:** Jetpack Compose + Material 3 personalizado (tokens Apple StandBy OLED `#09090B`, `#141417`, `#1C1C21`, `#29292F`)
- **Estado & Navegação:** `StateFlow` + Coroutines + Navigation Compose (rotas type-safe)
- **Dados:** Room (10 entidades independentes) + DataStore Preferences
- **Segurança:** Android Keystore nativo (`AES-256-GCM`) cifrando credenciais e tokens
- **Rede:** Ktor Client (`OkHttp`) + `kotlinx.serialization`
- **DI & Background:** Hilt + `WorkManager` (4 `HiltWorker`s periódicos com backoff exponencial) + FCM opcional
- **Mídia:** AndroidX Media3 (`ExoPlayer`) condicional para notas de voz com áudio real + Coil 3
- **Testes:** JUnit + MockK + Coroutines Test + Compose UI Test

## Telas principais

1. **Painel de Controle:** 7 widgets na ordem exata (`Codex`, `Spotify`, `Muse`, `Dot`, `Agenda`, `Redmine`, `Lembretes`), anéis concêntricos animados, progresso musical interpolado localmente e checklist interativo.
2. **Visão Geral de Widgets:** filtros por categoria, estado de conexão, última atualização e visibilidade em DataStore sem desconectar integrações nem apagar dados.
3. **Detalhes do Codex:** 2 colunas, filtro Hoje/Semana, separação estrita entre tempo configurável (padrão 5h/35h) e tokens reais, histórico e importador local `rollout-*.jsonl` do Codex CLI.
4. **Alertas do Muse:** 2 colunas (`Todos`/`Não lidos`), marcação de leitura, abertura segura da origem e suporte a webhook/FCM.
5. **Alertas do Dot — ChatGPT:** 2 colunas, transcrição completa com cópia, importador de exportação oficial (`conversations.json`) e player Media3 exibido apenas quando houver áudio.
6. **Detalhes do Redmine:** 2 colunas com 5 filtros (`Status`, `Prioridade`, `Projeto`, `Responsável`, `Prazo`), subtarefas e comentários reais, atualização de status e registro de horas.
7. **Ajustes & Central de Sincronização:** 9 categorias (`Sincronização`, `Aparência`, `Widgets`, `Codex`, `Spotify`, `Agenda`, `Redmine`, `Muse & Dot`, `Sistema` com diagnóstico, atalho de bateria Samsung e logs).

## Spotlight e captura rápida

Deslize para cima ou para baixo sobre o relógio (Painel Clássico/Industrial, Player ou Foco) para abrir o **Spotlight**. Ele lista atalhos para as telas e ações do app e oferece uma captura universal por texto ou voz, que pode ser salva como lembrete, nota no Post-it, tarefa do Redmine ou enviada para o ChatGPT ou o Muse.

## Compilação, Testes e Instalação via ADB

```bash
# Definir JAVA_HOME se o JDK não estiver no PATH (ex.: JBR do Android Studio)
export JAVA_HOME=/home/pedro/Downloads/android-studio/jbr

# Testes unitários e build debug
./gradlew :app:testDebugUnitTest :app:assembleDebug

# Compilar apenas o APK debug  -> app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleDebug

# Compilar o APK release (R8/minificado, assinado com a chave debug) -> app/build/outputs/apk/release/app-release.apk
./gradlew :app:assembleRelease

# Testes + release em um só passo
./gradlew :app:testDebugUnitTest :app:assembleRelease

# Verificar dispositivo conectado
adb devices

# Instalar e iniciar no Samsung SM-A165M (debug)
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.personalcontrol.center/.MainActivity

# Instalar e iniciar a versão release
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -S -W -n com.personalcontrol.center/.MainActivity

# Testes de interface Compose no dispositivo físico
./gradlew :app:connectedDebugAndroidTest
```

> **Windows (PowerShell):** use `.\gradlew.bat` no lugar de `./gradlew`, a partir da raiz do projeto
> (ex.: `.\gradlew.bat :app:assembleRelease`). O release é assinado com a chave debug
> (`signingConfig` em `app/build.gradle.kts`) e tem o mesmo `applicationId` do debug, então
> `adb install -r` atualiza o app sem perder os dados.
>
> **Depurar um crash do release:** o R8 ofusca os nomes. Use o mapa gerado em
> `app/build/outputs/mapping/release/mapping.txt` com o `retrace` do SDK
> (`cmdline-tools/latest/bin/retrace`) para ler o stack trace do `adb logcat`.

## Credenciais e Endpoints Oficiais

Todas as credenciais são armazenadas localmente, cifradas via Android Keystore (`AES-256-GCM`).

| Serviço | API / Mecanismo Oficial | Credencial necessária |
| :--- | :--- | :--- |
| **Spotify** | MediaSession nativa (grátis, toca direto no celular) ou Web API OAuth PKCE opcional | Acesso às notificações (sem chave) ou `Client ID` |
| **Google Calendar** | Agenda nativa `CalendarContract` (grátis, sem Google Cloud) ou API v3 OAuth opcional | Permissão `READ_CALENDAR` (sem chave) ou `OAuth Client ID` |
| **Redmine** | REST API (`X-Redmine-API-Key`) | URL HTTPS + API Key pessoal |
| **Lembretes (Apple)** | Microsoft Graph To Do API + OAuth 2.0 PKCE (`personalcontrol://callback/microsoft`) | `Application (Client) ID` (Azure Entra ID) + conta Outlook ativa nos Lembretes do iPhone |
| **Codex / OpenAI** | Organization Usage/Costs API + JSONL local (`~/.codex/sessions/`) | `OpenAI Admin API Key` (`sk-admin-...`) |
| **Muse** | Adaptador HTTP Webhook JSON / FCM | URL do endpoint + Bearer Token (opcional) |
| **Dot — ChatGPT** | Backend intermediário autorizado / Exportação `conversations.json` / FCM | URL do endpoint + Bearer Token (opcional) |
| **Firebase (opcional)** | Firebase Cloud Messaging | `app/google-services.json` |

## Limitações técnicas conhecidas

- **Spotify Free:** os endpoints de controle (`play`, `pause`, `next`, `previous`) retornam `403 PREMIUM_REQUIRED`; o app detecta o plano via `GET /v1/me`.
- **Limites Codex / ChatGPT:** as janelas móveis de 5h e cota semanal de assinatura não são expostas por API pública. O app separa claramente **tempo configurável**, **tokens reais da API** e **sessões importadas**.
- **Dot — ChatGPT:** sem scraping; dados internos do ChatGPT consumidor não possuem API pública aberta.
- **Gerenciamento de bateria Samsung (One UI):** para garantir execução confiável do `WorkManager`, defina o aplicativo como **Sem restrições** (atalho disponível em **Ajustes → Sistema → Bateria**).
- **Modo Painel vs. Modo Econômico:** no Modo Painel a tela permanece ligada via `FLAG_KEEP_SCREEN_ON` somente enquanto a `Activity` está visível, com brilho per-window e proteção OLED anti-burn-in. No Modo Econômico a flag é removida, animações são reduzidas e o polling é desacelerado (3×; polling rápido do Spotify pausado).

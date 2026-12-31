# Lumi Home

O Lumi Home é a tela inicial do aplicativo. Abra o menu pelo botão no canto superior esquerdo ou deslize da borda esquerda para a direita. Ao tocar em **Trabalho**, o menu abre diretamente o painel existente.

## Conectar a casa

1. No Home Assistant, crie um token de acesso de longa duração no perfil do usuário.
2. No Lumi Home, abra **Configurações → Conexões**. A mesma tela existe em **Ajustes → Home Assistant**, no painel.
3. Informe a URL da instalação e o token, depois toque em **Salvar e conectar**. A conexão é testada antes de ser gravada.
4. Se quiser, escolha os dispositivos de cada ambiente.

Prefira HTTPS. HTTP é aceito para endereços locais e transmite o token sem criptografia. O token é armazenado com a chave do Android Keystore. Use uma rede confiável e uma conta com acesso apenas aos dispositivos necessários.

## Dispositivos e cenas

- O estado dos dispositivos chega em tempo real pelo WebSocket do Home Assistant enquanto uma tela da casa está aberta. Se essa conexão cair, o app consulta o servidor pela API comum e tenta reconectar.
- Os botões rápidos do Início são editáveis. Toque em **Editar** e depois em um botão para mudar nome, ícone, rotina e ações da casa, ou em **Novo** para criar. Ao tocar em um botão configurado, as ações são executadas e a rotina escolhida é marcada como feita hoje. Um botão ainda sem ações nem rotina abre o editor.
- Um widget pode ter vários vínculos. Ao criar ou editar, abra **Vincular dispositivos**, filtre por ambiente, tipo ou estado e marque quantos quiser. Um toque liga todos ou, se algum estiver ligado, desliga todos. Fechaduras do grupo são trancadas, nunca destrancadas.
- **Bloquear a tela** é uma ação de widget. Escolha o que cada dispositivo faz antes (por exemplo, desligar luzes e ar-condicionado): o app envia os comandos e depois bloqueia e apaga a tela. No primeiro uso o Android pede para ativar o Lumi Home como administrador do aparelho, com permissão só para bloquear a tela. Para desinstalar o app, desative antes essa autorização nas configurações de segurança do Android.
- A tela Casa lista entidades de iluminação, tomadas, clima, ventiladores e persianas do Home Assistant.
- No modo automático, os cartões de ambientes associam entidades pelos nomes ou IDs contendo Sala, Quarto, Cozinha e Escritório. Em **Configurações → Ambientes**, é possível escolher as entidades.
- No Painel, o card do ambiente mostra a temperatura medida pelo ar-condicionado quando não há sensor próprio. O botão de energia liga e desliga o ar. Deslize o card para o lado para trocar de ambiente; o card de câmeras funciona igual. Com o ar ligado, use − e + no card do ambiente ou em um widget de ar-condicionado. Escolha em **Configurações → Ambientes** a qual ambiente cada ar pertence.
- Automações permitem ativar, desativar e executar regras existentes.
- Câmeras Tapo podem ser configuradas individualmente por RTSP quando o modelo é compatível. **Buscar na rede** procura câmeras no Wi-Fi atual do celular. O vídeo começa sozinho no cartão, sem som. Toque para abrir em tela cheia.
- Câmeras do Home Assistant começam ao vivo no cartão, sem som (HLS). Toque para abrir em tela cheia. O vídeo também funciona fora de casa se o servidor for acessível. Sem conexão, os cartões exibem prévias ilustrativas identificadas.
- LEDs podem ser controlados por entidades `light` do Home Assistant. Para um ESP32, integre o dispositivo ao Home Assistant, por exemplo via ESPHome.

Agenda, lembretes, Redmine e Spotify reutilizam as integrações existentes do painel. A seleção de perfil e a marcação diária de hábitos são locais ao aparelho. A seção Saúde oferece os perfis Pedro e Paulo. Consulte o [guia Apple Saúde](../integrations/apple-health/README.md) para configurar a sincronização de Pedro. Paulo usa o Health Connect.

## Configurações

As configurações têm um menu lateral dividido em Painel, Aparelho, Casa e Mais. Brilho, proteção OLED e animações ficam em **Tela e brilho**. Tempo de espera e fundos do descanso ficam em **Modo descanso**.

Em **Cor dos cards**, escolha a cor e a opacidade dos cards e botões do Lumi Home. A escolha geral vale para todas as telas, incluindo as abas e os botões do topo. Diálogos, imagens de câmera e o painel de trabalho não mudam. Toque em um card na prévia para mudar só ele. O texto muda entre claro e escuro conforme o fundo. O card de clima mantém a imagem do tempo até receber uma cor própria, e a imagem da câmera cobre o card inteiro.

## Clima

Toque no nome da cidade, na tela **Clima**, para buscar e escolher a cidade da previsão. No modo automático a cidade vem do endereço de internet e pode ser a do provedor.

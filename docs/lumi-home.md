# Lumi Home

O Lumi Home é a tela inicial do aplicativo. Abra o menu pelo botão no canto superior esquerdo ou deslize da borda esquerda para a direita. Ao tocar em **Trabalho**, o menu abre diretamente o painel existente.

## Conectar a casa

1. No Home Assistant, crie um token de acesso de longa duração no perfil do usuário.
2. No Lumi Home, abra **Config**. A mesma tela existe em **Ajustes → Home Assistant**, no painel.
3. Informe a URL da instalação e o token, depois toque em **Salvar e conectar**. A conexão é testada antes de ser gravada.
4. Se quiser, ajuste o intervalo de atualização, os dispositivos de cada ambiente e as cenas rápidas.

Prefira HTTPS. HTTP é aceito para endereços locais e transmite o token sem criptografia. O token é armazenado com a chave do Android Keystore. Use uma rede confiável e uma conta com acesso apenas aos dispositivos necessários.

## Dispositivos e cenas

- A tela Casa lista entidades de iluminação, tomadas, clima, ventiladores e persianas do Home Assistant.
- No modo automático, os cartões de ambientes associam entidades pelos nomes ou IDs contendo Sala, Quarto, Cozinha e Escritório. Em **Config → Dispositivos por ambiente**, é possível escolher as entidades.
- No modo automático, as cenas rápidas procuram cenas ou scripts com os nomes exibidos nos botões. Em **Config → Cenas rápidas**, é possível escolher outra cena ou script.
- Automações permitem ativar, desativar e executar regras existentes.
- Câmeras Tapo podem ser configuradas individualmente por RTSP quando o modelo é compatível.
- Câmeras do Home Assistant mostram uma foto atualizada a cada 10 segundos. Toque no cartão para abrir o vídeo ao vivo (HLS), que também funciona fora de casa se o servidor for acessível. Sem conexão, os cartões exibem prévias ilustrativas identificadas.
- LEDs podem ser controlados por entidades `light` do Home Assistant. Para um ESP32, integre o dispositivo ao Home Assistant, por exemplo via ESPHome.

Agenda, lembretes, Redmine e Spotify reutilizam as integrações existentes do painel. A seleção de perfil e a marcação diária de hábitos são locais ao aparelho. A seção Saúde oferece os perfis Pedro e Paulo. Consulte o [guia Apple Saúde](../integrations/apple-health/README.md) para configurar a sincronização de Pedro. Paulo usa o Health Connect.

As opções de descanso, tempo de espera, papel de parede, brilho, proteção OLED e animações ficam em **Config → Tela e modo descanso**.

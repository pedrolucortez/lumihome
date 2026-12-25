# Apple Saúde no Lumi Home

O Android lê o resumo de um servidor privado. O aplicativo auxiliar no iPhone
solicita acesso ao HealthKit e envia passos e frequência média do dia, além do sono
nas últimas 24 horas. O iOS pode entregar atualizações em segundo plano quando
houver alterações. A frequência depende do sistema, da conectividade e das
permissões. Abra o app e use “Enviar resumo agora” para testar.

## Servidor

Em uma máquina sua, execute `relay/relay.py` com Python 3. Defina
`LUMI_READ_TOKEN` e `LUMI_WRITE_TOKEN` como dois segredos aleatórios distintos
de pelo menos 32 caracteres. Gere-os, por exemplo, com `openssl rand -hex 32`.
Defina `LUMI_HEALTH_FILE` para um arquivo em diretório privado e gravável.
O servidor escuta apenas em 127.0.0.1:8765. Publique somente /summary por um
proxy HTTPS com certificado válido, de preferência em rede privada ou VPN.
Não exponha o servidor HTTP diretamente. Proteja o arquivo de resumo e seus backups.
O token de leitura vai no Android e o de envio no iPhone.

## iPhone

Em um Mac com Xcode e XcodeGen, execute `xcodegen generate` nesta pasta
`ios`. Abra o projeto gerado no Xcode, escolha sua equipe de assinatura e um
identificador de pacote único. Confira a capacidade HealthKit e a autorização
de entrega em segundo plano na assinatura. Instale no iPhone físico, informe
a URL HTTPS completa terminada em /summary e o token de envio. Autorize as
categorias solicitadas.

## Android

Em Lumi Home → Saúde → Pedro → Configurar sincronização, informe a mesma URL
HTTPS e o token de leitura. A tela consulta o servidor a cada minuto enquanto
esse perfil está aberto. O último resumo recebido fica disponível offline.
A importação manual de XML continua disponível.

O auxiliar iOS requer compilação e teste em um iPhone com assinatura válida.
O servidor e o proxy precisam ser configurados pelo proprietário. Nenhum serviço
externo é provisionado automaticamente.

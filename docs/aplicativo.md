# Aplicativo Android

## Objetivo
Apresentar as medições elétricas disponibilizadas pelo backend em uma interface móvel desenvolvida em Kotlin.

## Integração
O aplicativo utiliza a API do servidor para consultar as informações. Configurar URL com o endereço acessível do computador que executa o backend. Em celular físico, `localhost` aponta para o próprio celular; em emulador Android padrão, `10.0.2.2` pode acessar o host.

## Organização do código
| Elemento | Responsabilidade a identificar |
|---|---|
| Tela/Activity/Composable | Interface de consumo |
| Cliente HTTP | Consulta à API |
| Modelo de dados | Conversão da resposta |
| Configuração | Endereço do servidor |

Identificar nomes reais de arquivos, biblioteca HTTP, estratégia de atualização e tratamento de falhas no código final. Não pressupor uma arquitetura específica como MVVM.

## Uso
1. Iniciar backend e ESP32 conforme manual.
2. Verificar acesso do dispositivo Android ao servidor.
3. Abrir o aplicativo e consultar a tela de monitoramento.
4. Comparar dados exibidos com a resposta da API durante o teste da lâmpada.

## Evidências
Adicionar capturas da tela real em `imagens/`, identificando carga desligada, ligada e eventual falha de comunicação. Registrar quais grandezas são de fato exibidas, unidades e comportamento sem dados. Se houver APK final, disponibilizar via release.

Referência: [Android Developers](https://developer.android.com/).

# Requisitos do EnergyTrack

## Escopo
Monitorar uma lâmpada por meio do PZEM-004T v3 e ESP32, disponibilizando medições em um aplicativo Android. O sistema tem finalidade acadêmica; não se destina à cobrança de energia nem ao acionamento remoto da carga, salvo implementação posterior.

## Requisitos funcionais
| ID | Requisito | Critério de aceitação | Teste |
|---|---|---|---|
| RF01 | Adquirir grandezas elétricas | Sensor retorna leitura válida | T01 |
| RF02 | Transmitir medições ao backend | Servidor recebe uma medição do ESP32 | T04 |
| RF03 | Disponibilizar medições pela API | Cliente consulta dados recebidos | T04 |
| RF04 | Exibir consumo no Android | Tela apresenta dados coerentes com a API | T05 |
| RF05 | Identificar variação de carga | Potência aumenta ao ligar a lâmpada | T02, T03 |

## Requisitos não funcionais propostos
| ID | Requisito | Verificação |
|---|---|---|
| RNF01 | Usar rede Wi-Fi para integração | T04 |
| RNF02 | Organizar execução embarcada com FreeRTOS | Revisão do firmware |
| RNF03 | Tratar falhas de comunicação sem apresentar valores inválidos como reais | T06, T07 |
| RNF04 | Possibilitar reprodução do protótipo | Seguir manual de instalação |
| RNF05 | Manter montagem elétrica protegida | Inspeção por responsável qualificado |
| RNF06 | Não versionar credenciais | Revisão dos arquivos e histórico |

Os requisitos acima são critérios de projeto, não uma declaração de conformidade. Metas quantitativas de latência e frequência de atualização devem ser definidas após conhecer o firmware e a necessidade da demonstração.

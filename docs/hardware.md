# Hardware

## Componentes e lista de materiais (BOM)
| Item | Quantidade prevista | Função | Custo real (R$) |
|---|---:|---|---|
| ESP32 DevKit | 1 | Processamento e Wi-Fi | A registrar |
| PZEM-004T v3 | 1 | Medição elétrica | A registrar |
| Transformador de corrente (TC) | 1 | Medição da corrente | A registrar |
| Lâmpada e soquete | 1 conjunto | Carga monitorada | A registrar |
| Cabo/fonte USB | 1 | Alimentação ESP32 | A registrar |
| Proteção, invólucro e conexões apropriadas | Conforme montagem | Segurança | A registrar |

Confirmar variante, corrente nominal, identificação dos terminais e acessórios do PZEM real. Não assumir que o TC de outra versão é compatível.

## Interface de comunicação conhecida
| ESP32 | Função | Observação |
|---|---|---|
| GPIO17 | UART2 TX | Confirmar firmware |
| GPIO16 | UART2 RX | Confirmar firmware |

A compatibilidade de níveis lógicos e alimentação da interface deve ser verificada no manual da variante real. Não ligar sinais de 5 V diretamente a entradas do ESP32 sem verificar adequação.

## Grandezas disponíveis no módulo
Tensão (V), corrente (A), potência ativa (W), energia acumulada (kWh), frequência (Hz) e fator de potência (adimensional). A presença de cada campo na aplicação deve ser confirmada.

## Esquema funcional (não é esquema de ligação)
```mermaid
flowchart LR
 subgraph AC[Domínio da rede elétrica]
 L[Carga] --- P[PZEM e TC]
 end
 subgraph LV[Domínio de baixa tensão]
 E[ESP32] --- U[Fonte USB]
 end
 P ---|Interface serial compatível| E
```

**Segurança:** a rede elétrica oferece risco de choque e incêndio. Não energizar circuitos expostos, não usar protoboard para tensão de rede e não realizar montagem ou manutenção energizada. O esquema elétrico final deve ser elaborado e validado por pessoa qualificada, com proteção e isolamento apropriados. Este documento não autoriza a ligação à tomada.

## Evidências a anexar
- `imagens/esquema-eletrico.png`: esquema validado, incluindo proteção e separação dos domínios.
- `imagens/prototipo.jpg`: foto da montagem final protegida.
- Manual/datasheet da variante PZEM e placa ESP32 efetivamente utilizada.

Referência: [ESP-IDF](https://docs.espressif.com/projects/esp-idf/).

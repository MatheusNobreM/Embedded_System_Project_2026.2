# Relatório técnico — EnergyTrack

**Universidade Federal do Ceará — Campus Quixadá**  
Engenharia da Computação | Sistemas Embarcados | 2026.2

**Equipe:** Maria Eduarda Almeida Rodrigues; demais integrantes a confirmar.  
**Professor:** a preencher.

## 1. Introdução
O monitoramento de energia elétrica permite observar como cargas consomem energia. O EnergyTrack propõe um protótipo acadêmico que integra aquisição de grandezas elétricas, comunicação em rede e visualização móvel.

## 2. Objetivo
Desenvolver um sistema embarcado para monitorar uma lâmpada e disponibilizar as medições em aplicativo Android por meio de um backend.

## 3. Fundamentação
O PZEM-004T v3 é empregado na medição de grandezas elétricas AC. O ESP32 oferece processamento e conectividade Wi-Fi. O FreeRTOS fornece mecanismos para organizar tarefas embarcadas. O FastAPI permite disponibilizar dados via HTTP e o Kotlin é utilizado no aplicativo Android.

## 4. Materiais e métodos
O protótipo utiliza ESP32 DevKit, PZEM-004T v3 com transformador de corrente, lâmpada, alimentação e montagem protegida. O desenvolvimento contempla firmware, backend e interface móvel. A validação proposta compara estados da carga e coerência dos dados entre camadas, além de ensaios de comunicação.

## 5. Desenvolvimento
A arquitetura separa aquisição, comunicação e apresentação. A interface serial é baseada em UART/Modbus RTU; o backend opera via rede local e disponibiliza informações ao aplicativo. A descrição detalhada está em [arquitetura.md](arquitetura.md), [hardware.md](hardware.md), [firmware.md](firmware.md), [backend.md](backend.md) e [aplicativo.md](aplicativo.md).

## 6. Resultados e discussão
Inserir tabela de medições reais, fotos do protótipo, capturas do aplicativo e resultados de testes. Discutir estabilidade, limitações e diferenças observadas. Consultar [testes.md](testes.md). Não há evidências suficientes para afirmar desempenho ou precisão quantitativos nesta versão.

## 7. Conclusão
O projeto reúne tecnologias de sistemas embarcados, IoT e desenvolvimento móvel em um protótipo de monitoramento. A conclusão definitiva sobre cumprimento dos objetivos depende dos resultados registrados durante a validação integrada.

## 8. Referências
- [ESP-IDF](https://docs.espressif.com/projects/esp-idf/)
- [FreeRTOS](https://www.freertos.org/)
- [PlatformIO](https://docs.platformio.org/)
- [FastAPI](https://fastapi.tiangolo.com/)
- [Android Developers](https://developer.android.com/)

Complementar com datasheet real do PZEM, datas de acesso e formato exigido pelo professor. Este é um relatório-base, não a versão acadêmica final validada.

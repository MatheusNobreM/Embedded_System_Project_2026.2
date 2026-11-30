# Arquitetura do sistema

O EnergyTrack separa aquisição embarcada, disponibilização de dados e interface móvel.

```mermaid
flowchart LR
 L[Lâmpada] --- P[PZEM-004T v3 e TC]
 P -->|UART / Modbus RTU| E[ESP32 / FreeRTOS]
 E -->|Wi-Fi| B[FastAPI]
 B -->|API REST| A[Android / Kotlin]
```

| Componente | Responsabilidade | Justificativa |
|---|---|---|
| PZEM | Medir grandezas elétricas | Módulo dedicado à medição AC |
| ESP32 | Ler sensor e transmitir dados | UART e Wi-Fi integrados |
| FreeRTOS | Organização da execução embarcada | Suporte a tarefas e sincronização |
| FastAPI | Interface entre dispositivo e aplicativo | API HTTP e documentação automática |
| Android | Apresentar medições | Interface móvel nativa |

## Fluxo lógico de dados
```mermaid
sequenceDiagram
 participant P as PZEM
 participant E as ESP32
 participant B as Backend
 participant A as Android
 E->>P: Solicita leitura
 P-->>E: Retorna grandezas
 E->>B: Transmite medição
 A->>B: Consulta dados
 B-->>A: Retorna dados
```
O diagrama representa o fluxo conceitual. Confirmar métodos HTTP, rotas, periodicidade e armazenamento no código final.

## Implantação local
Servidor executado em computador, ESP32 conectado ao Wi-Fi e aplicativo com acesso ao endereço do servidor. A porta conhecida é 8000. O endereço 0.0.0.0 é usado para escuta do servidor, não como destino do cliente.

## Limites e decisões
A lâmpada é uma carga monitorada, não necessariamente controlada pelo sistema. O armazenamento persistente, autenticação, HTTPS e acesso remoto não estão confirmados. Registrar essas características após revisão do código.

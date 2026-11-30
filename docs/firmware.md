# Firmware embarcado

## Ambiente
ESP32, ESP-IDF, FreeRTOS e PlatformIO. A interface conhecida do sensor é UART2 (TX GPIO17, RX GPIO16), usando Modbus RTU. Confirmar configuração em código.

## Funcionamento lógico
```mermaid
flowchart TD
 A[Inicialização] --> B[Configuração de periféricos e rede]
 B --> C[Solicitação de leitura]
 C --> D{Leitura válida?}
 D -->|Sim| E[Preparar medição]
 E --> F[Transmitir ao backend]
 D -->|Não| G[Registrar falha]
 F --> H[Aguardar próximo ciclo]
 G --> H
 H --> C
```
Fluxograma conceitual; o tratamento efetivo de falhas precisa ser conferido no firmware.

## FreeRTOS
Registrar tarefas reais consultando as chamadas de criação de tarefas e seus parâmetros. Não interpretar os blocos do fluxograma como tarefas independentes sem verificar.

| Nome no código | Responsabilidade | Prioridade | Pilha | Período | Sincronização |
|---|---|---|---|---|---|
| A confirmar | Aquisição, comunicação ou outra função real | A confirmar | A confirmar | A confirmar | A confirmar |

Verificar uso de `xTaskCreate`, `xTaskCreatePinnedToCore`, `vTaskDelay`, filas, semáforos ou mutexes quando presentes. Descrever como dados compartilhados são protegidos e como se evita bloquear a aquisição.

## Comunicação
- Sensor: confirmar baud rate, endereço Modbus, timeout, formato e tratamento de erros.
- Rede: confirmar SSID configurável, endereço do backend, método HTTP, formato da mensagem, intervalo de envio e reconexão.
- Validação: não confundir falha de leitura com consumo zero. Registrar erros e comportamento real.

## Compilação
No diretório com `platformio.ini`:
```bash
pio run
pio run -t upload
pio device monitor
```
Configure credenciais localmente. Para diagnóstico, registre logs sem senhas ou tokens. Não energize a carga durante gravação ou ajustes físicos sem procedimento validado.

## Referências
[ESP-IDF](https://docs.espressif.com/projects/esp-idf/) · [FreeRTOS](https://www.freertos.org/) · [PlatformIO](https://docs.platformio.org/)

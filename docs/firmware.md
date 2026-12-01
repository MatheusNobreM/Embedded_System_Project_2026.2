# Firmware (energytrack-fw-3.2/) — contexto rápido

ESP32 DevKit (WROOM-32, 240 MHz, 4 MB de flash) + PZEM-004T v3, ESP-IDF 6.1
(`platform = espressif32@8.0.0`) compilado pelo **PlatformIO**. Detalhe
função a função: `energytrack-fw-3.2/docs/guia-do-codigo.md`.

## Ambientes (platformio.ini)

| Ambiente | `ET_APP` | O que é |
|---|---|---|
| `energytrack_fw` | `energytrack` | WPS 3.1: tarefas de tempo real, processamento e telemetria Wi-Fi |
| `energytrack_selftest` | `selftest` | WPS 3.2: self-test do PZEM, LED e log (`>>> SELFTEST PASS <<<` após 60 s), sem rede |
| `energytrack_demo` | `energytrack` + `ET_DEMO=1` | o mesmo do `energytrack_fw` com limites que lâmpadas alcançam (meta 5 Wh, dia de 1 h, limite 40 W) |

`src/CMakeLists.txt` escolhe os fontes por `ET_APP` (o ESP-IDF não aceita
`build_src_filter`). Todos os ambientes rodam `extra_scripts = pre:tools/env_pio.py`.

## Tarefas e núcleos (app/energytrack_main.c + src/rt/rt_tasks.c)

| Tarefa | Núcleo | Prio | Liberada por | Período | Deadline | Orçamento | Tipo | Dona de |
|---|---|---|---|---|---|---|---|---|
| `proc` | 1 | 5 | fila de amostras do `pzem` | ≥ 500 ms | 50 ms | 4 ms | hard | estado do processamento (`s_proc`) |
| `pzem` | 1 | 3 | gptimer a cada 1 s (ISR → fila) | 1 s | 500 ms | 3 ms + até 220 ms esperando a UART | hard | UART2 |
| `status` | 1 | 2 | periódica | 50 ms | 50 ms | 1 ms | soft | LED (GPIO2) |
| `report` | 1 | 1 | periódica | 2 s | 2 s | 30 ms | soft | console (UART0) |
| `net` | **0** | 2 | periódica | 5 s | 5 s | 20 ms + até 3 s de HTTP | soft, fora da RTA | Wi-Fi e cliente HTTP |
| `init` | 1 | 10 | — | — | — | — | — | inicializa e se apaga |

Comunicação (só filas do FreeRTOS, cada recurso com uma tarefa dona):

- ISR do timer → `s_q_pzem_release` (1 liberação pendente) → `pzem`
- `pzem` → `s_q_samples` (8 posições, `sample_msg_t`) → `proc`
- `proc` → `s_q_snapshot` (caixa de 1, `xQueueOverwrite`) → `status`, `report`, `net` (`xQueuePeek`)
- `net` (ou `init`, sem rede) → `s_q_net` (estado da rede) → `report`

Partida (`init_task`): console, LED, UART2 → filas → monitores → cria as 4
tarefas do núcleo 1 → `start_network()` (confere `.env`; se válido cria a
`net` no núcleo 0 e espera até 3 s o Wi-Fi iniciar) → liga o timer de 1 s.

Prova de tempo real: cada job mede o tempo de resposta contra o deadline
(`rt_monitor`); o relatório traz `rt t=...` e, após 600 s sem estouro nas
tarefas hard, `>>> RT PASS <<<`. A análise RTA (`rt_sched`, só nos testes)
prova que as tarefas do núcleo 1 cabem (incluindo carga de ISR de 5%).
Mudou `rt_tasks.c`? Atualize `docs/diagrama-tarefas.md` (o teste AC-021 confere).

## Camadas do código

| Pasta | Pode usar ESP-IDF/FreeRTOS? | Conteúdo |
|---|---|---|
| `src/hal/` | sim | `board_init` (console, UART2, LED), `pzem_modbus` (CRC, quadros), `pzem_link` (lê o PZEM), `acq_timer` (gptimer 1 s), `wifi_link`, `http_post` |
| `src/proc/` | **não (P-005)** | `energy` (integral da potência, dia, lacunas), `goal` (meta, projeção, limite de potência), `anomaly` (PRODIST, frequência, FP, salto, sensor), `processing` (junta tudo, snapshot, padrão do LED), `telemetry` (JSON, contadores, conferência da config) |
| `src/rt/` | **não (P-005)** | `rt_tasks` (tabela de tarefas), `rt_monitor` (deadline), `rt_sched` (RTA, só no PC) |
| `app/` | sim | `energytrack_main.c`, `selftest_main.c`: criam tarefas e ligam tudo |
| `include/` | — | `board_pins.h` (único lugar com GPIO, P-003), `board_resources.h`, `env_config.h`, `energy_config.h` |

API principal do processamento (C puro, tempo em µs por parâmetro):
`proc_default_config()` → `proc_init()` → `proc_on_pzem(p, t_us, ok, m)` a cada
amostra → `proc_snapshot()` → `proc_led_pattern()`.
`proc_default_config()` é o **único** lugar que lê os `CFG_*`.

## Configuração (de onde vêm os números)

- `include/energy_config.h`: padrões dos 18 limites (`CFG_*`), cada um com `#ifndef`. Unidades internas: tensão em dV, frequência em dHz, potência em dW, FP em centésimos, energia em mWh. As faixas do PRODIST derivam de `CFG_NOMINAL_VOLTAGE` (220 ou 127).
- `include/env_config.h`: inclui `et_env.h` (gerado do `.env`) se existir (`__has_include`); sem ele, `ET_WIFI_SSID`/`ET_WIFI_PASSWORD`/`ET_BACKEND_URL` = `""` (rede desligada).
- `config-gerada/` só entra no include path do componente do ESP-IDF; **os testes em C no PC não o veem** e usam os padrões.
- `sdkconfig.defaults` (versionado): 240 MHz, tick 1 kHz, console UART0 115200, Wi-Fi e lwIP no núcleo 0, Wi-Fi sem NVS, calibração do rádio sem gravar na flash, partição de app de 1,5 MB. `sdkconfig.<ambiente>` é gerado e fica fora do git.

## LED (GPIO2)

Aceso fixo = normal · pisca 1 Hz = PZEM sem resposta (ou sem leitura ainda) ·
pisca 5 Hz = anomalia, meta estourada ou limite de potência.

## Pinos (include/board_pins.h)

PZEM: UART2, TX GPIO17 → RX do PZEM, RX GPIO16 ← TX do PZEM, 9600 bps,
endereço Modbus 0xF8. Console: UART0 (GPIO1/3) 115200. LED: GPIO2.
Proibidos: GPIO6–11 (flash), GPIO1/3 (console), GPIO0/12 (boot). O teste
AC-019 confere as regras.

## Onde mexer

| Quero... | Arquivo(s) |
|---|---|
| mudar meta, limite, tensão, FP | `.env` (`ET_*`); padrão em `include/energy_config.h`; faixa/conversão em `tools/env_config.py` |
| novo limite configurável | `CFG_*` com `#ifndef` em `energy_config.h` + `Limite(...)` em `tools/env_config.py` + `.env.example` + uso em `proc_default_config()` |
| nova anomalia | `src/proc/anomaly.[ch]` (flag + nome) + `telemetry.c` (nome no JSON) + backend `schemas/telemetria.py` + `tools/backend-teste.mjs` |
| campo novo no JSON | `src/proc/telemetry.c` + `backend/energytrack_backend/schemas/telemetria.py` + `tools/backend-teste.mjs` (contrato compartilhado) |
| período/prioridade/deadline | `src/rt/rt_tasks.c` + `docs/diagrama-tarefas.md` |
| trocar um fio | só `include/board_pins.h` |

## Armadilhas conhecidas

- Mudar `src/CMakeLists.txt` ou o `sdkconfig` faz o PlatformIO refazer o ESP-IDF inteiro (~8 min por ambiente); mudar o `.env` recompila só 2 arquivos.
- O PZEM só responde com **220 V nos bornes de tensão**, mesmo com o lado TTL alimentado. Sem o transformador de corrente, I/P/energia ficam em 0.
- O PZEM com o lado TTL em 5 V manda 5 V no TX: o ESP32 não tolera (use 3,3 V ou conversor de nível).
- Rede precisa ser 2,4 GHz WPA2-Personal ou aberta (eduroam não funciona).
- No Windows o DevKit precisa do driver CP210x; `pio` pode não estar no PATH (`%USERPROFILE%\.platformio\penv\Scripts\pio.exe`).
- As provas de bancada AC-018 e AC-028 só passam com o log da placa real capturado (`tools/capturar-serial.ps1`).

# Arquitetura: da tomada ao app

## Fluxo ponta a ponta

```text
 rede elétrica 220/127 V
        │ (bornes de tensão + transformador de corrente)
 ┌──────▼───────┐ Modbus RTU 9600 bps, UART2 (GPIO17 TX / GPIO16 RX)
 │ PZEM-004T v3 │◄──────────────────────────────────────────┐
 └──────────────┘                                           │ 1 leitura/s
 ┌──────────────────────────── ESP32 DevKit ────────────────┴──────────────┐
 │ núcleo 1 (tempo real)                         núcleo 0 (sistema + rede)  │
 │  timer 1 s → pzem → fila → proc → snapshot ─┬─► status (LED GPIO2)       │
 │                                             ├─► report (console UART0)   │
 │                                             └─► net: a cada 5 s monta o  │
 │                                                 JSON e faz HTTP POST ────┼──┐
 └─────────────────────────────────────────────────────────────────────────┘  │ Wi-Fi 2,4 GHz
                                                                               │
 ┌──────────────── PC na mesma rede (uv ou Docker) ─────────────────────────┐  │
 │ backend FastAPI   POST /api/leituras ◄────────────────────────────────────┼──┘
 │   valida contrato → guarda no SQLite (hora de chegada UTC)               │
 │   GET /api/dispositivos[...]  ─────────────────────────────────────────► app (outro repo)
 └──────────────────────────────────────────────────────────────────────────┘
```

- A placa **não tem relógio de parede**: manda `uptime_s`, e o backend carimba `recebido_em` (UTC) ao receber.
- Falha de rede ou do backend **só é contada** na placa (linha `rede:` do console); o núcleo 1 nunca espera pela rede. O que não sai no ciclo se perde e aparece como buraco no `seq`.
- Envio: HTTP POST (não MQTT), a cada 5 s, com a fotografia mais recente (não cada leitura de 1 s).

## Configuração: um `.env` só (feature configuracao-env, 01/12/2026)

```text
.env (raiz, fora do git; modelo .env.example)
 ├─ placa:   pio run → tools/env_pio.py (extra_script "pre:") → tools/env_config.py
 │           valida, converte unidades → energytrack-fw-3.2/config-gerada/et_env.h (fora do git)
 │           → include/env_config.h → energy_config.h / energytrack_main.c
 ├─ backend: energytrack_backend/core/config.py (python-dotenv)
 ├─ backend de teste: tools/backend-teste.mjs (lê ET_PORTA)
 └─ Docker:  docker-compose.yml substitui ${ET_PORTA} etc. e passa ao container só o que o backend usa
```

| Variável | Quem lê | Padrão | Observação |
|---|---|---|---|
| `ET_WIFI_SSID`, `ET_WIFI_SENHA` | placa | vazio = sem rede | SSID ≤ 32 bytes; senha 8–63 ou vazia (rede aberta) |
| `ET_IP_DO_PC` | placa, backend, Docker | vazio = IP do PC que compila | a URL da placa vira `http://IP:PORTA/api/leituras` |
| `ET_PORTA` | placa, backend, backend de teste, Docker | 8080 | Docker mapeia `PORTA:PORTA` |
| `ET_BACKEND_URL` | placa, backend | vazio | vale no lugar de IP+porta (ex.: `https://`) |
| `ET_BANCO` | backend | `backend/dados/energytrack.db` | no Docker fica fixo em `/app/dados` (volume) |
| `ET_TENSAO_NOMINAL`, `ET_META_DIARIA_WH`, `ET_LIMITE_POTENCIA_W`, ... (18 limites) | placa | os de `include/energy_config.h` | unidades normais; lista e faixas em `tools/env_config.py` (`LIMITES`) |
| `ET_ENV_ARQUIVO` | todos | `.env` da raiz | aponta outro arquivo (testes) |
| `ET_EM_CONTAINER` | backend | — | posto pelo Dockerfile/compose; muda as mensagens de IP |

Regras:

- Ordem de precedência: **argumento** (`--porta`) > **variável de ambiente** > **`.env`** > **padrão**. Valor vazio = ausente.
- Na placa, os limites seguem **`.env` > perfil de demonstração (`ET_DEMO`) > padrão**.
- Valor inválido **para o build** da placa com `[.env] erro: <VARIÁVEL> ...`; a senha nunca é impressa.
- Por que header gerado e não `sdkconfig`: o PlatformIO só reconfigura o ESP-IDF quando o `sdkconfig` ou um `CMakeLists.txt` muda; os fontes são compilados pelo SCons, que recompila quem inclui o header quando ele muda. Mudar o `.env` recompila só `energytrack_main.c` e `processing.c`.
- Nova variável? Ela precisa entrar em `tools/env_config.py` (ou no backend) **e** no `.env.example`; o teste AC-039 confere os dois contra o código.

## Contrato do JSON (placa → backend)

`POST /api/leituras`, `Content-Type: application/json`. Resposta 2xx = recebido.

```json
{
  "device": "et-a4cf12345678",
  "seq": 121,
  "uptime_s": 602,
  "leitura": { "v": 221.3, "i": 1.234, "p": 271.9, "f": 60.0, "fp": 0.98, "energia_pzem_wh": 102 },
  "energia": { "dia": 1, "dia_wh": 45.312, "anterior_wh": 0.000, "total_wh": 45.312, "pmed_w": 271.5, "lacunas_recuperadas": 0 },
  "meta": { "estado": "OK", "uso_pct": 0, "projecao_wh": 6516.000, "alerta_potencia": false },
  "anomalias": [],
  "tensao_faixa": "adequada",
  "saltos": 0,
  "pzem": { "ok": 601, "falha": 0 }
}
```

| Campo | Regra |
|---|---|
| `device` | `et-` + MAC do Wi-Fi em hex |
| `seq` | +1 a cada ciclo de envio, com ou sem sucesso; volta a 1 quando a placa reinicia |
| `leitura` | `null` enquanto o PZEM nunca respondeu (não zeros) |
| `meta.estado` | `OK`, `PROJECAO_ACIMA`, `ATENCAO`, `ESTOURADA` |
| `anomalias` | lista de `SUBTENSAO`, `SOBRETENSAO`, `FREQUENCIA`, `FP_BAIXO`, `SALTO_POTENCIA`, `SENSOR_SEM_RESPOSTA` |
| `tensao_faixa` | `adequada`, `precaria`, `critica` (PRODIST) |

- O firmware calcula em inteiros (dV, mA, dW, mWh) e só converte ao montar o texto (`snprintf`, sem float, sem malloc, buffer de 768 B; se não couber, não envia).
- O backend valida com Pydantic **estrito** (campo extra proibido, sem converter texto em número); fora do contrato → `400 {"erro": "fora do contrato", "problemas": ["corpo.meta.estado ..."]}` e nada é gravado.
- Três implementações do mesmo contrato: `energytrack-fw-3.2/src/proc/telemetry.c`, `backend/energytrack_backend/schemas/telemetria.py`, `energytrack-fw-3.2/tools/backend-teste.mjs` (`problemasDoContrato()`). Os testes do backend usam JSON gerado pelo **próprio C da placa**, então divergência quebra teste.

## Decisões já tomadas (não reabrir sem o dono)

| Decisão | Data |
|---|---|
| Firmware migrou da Pico W para o ESP32 (branch `esp-32`; `pico-w` congelada; `main` desatualizada) | 05/11/2026 |
| LM35 e aquisição por ADC + DMA removidos; só o LED da placa (GPIO2) | 07/11/2026 |
| Telemetria por HTTP POST a cada 5 s; o backend segue o JSON da placa | 12/11/2026 |
| Backend FastAPI + SQLite + Alembic, só leitura atual + histórico (demos ≤ 1 h), sem autenticação | 25/11/2026 |
| Backend em camadas (P-006) | 25/11/2026 |
| `.env` único; menuconfig removido; IP vazio = IP do PC que compila; limites em unidades normais; Docker só para o backend | 01/12/2026 |

Fora de escopo hoje: MQTT/WebSocket, comandos do backend para a placa, SNTP/RTC, guardar envios quando a rede cai, autenticação, configurar Wi-Fi sem recompilar, firmware no Docker.

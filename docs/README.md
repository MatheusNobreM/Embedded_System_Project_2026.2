# docs/ — contexto do EnergyTrack para quem chega agora (pessoa ou LLM)

Esta pasta resume o projeto inteiro em poucos arquivos, para uma LLM (ou
alguém novo) entender o firmware e o backend **sem ler o código todo**. Cada
arquivo diz o que existe, onde fica, por que é assim e o que não pode quebrar.
Os detalhes de uso continuam nos READMEs de cada parte.

## Ordem de leitura

| # | Arquivo | Quando ler |
|---|---|---|
| 1 | este README | sempre: mapa, regras e comandos |
| 2 | [arquitetura.md](arquitetura.md) | sempre: fluxo ponta a ponta, contrato do JSON, configuração pelo `.env` |
| 3 | [firmware.md](firmware.md) | mexer em `energytrack-fw-3.2/` (ESP32, FreeRTOS, C) |
| 4 | [backend.md](backend.md) | mexer em `backend/` (FastAPI, SQLite) ou fazer o app |
| 5 | [testes-e-spec.md](testes-e-spec.md) | escrever ou rodar testes; entender os códigos AC-xxx |

## O projeto em 5 linhas

- **O que é:** medidor de consumo de energia (trabalho de faculdade, Sistemas Embarcados 2026.2).
- **Placa:** ESP32 DevKit (WROOM-32) + sensor PZEM-004T v3 (Modbus na UART2). Mede a cada 1 s, processa na placa (energia, meta diária, anomalias) e manda um JSON por HTTP POST a cada 5 s pelo Wi-Fi.
- **Backend:** FastAPI + SQLite no PC da mesma rede. Guarda cada leitura e serve a API para o app.
- **App:** fica em **outro repositório**; só consome a API (`http://<ET_IP_DO_PC>:<ET_PORTA>`).
- **Configuração:** um único `.env` na raiz (modelo `.env.example`), lido pela placa (no build), pelo backend e pelo Docker.

## Mapa do repositório

```text
.
├── .env.example            modelo da configuração única (copiar para .env, fora do git)
├── docker-compose.yml      sobe o backend no Docker com o .env da raiz
├── README.md               do clone ao sistema rodando (para a equipe)
├── docs/                   ESTA pasta: contexto condensado
├── backend/                FastAPI + SQLite + Alembic (Python 3.12, uv)
│   ├── energytrack_backend/  código em camadas: api → services → repositories → models/db
│   ├── alembic/            migrações (o banco só nasce delas)
│   ├── tests/              pytest + pontes node:test para o onp-spec
│   └── Dockerfile
├── energytrack-fw-3.2/     firmware ESP-IDF 6.1 compilado pelo PlatformIO
│   ├── app/                energytrack_main.c (WPS 3.1) e selftest_main.c (WPS 3.2)
│   ├── src/hal/            hardware: UART, LED, timer, PZEM, Wi-Fi, HTTP (usa ESP-IDF)
│   ├── src/proc/           contas em C puro: energia, meta, anomalias, JSON
│   ├── src/rt/             tempo real em C puro: tabela de tarefas, monitor, análise RTA
│   ├── include/            pinos, recursos, env_config.h, energy_config.h (padrões)
│   ├── tools/              env_config.py/env_pio.py (.env → header), backend-teste.mjs, captura serial
│   ├── test/               host/ (C no PC, TAP), spec/ (node:test), bench/ (logs da bancada)
│   └── docs/               guia-do-codigo.md (tudo em detalhe), como-funciona.md, diagrama-tarefas.md
├── .spec/                  especificações do onp-spec — SÓ NO DISCO DO DONO (fora do git)
└── .claude/                skill do onp-spec (motor em .claude/skills/onp-spec-driven) — fora do git
```

> `.spec/` e `.claude/` estão no `.gitignore`: num clone da equipe elas **não
> existem**. Os códigos AC-xxx nos títulos dos testes continuam valendo como
> rastreio (veja [testes-e-spec.md](testes-e-spec.md)).

## Regras que não podem quebrar

Vêm da constituição do projeto (`.spec/constituicao.md`, princípios P-xxx) e
das decisões do dono. Testes e o `audit` do onp-spec conferem a maioria.

1. **P-003 — GPIO só no mapa de pinos.** Nenhum número de GPIO literal em `app/` ou `src/`; tudo vem de `include/board_pins.h`.
2. **P-004 — sem espera ocupada em tarefa.** Nada de `esp_rom_delay_us`, `ets_delay_us`, `usleep`; só bloqueios do FreeRTOS (`vTaskDelay`, filas, notificações).
3. **P-005 — `src/proc/` e `src/rt/` são C puro.** Não incluem ESP-IDF, FreeRTOS nem `sdkconfig`; recebem tempo e amostras por parâmetro e rodam igual no PC (testes) e na placa.
4. **P-006 — backend em camadas.** Rotas não tocam em banco nem repositórios; serviços não importam FastAPI nem SQLAlchemy; repositórios não conhecem HTTP.
5. **P-002 — segredos fora do código.** Wi-Fi e senha só no `.env` (fora do git). Nunca `CONFIG_ET_*`/menuconfig (foi removido em 01/12/2026).
6. **Rede só no núcleo 0, nada grava na flash.** Aquisição e processamento ficam no núcleo 1 com a prova de tempo real; o Wi-Fi não usa NVS.
7. **Contrato do JSON é compartilhado** por firmware (`src/proc/telemetry.c`), backend (`schemas/telemetria.py`) e backend de teste (`tools/backend-teste.mjs`). Mudou um, mude os três.
8. **O banco só muda por migração do Alembic** (nunca `create_all`).
9. **Teste pulado não é prova.** Nunca enfraquecer ou apagar teste para passar.
10. **Idioma:** código, comentários, mensagens e documentos em português (nomes do C seguem o padrão em inglês já usado, ex.: `proc_on_pzem`). Mensagens impressas pelo build do firmware ficam em ASCII.

## Comandos essenciais

```bash
# configuração (uma vez)
cp .env.example .env                                  # e preencher

# backend
cd backend && uv run energytrack-backend              # porta = ET_PORTA do .env
docker compose up --build                             # alternativa, na raiz

# firmware (dentro de energytrack-fw-3.2/)
pio run -e energytrack_fw -t upload -t monitor        # firmware principal
pio run -e energytrack_selftest -t upload -t monitor  # self-test do WPS 3.2
pio run -e energytrack_demo -t upload -t monitor      # limites de demonstração (lâmpadas)

# testes (na raiz)
node --test "energytrack-fw-3.2/test/spec/*.spec.test.mjs" "backend/tests/*.spec.test.mjs"
cd backend && uv run pytest
```

## Glossário

| Termo | Significado |
|---|---|
| WPS 3.1 / 3.2 | entregas da disciplina: 3.1 = tarefas de tempo real + processamento; 3.2 = self-test |
| PZEM | sensor PZEM-004T v3: V, A, W, Hz, FP e contador de energia, por Modbus RTU a 9600 bps |
| fotografia (snapshot) | `proc_snapshot_t`: o estado do processamento publicado pelo `proc` para as outras tarefas |
| PRODIST | norma da ANEEL que define as faixas de tensão adequada/precária/crítica |
| RTA | análise de tempo de resposta (prova que as tarefas cabem no prazo) |
| `seq` | contador de envios da placa; buraco = envio perdido |
| onp-spec | ferramenta de especificação auditada: história (US) → critério de aceite (AC) → tarefa (T) → teste `@spec:AC-xxx` |
| bancada | prova com a placa real e a rede elétrica (AC-018, AC-028): log serial capturado em `test/bench/` |

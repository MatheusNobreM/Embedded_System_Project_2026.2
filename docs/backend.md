# Backend (backend/) — contexto rápido

FastAPI + SQLAlchemy 2 + Alembic + SQLite, Python 3.12, gerenciado pelo **uv**
(`pyproject.toml` + `uv.lock`). Recebe as leituras da placa e serve a API do
app. Pensado para demonstrações de até 1 h na rede local; **sem autenticação**,
CORS liberado para qualquer origem. Uso detalhado: `backend/README.md`.

## Como sobe

- `uv run energytrack-backend` (dentro de `backend/`) → `energytrack_backend/__main__.py:main`: lê o `.env`, resolve porta e banco, aplica as migrações, imprime a configuração e a URL da placa e roda o uvicorn em `0.0.0.0`.
- `docker compose up --build` (na raiz) → `backend/Dockerfile` (python:3.12-slim + uv 0.11.28, `uv sync --frozen --no-dev`, usuário sem root, banco no volume `dados` em `/app/dados`).
- `app.py:criar_app(url_banco)` monta tudo: migrações (`db/migracoes.py`), engine, sessões, CORS, tratadores de erro e rotas. Os testes usam `criar_app` direto com um SQLite temporário.

## Camadas (P-006, conferido pelo audit e por `tests/test_servicos.py`)

```text
api/routes   HTTP: recebe, chama o serviço, devolve o schema        (FastAPI)
api/deps     monta sessão → repositório → serviço (Depends)
api/erros    erro do domínio → 400 / 404 / 422
services     regras: receber leitura, envios perdidos, consultas     (sem FastAPI, sem SQLAlchemy)
repositories consultas no banco; devolvem dataclasses do domínio     (SQLAlchemy)
models / db  tabela ORM, sessão, migrações
schemas      DTOs Pydantic: entrada (JSON da placa) e saídas (app)
core         config (.env), relógio UTC (Protocol Relogio), erros do domínio
```

Dependências só descem. Serviços recebem `RepositorioDeLeituras` (Protocol em
`repositories/base.py`) e um `Relogio`, então são testados com repositório em
memória e relógio fixo.

## Arquivos-chave

| Arquivo | Papel |
|---|---|
| `core/config.py` | `.env`: `carregar_env()`, `porta()`, `caminho_do_banco()`, `url_da_placa()` (mesma regra do build do firmware, com avisos de porta/IP) |
| `api/routes/leituras.py` | `POST /api/leituras` |
| `api/routes/dispositivos.py` | `GET /api/dispositivos`, `/{device}/ultima`, `/{device}/leituras` |
| `api/routes/sistema.py` | `GET /` (resumo) |
| `api/deps.py` | injeção de dependências; `limitar_corpo` (corpo > 16 KiB = 400) |
| `services/telemetria.py` | `ServicoDeTelemetria.receber()`: guarda com a hora de chegada, detecta envios perdidos e reinício pelo `seq`, escreve a linha do console |
| `services/consultas.py` | `ServicoDeConsultas`: placas, última leitura, histórico (limite e período) |
| `repositories/leituras_sql.py` | implementação SQLAlchemy do Protocol |
| `schemas/telemetria.py` | `LeituraDaPlaca`: o contrato em Pydantic estrito |
| `models/leitura.py` | tabela `leituras`: `id`, `device`, `seq`, `uptime_s`, `recebido_em` (UTC), `dados` (JSON inteiro); índice por placa e hora |
| `alembic/versions/0001_leituras.py` | única migração até agora |

## API

| Rota | Resposta |
|---|---|
| `POST /api/leituras` | `201 {"ok": true, "seq": N}`; fora do contrato `400 {"erro": "fora do contrato", "problemas": [...]}` (não grava) |
| `GET /api/dispositivos` | `[{"device", "leituras", "primeira_em", "ultima_em"}]` |
| `GET /api/dispositivos/{device}/ultima` | `{"recebido_em", "dados"}`; placa sem dados → `404 {"erro": ...}` |
| `GET /api/dispositivos/{device}/leituras?desde=&ate=&limite=` | lista cronológica de `{"recebido_em", "dados"}`; `limite` 1..5000 (padrão 720 = 1 h); passando do limite ficam as mais recentes |
| `GET /` | `{"servico", "versao", "versao_banco", "leituras", "rota_da_placa", "docs"}` |
| `GET /docs`, `/openapi.json` | Swagger |

- Horas sempre em **UTC ISO 8601 com `Z`**; `desde`/`ate` sem fuso = UTC. O app converte para o fuso local.
- `dados` é o JSON da placa exatamente como chegou (contrato em [arquitetura.md](arquitetura.md#contrato-do-json-placa--backend)).
- O retrato das rotas fica em `tests/openapi_rotas.json`; `test_contrato_api.py` falha se a API mudar sem querer.

## Para quem faz o app (outro repositório)

- Base: `http://<ET_IP_DO_PC>:<ET_PORTA>` (mesma rede; Windows precisa liberar Python/Docker no firewall).
- Tela "agora": `GET /api/dispositivos` → escolher `device` → polling de `/ultima` a cada 5 s (a placa envia a cada 5 s).
- Gráfico: `/leituras?desde=<agora-10min em UTC>`.
- Valores úteis em `dados`: `leitura.p` (W), `energia.dia_wh`, `meta.estado`/`meta.uso_pct`, `anomalias`, `tensao_faixa`. `leitura` pode ser `null` (sensor sem resposta).

## Onde mexer

| Quero... | Mexa em |
|---|---|
| rota nova | `schemas/` (DTO) → `services/` (regra) → `api/routes/` (rota); consulta nova: `repositories/base.py` + `leituras_sql.py`; atualizar `tests/openapi_rotas.json` |
| coluna ou tabela | `models/` + `uv run alembic revision --autogenerate -m "..."` (nunca `create_all`) |
| contrato da placa | `schemas/telemetria.py` + firmware `src/proc/telemetry.c` + `tools/backend-teste.mjs` |
| erro com código HTTP próprio | `core/erros.py` + `api/erros.py` |
| configuração nova | `core/config.py` + `.env.example` (+ `docker-compose.yml` se o container precisar) |

## Testes

`uv run pytest` dentro de `backend/`. O `conftest.py` **isola os testes do
`.env` e das variáveis `ET_*` de quem roda** (aponta `ET_ENV_ARQUIVO` para um
arquivo inexistente). Cada teste marcado com `@pytest.mark.ac("AC-xxx")`; a
ponte `tests/backend-api.spec.test.mjs` roda o pytest com os JSON gerados pelo
teste em C da placa e vira um teste `node:test` por critério de aceite.
`tests/docker.spec.test.mjs` sobe o compose de verdade (precisa do Docker).

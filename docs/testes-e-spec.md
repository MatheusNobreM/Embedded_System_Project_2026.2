# Testes e especificação (onp-spec)

## Como o projeto prova que funciona

O projeto usa o **onp-spec**: cada história de usuário (US-xxx) tem critérios
de aceite (AC-xxx), e cada critério tem um teste `node:test` com
`@spec:AC-xxx` no título. O motor roda os testes (`verify`) e audita spec ×
código × testes (`audit --ci`, exit 0 = alinhado).

- As especificações ficam em `.spec/features/<feature>/spec.md` e `tasks.md`, e o motor em `.claude/skills/onp-spec-driven/scripts/onp-spec.mjs`. **As duas pastas estão fora do git**: só existem no PC do dono. Num clone, os títulos `@spec:AC-xxx` dos testes e esta página são o rastreio disponível.
- Comando que o motor roda (de `onpspec.config.json`):

  ```bash
  node --test --test-reporter=tap "energytrack-fw-3.2/test/spec/*.spec.test.mjs" "backend/tests/*.spec.test.mjs"
  ```

- Ferramentas exigidas: `node` ≥ 20, `gcc` (testes em C no PC), `uv` (pytest do backend), Python 3 (gerador do `.env`; usa o do PlatformIO se houver), PlatformIO (AC-020) e Docker rodando (AC-044).
- **Teste pulado não é prova**: sem a ferramenta, o teste falha dizendo o que instalar.

## Pontes

| Ponte | O que faz |
|---|---|
| `energytrack-fw-3.2/test/spec/lib/host.mjs` | compila `test/host/*.c` com gcc (`-Wall -Wextra -Werror`), roda o binário (saída TAP) e exige os casos marcados com o AC |
| `energytrack-fw-3.2/test/spec/lib/env.mjs` | roda `tools/env_config.py` com um `.env` de teste e compila a configuração resultante com o `processing.c` real |
| `backend/tests/backend-api.spec.test.mjs` | roda o pytest uma vez (com JSON gerado pelo C da placa) e vira um teste por AC (`@pytest.mark.ac`) |

## Mapa critério → arquivo de teste

| Feature | ACs | Teste |
|---|---|---|
| aquisicao-processamento (WPS 3.1/3.2) | AC-001 (leitura com falha), AC-015 (LED) | `test/spec/processamento.spec.test.mjs` |
| | AC-002 (sensor sem resposta), AC-011..014 (tensão, frequência, FP, salto) | `test/spec/anomalias.spec.test.mjs` |
| | AC-005..007 (energia, lacunas, dia) | `test/spec/energia.spec.test.mjs` |
| | AC-008..010 (meta, projeção, limite) | `test/spec/metas.spec.test.mjs` |
| | AC-016, 017 (deadline, RTA) | `test/spec/tempo-real.spec.test.mjs` |
| | AC-018 (bancada 10 min), AC-021 (diagrama) | `test/spec/entregaveis.spec.test.mjs` |
| | AC-019 (pinos) | `test/spec/base-esp32.spec.test.mjs` |
| | AC-020 (compila sem avisos) | `test/spec/firmware.spec.test.mjs` |
| telemetria-wifi | AC-022..024 (JSON, `leitura` nula, contadores) e parte do AC-027 | `test/spec/telemetria.spec.test.mjs` |
| | AC-025 (backend de teste) | `test/spec/backend-teste.spec.test.mjs` |
| | AC-026, 027 (núcleo 0, sem flash, credenciais fora do git) | `test/spec/rede.spec.test.mjs` |
| | AC-028 (bancada com rede) | `test/spec/bancada-rede.spec.test.mjs` |
| backend-api | AC-029..035 | `backend/tests/test_receber.py`, `test_consultar.py`, `test_execucao.py` via ponte |
| backend-camadas | AC-036..038 | `backend/tests/test_servicos.py`, `test_contrato_api.py` via ponte |
| configuracao-env | AC-039, 043 (modelo e docs) | `test/spec/documentacao-env.spec.test.mjs` |
| | AC-040, 041 (placa lê o `.env`) | `test/spec/configuracao-env.spec.test.mjs` |
| | AC-042 (backend e backend de teste leem o `.env`) | `backend/tests/test_config_env.py` + `backend-api.spec.test.mjs` |
| | AC-044 (Docker) | `backend/tests/docker.spec.test.mjs` |

(AC-003 e AC-004 eram do sensor de temperatura LM35, removido em 07/11/2026.)

## Estado conhecido (01/12/2026)

- **AC-018 e AC-028 falham de propósito** até a prova de bancada ser capturada com a placa real (`test/bench/LEIAME.md`). Por isso o `audit --ci` geral ainda não sai 0. Não é regressão.
- AC-020 compila os ambientes `energytrack_fw` e `energytrack_selftest` com o `.env` de quem roda: um `.env` inválido faz esse teste falhar (é o comportamento esperado do build). Use `ET_ENV_ARQUIVO=<outro .env>` para rodar com outro arquivo.

## Convenções para mudanças

- 1 tarefa = 1 commit, mensagem `T-xxx <feature>: <o que mudou>` (sem linha de coautoria).
- Todo critério novo ganha teste com `@spec:AC-xxx` no título; teste assere o comportamento da especificação, não o formato do código.
- Nunca enfraquecer, pular ou apagar teste para passar.

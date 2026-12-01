// Ferramentas dos testes da configuração pelo .env (feature configuracao-env).
//
// - gerarHeader(): roda tools/env_config.py (o mesmo código que o build do
//   PlatformIO chama em tools/env_pio.py) com um .env temporário;
// - configDaPlaca(): compila com gcc um programa pequeno que inclui o header
//   gerado do mesmo jeito que o firmware (include/energy_config.h ->
//   env_config.h -> et_env.h), chama proc_default_config() e
//   telemetry_check_config() e imprime o resultado em JSON.

import { spawnSync } from 'node:child_process';
import { existsSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { FW_DIR } from './host.mjs';

let python;

/** Um Python 3 que funcione: ET_PYTHON, o do PlatformIO ou o do sistema. */
export function acharPython() {
  if (python !== undefined) return python;
  const pio = path.join(os.homedir(), '.platformio', 'penv', process.platform === 'win32' ? 'Scripts/python.exe' : 'bin/python');
  const candidatos = [process.env.ET_PYTHON, existsSync(pio) ? pio : null, 'python3', 'python', 'py'].filter(Boolean);
  python = candidatos.find((c) => {
    const r = spawnSync(c, ['-c', 'import sys; assert sys.version_info >= (3, 9)'], { encoding: 'utf-8' });
    return !r.error && r.status === 0;
  }) ?? null;
  return python;
}

/**
 * Gera o header a partir do texto de um .env (null = sem .env).
 * Devolve { status, header, mensagens }. As variáveis ET_* do ambiente de
 * quem roda o teste são ignoradas, a não ser as passadas em `ambiente`.
 */
export function gerarHeader(textoEnv, { ipDetectado, ambiente } = {}) {
  const py = acharPython();
  if (!py) throw new Error('nenhum Python 3 encontrado (instale o Python ou o PlatformIO, ou defina ET_PYTHON)');
  const dir = mkdtempSync(path.join(os.tmpdir(), 'et-env-'));
  try {
    const arquivo = path.join(dir, '.env');
    if (textoEnv !== null) writeFileSync(arquivo, textoEnv, 'utf-8');
    const args = ['tools/env_config.py', '--env', arquivo];
    if (ipDetectado) args.push('--ip-detectado', ipDetectado);
    if (!ambiente) args.push('--sem-ambiente');
    const limpo = Object.fromEntries(Object.entries(process.env).filter(([k]) => !k.startsWith('ET_')));
    const r = spawnSync(py, args, {
      cwd: FW_DIR,
      encoding: 'utf-8',
      env: { ...limpo, ...(ambiente || {}), PYTHONIOENCODING: 'utf-8' },
    });
    if (r.error) throw r.error;
    return { status: r.status, header: r.stdout, mensagens: r.stderr };
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

const PROGRAMA = String.raw`
#include <stdio.h>
#include <string.h>
#include "energy_config.h"
#include "processing.h"
#include "telemetry.h"

static void hex(const char *nome, const char *s) {
    printf("\"%s\":\"", nome);
    for (size_t i = 0; i < strlen(s); i++) printf("%02x", (unsigned char)s[i]);
    printf("\",");
}

int main(void) {
    proc_config_t c;
    proc_default_config(&c);
    printf("{");
    hex("ssid", ET_WIFI_SSID);
    hex("senha", ET_WIFI_PASSWORD);
    hex("url", ET_BACKEND_URL);
    printf("\"rede\":\"%s\",", telemetry_cfg_reason(telemetry_check_config(ET_WIFI_SSID, ET_WIFI_PASSWORD, ET_BACKEND_URL)));
    printf("\"tensao_nominal\":%d,", (int)CFG_NOMINAL_VOLTAGE);
    printf("\"v_adequada_min_dv\":%u,\"v_adequada_max_dv\":%u,", (unsigned)c.anomaly.v_adequate_min_dv, (unsigned)c.anomaly.v_adequate_max_dv);
    printf("\"v_precaria_min_dv\":%u,\"v_precaria_max_dv\":%u,", (unsigned)c.anomaly.v_precarious_min_dv, (unsigned)c.anomaly.v_precarious_max_dv);
    printf("\"f_min_dhz\":%u,\"f_max_dhz\":%u,", (unsigned)c.anomaly.f_min_dhz, (unsigned)c.anomaly.f_max_dhz);
    printf("\"fp_min_centi\":%u,\"fp_potencia_min_dw\":%lu,", (unsigned)c.anomaly.pf_min_centi, (unsigned long)c.anomaly.pf_min_power_dw);
    printf("\"alerta_leituras\":%u,\"sensor_falhas\":%u,", (unsigned)c.anomaly.persist, (unsigned)c.anomaly.sensor_fail_limit);
    printf("\"salto_base\":%u,\"salto_k\":%u,\"salto_min_dw\":%lu,", (unsigned)c.anomaly.spike_warmup, (unsigned)c.anomaly.spike_k, (unsigned long)c.anomaly.spike_min_step_dw);
    printf("\"dia_us\":%llu,\"lacuna_us\":%lu,", (unsigned long long)c.energy.day_length_us, (unsigned long)c.energy.max_gap_us);
    printf("\"meta_mwh\":%lu,\"meta_atencao_pct\":%lu,\"projecao_us\":%llu,", (unsigned long)c.goal.daily_goal_mwh, (unsigned long)c.goal.warn_pct, (unsigned long long)c.goal.min_elapsed_us);
    printf("\"limite_dw\":%lu,\"limite_us\":%lu,\"limite_libera_pct\":%lu}\n", (unsigned long)c.goal.power_limit_dw, (unsigned long)c.goal.power_hold_us, (unsigned long)c.goal.power_clear_pct);
    return 0;
}
`;

const FONTES_PROC = ['src/proc/processing.c', 'src/proc/energy.c', 'src/proc/goal.c', 'src/proc/anomaly.c', 'src/proc/telemetry.c'];

/**
 * Compila o firmware de configuração com o header dado (null = sem header,
 * como nos testes em C) e devolve { ok, erro, cfg }. demo=true compila como
 * o ambiente energytrack_demo (-DET_DEMO=1).
 */
export function configDaPlaca(header, { demo = false } = {}) {
  const dir = mkdtempSync(path.join(os.tmpdir(), 'et-cfg-'));
  try {
    const fonte = path.join(dir, 'cfg.c');
    writeFileSync(fonte, PROGRAMA, 'utf-8');
    const inc = [];
    if (header !== null) {
      writeFileSync(path.join(dir, 'et_env.h'), header, 'utf-8');
      inc.push(`-I${dir}`);
    }
    const exe = path.join(dir, process.platform === 'win32' ? 'cfg.exe' : 'cfg');
    const build = spawnSync('gcc', [
      '-std=c11', '-Wall', '-Wextra', '-Werror', '-O1', '-Iinclude', '-Isrc/hal', '-Isrc/proc', '-Isrc/rt', ...inc,
      ...(demo ? ['-DET_DEMO=1'] : []), fonte, ...FONTES_PROC, '-o', exe,
    ], { cwd: FW_DIR, encoding: 'utf-8' });
    if (build.error || build.status !== 0) {
      return { ok: false, erro: build.error ? String(build.error) : `${build.stdout}${build.stderr}`, cfg: null };
    }
    const run = spawnSync(exe, [], { encoding: 'utf-8' });
    return { ok: run.status === 0, erro: run.stderr, cfg: JSON.parse(run.stdout) };
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

/** Texto em hexadecimal (UTF-8), como o programa imprime as strings. */
export const hex = (texto) => Buffer.from(texto, 'utf-8').toString('hex');

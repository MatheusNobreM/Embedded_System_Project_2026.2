// Configuração da placa pelo .env (feature configuracao-env, US-014).
//
// O build do PlatformIO roda tools/env_pio.py, que chama tools/env_config.py
// para transformar o .env no header config-gerada/et_env.h. Aqui o mesmo
// tools/env_config.py roda com .env de teste, e o header que sai é compilado
// do jeito do firmware (energy_config.h -> env_config.h -> et_env.h) para ver
// o que a placa realmente usaria: Wi-Fi, URL e a proc_config_t.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import path from 'node:path';
import { FW_DIR } from './lib/host.mjs';
import { configDaPlaca, gerarHeader, hex } from './lib/env.mjs';

const read = (rel) => readFileSync(path.join(FW_DIR, rel), 'utf-8');

/** Gera o header (precisa dar certo) e compila a configuração da placa com ele. */
function placa(textoEnv, opcoes = {}) {
  const g = gerarHeader(textoEnv, opcoes);
  assert.equal(g.status, 0, `tools/env_config.py recusou o .env:\n${g.mensagens}`);
  const c = configDaPlaca(g.header, opcoes);
  assert.ok(c.ok, `a configuração gerada não compila:\n${c.erro}\n\nheader:\n${g.header}`);
  return { ...g, cfg: c.cfg };
}

/** O .env precisa ser recusado com uma mensagem que cita a variável. */
function recusado(textoEnv, variavel, ...trechos) {
  const g = gerarHeader(textoEnv);
  assert.notEqual(g.status, 0, `o .env deveria ser recusado (${variavel}):\n${textoEnv}`);
  assert.match(g.mensagens, new RegExp(variavel), `a mensagem precisa citar ${variavel}:\n${g.mensagens}`);
  for (const t of trechos) assert.ok(g.mensagens.includes(t), `a mensagem precisa dizer "${t}":\n${g.mensagens}`);
  return g;
}

test('@spec:AC-040 — o build da placa lê o Wi-Fi e o endereço do backend do .env', () => {
  // Aspas, barra, # dentro de aspas e acentos chegam intactos à placa.
  const ssid = 'Rede "Casa" \\ Ção';
  const segredo = 's3nh@ #1234';
  const env = [
    '# rede de 2,4 GHz',
    'ET_WIFI_SSID="Rede \\"Casa\\" \\\\ Ção"',
    `ET_WIFI_SENHA='${segredo}'`,
    'ET_IP_DO_PC=192.168.0.10',
    'ET_PORTA=9000   # a mesma do backend',
  ].join('\n');
  const { cfg, mensagens } = placa(env);
  assert.equal(cfg.ssid, hex(ssid), 'SSID diferente do .env');
  assert.equal(cfg.senha, hex(segredo), 'senha diferente do .env');
  assert.equal(cfg.url, hex('http://192.168.0.10:9000/api/leituras'));
  assert.equal(cfg.rede, 'configurada');
  assert.ok(!mensagens.includes(segredo), 'a senha não pode aparecer na saída do build');

  // ET_BACKEND_URL vale no lugar de IP e porta.
  const https = placa('ET_WIFI_SSID=casa\nET_WIFI_SENHA=segredo123\nET_IP_DO_PC=10.0.0.1\nET_BACKEND_URL=https://api.exemplo.com/leituras\n');
  assert.equal(https.cfg.url, hex('https://api.exemplo.com/leituras'));

  // IP vazio: usa o do PC que compila e diz qual foi. Porta vazia: 8080.
  const auto = placa('ET_WIFI_SSID=casa\nET_WIFI_SENHA=\nET_IP_DO_PC=\n', { ipDetectado: '172.20.10.14' });
  assert.equal(auto.cfg.url, hex('http://172.20.10.14:8080/api/leituras'));
  assert.match(auto.mensagens, /172\.20\.10\.14/, 'o build precisa dizer qual IP usou');
  assert.equal(auto.cfg.rede, 'configurada', 'rede aberta (senha vazia) é aceita');

  // Variável de ambiente de verdade vale sobre o .env (como no backend e no docker compose).
  const amb = placa('ET_WIFI_SSID=casa\nET_IP_DO_PC=10.0.0.1\nET_PORTA=9000\n', { ambiente: { ET_PORTA: '9100' } });
  assert.equal(amb.cfg.url, hex('http://10.0.0.1:9100/api/leituras'));

  // Sem .env, ou com SSID vazio: rede desligada, como antes.
  for (const [nome, env2] of [['sem .env', null], ['SSID vazio', 'ET_WIFI_SSID=\nET_IP_DO_PC=10.0.0.1\n']]) {
    const off = placa(env2, { ipDetectado: '10.9.9.9' });
    assert.equal(off.cfg.ssid, '', `${nome}: SSID precisa sair vazio`);
    assert.equal(off.cfg.rede, 'sem SSID', `${nome}: a placa precisa rodar sem rede`);
  }
  // E sem o header (testes em C no PC, build sem PlatformIO), o mesmo.
  const semHeader = configDaPlaca(null);
  assert.ok(semHeader.ok, semHeader.erro);
  assert.equal(semHeader.cfg.rede, 'sem SSID');

  // Valor inválido para o build citando a variável, sem mostrar a senha.
  recusado(`ET_WIFI_SSID=${'x'.repeat(33)}\n`, 'ET_WIFI_SSID', '32');
  const curta = recusado('ET_WIFI_SSID=casa\nET_WIFI_SENHA=abc1234\nET_IP_DO_PC=10.0.0.1\n', 'ET_WIFI_SENHA', '8 a 63');
  assert.ok(!curta.mensagens.includes('abc1234'), 'a senha não pode aparecer na mensagem de erro');
  recusado(`ET_WIFI_SSID=casa\nET_WIFI_SENHA=${'s'.repeat(64)}\nET_IP_DO_PC=10.0.0.1\n`, 'ET_WIFI_SENHA');
  recusado('ET_WIFI_SSID=casa\nET_BACKEND_URL=ftp://10.0.0.1/api\n', 'ET_BACKEND_URL', 'http://');
  recusado('ET_WIFI_SSID=casa\nET_IP_DO_PC=http://10.0.0.1:8080\n', 'ET_IP_DO_PC');
  recusado('ET_WIFI_SSID=casa\nET_IP_DO_PC=10.0.0.1\nET_PORTA=70000\n', 'ET_PORTA', '65535');
  recusado('ET_WIFI_SSID=casa\nET_WIFI_SENHA="sem fechar\n', 'ET_WIFI_SENHA', 'aspas');

  // O build do PlatformIO usa este gerador, e a placa usa o que ele gera.
  assert.match(read('platformio.ini'), /^\[env\][^[]*^extra_scripts\s*=\s*pre:tools\/env_pio\.py\s*$/m,
    'o platformio.ini precisa rodar tools/env_pio.py antes do build em todos os ambientes');
  const pio = read('tools/env_pio.py');
  assert.match(pio, /env_config\.gerar\(/, 'tools/env_pio.py precisa usar tools/env_config.py');
  assert.match(pio, /config-gerada.*et_env\.h/, 'tools/env_pio.py precisa gravar config-gerada/et_env.h');
  assert.match(pio, /env\.Exit\(1\)/, 'valor inválido no .env precisa parar o build');
  assert.match(read('src/CMakeLists.txt'), /target_include_directories\(\$\{COMPONENT_LIB\} PRIVATE \$\{ET_ENV_DIR\}\)/,
    'só o componente do firmware vê a pasta do header gerado');
  assert.match(read('include/env_config.h'), /__has_include\("et_env\.h"\)/);
});

test('@spec:AC-041 — os limites do medidor vêm do .env, em unidades normais', () => {
  const padrao = configDaPlaca(null);
  assert.ok(padrao.ok, padrao.erro);
  const p = padrao.cfg;
  // Os padrões de energy_config.h (os de hoje).
  assert.deepEqual(
    [p.tensao_nominal, p.meta_mwh, p.limite_dw, p.fp_min_centi, p.dia_us],
    [220, 5000000, 30000, 92, 86400000000],
  );

  // Exemplo do critério: meta, limite, FP (com vírgula) e rede de 127 V.
  const { cfg } = placa('ET_META_DIARIA_WH=7000\nET_LIMITE_POTENCIA_W=1500\nET_FP_MIN=0,85\nET_TENSAO_NOMINAL=127\n');
  assert.equal(cfg.meta_mwh, 7000000);
  assert.equal(cfg.limite_dw, 15000);
  assert.equal(cfg.fp_min_centi, 85);
  assert.equal(cfg.tensao_nominal, 127);
  assert.deepEqual([cfg.v_adequada_min_dv, cfg.v_adequada_max_dv, cfg.v_precaria_min_dv, cfg.v_precaria_max_dv],
    [1170, 1330, 1100, 1350], 'faixas do PRODIST para 127 V');

  // Todo limite do .env chega à proc_config_t, convertido.
  const todos = placa([
    'ET_FREQ_MIN_HZ=59.0', 'ET_FREQ_MAX_HZ=61.2', 'ET_FP_POTENCIA_MIN_W=50.5', 'ET_ALERTA_LEITURAS=4',
    'ET_SENSOR_FALHAS=7', 'ET_SALTO_BASE_LEITURAS=20', 'ET_SALTO_K=3', 'ET_SALTO_MIN_W=800',
    'ET_DIA_S=7200', 'ET_LACUNA_MAX_S=5', 'ET_META_DIARIA_WH=12.345', 'ET_META_ATENCAO_PCT=70',
    'ET_PROJECAO_APOS_S=120', 'ET_LIMITE_POTENCIA_S=8', 'ET_LIMITE_LIBERA_PCT=90',
  ].join('\n')).cfg;
  assert.deepEqual(
    {
      f: [todos.f_min_dhz, todos.f_max_dhz], fpw: todos.fp_potencia_min_dw, alerta: todos.alerta_leituras,
      sensor: todos.sensor_falhas, salto: [todos.salto_base, todos.salto_k, todos.salto_min_dw],
      dia: todos.dia_us, lacuna: todos.lacuna_us, meta: [todos.meta_mwh, todos.meta_atencao_pct, todos.projecao_us],
      limite: [todos.limite_us, todos.limite_libera_pct],
    },
    {
      f: [590, 612], fpw: 505, alerta: 4, sensor: 7, salto: [20, 3, 8000], dia: 7200000000, lacuna: 5000000,
      meta: [12345, 70, 120000000], limite: [8000000, 90],
    },
  );

  // Vazias ou ausentes: os padrões. No energytrack_demo, os de demonstração;
  // e o .env vale sobre os dois.
  assert.deepEqual(placa('ET_META_DIARIA_WH=\nET_LIMITE_POTENCIA_W=\n').cfg, { ...p, rede: p.rede });
  const demo = configDaPlaca(null, { demo: true });
  assert.ok(demo.ok, demo.erro);
  assert.deepEqual([demo.cfg.meta_mwh, demo.cfg.limite_dw, demo.cfg.dia_us], [5000, 400, 3600000000], 'padrões de demonstração');
  const demoEnv = placa('ET_META_DIARIA_WH=20\n', { demo: true }).cfg;
  assert.equal(demoEnv.meta_mwh, 20000, 'no energytrack_demo, o .env vale sobre o padrão de demonstração');
  assert.equal(demoEnv.limite_dw, 400, 'o que o .env não define continua com o padrão de demonstração');

  // Não é número, casas demais, fora da faixa: o build para citando a variável e a faixa.
  recusado('ET_META_DIARIA_WH=muito\n', 'ET_META_DIARIA_WH', '0 a 4294967');
  recusado('ET_FP_MIN=0.925\n', 'ET_FP_MIN', '2 casa');
  recusado('ET_FP_MIN=1.5\n', 'ET_FP_MIN', '0.01 a 1');
  recusado('ET_TENSAO_NOMINAL=110\n', 'ET_TENSAO_NOMINAL', '127 ou 220');
  recusado('ET_META_ATENCAO_PCT=150\n', 'ET_META_ATENCAO_PCT', '1 a 100');
  recusado('ET_LIMITE_POTENCIA_W=-5\n', 'ET_LIMITE_POTENCIA_W');
  recusado('ET_ALERTA_LEITURAS=2.5\n', 'ET_ALERTA_LEITURAS', 'sem casas decimais');
  recusado('ET_FREQ_MIN_HZ=61\nET_FREQ_MAX_HZ=60\n', 'ET_FREQ_MIN_HZ');
});

test('configuracao-env: variável desconhecida no .env vira aviso (erro de digitação)', () => {
  const g = gerarHeader('ET_META_DIARIA=7000\n');
  assert.equal(g.status, 0);
  assert.match(g.mensagens, /ET_META_DIARIA nao e uma variavel/);
});

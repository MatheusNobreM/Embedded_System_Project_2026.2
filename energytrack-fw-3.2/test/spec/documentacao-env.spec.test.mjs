// Modelo .env.example e documentação (feature configuracao-env, US-014).
//
// O .env.example é conferido contra o código: as variáveis que o gerador da
// placa (tools/env_config.py) e o backend leem, e os padrões de
// include/energy_config.h (compilando a configuração com e sem o modelo).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { readdirSync, readFileSync } from 'node:fs';
import path from 'node:path';
import { FW_DIR } from './lib/host.mjs';
import { acharPython, configDaPlaca, gerarHeader } from './lib/env.mjs';

const RAIZ = path.join(FW_DIR, '..');
const ler = (rel) => readFileSync(path.join(RAIZ, rel), 'utf-8');
const RE_VAR = /^(#\s*)?(ET_[A-Z0-9_]+)=(.*)$/;
// Variáveis internas, que ninguém escreve no .env: ET_ENV_ARQUIVO aponta outro
// arquivo (testes), ET_EM_CONTAINER vem do docker-compose.yml.
const INTERNAS = new Set(['ET_ENV_ARQUIVO', 'ET_EM_CONTAINER', 'ET_JSON_PLACA', 'ET_RESULTADOS']);

/** Linhas do .env.example que definem variáveis: { nome, valor, comentada, linha }. */
function variaveisDoModelo(texto) {
  return texto.split(/\r?\n/).flatMap((l, i) => {
    const m = l.match(RE_VAR);
    return m ? [{ nome: m[2], valor: m[3], comentada: Boolean(m[1]), linha: i }] : [];
  });
}

/** Variáveis que o gerador da placa conhece (tools/env_config.py). */
function variaveisDaPlaca() {
  const py = acharPython();
  assert.ok(py, 'nenhum Python 3 encontrado (instale o Python ou o PlatformIO, ou defina ET_PYTHON)');
  const r = spawnSync(py, ['-c', 'import sys; sys.path.insert(0, "tools"); import env_config as e; '
    + 'print(" ".join(e.VARIAVEIS_CONHECIDAS)); print(" ".join(l.variavel for l in e.LIMITES))'], { cwd: FW_DIR, encoding: 'utf-8' });
  assert.equal(r.status, 0, r.stderr);
  const [todas, limites] = r.stdout.trim().split(/\r?\n/).map((l) => l.split(' '));
  return { todas: new Set(todas), limites: new Set(limites) };
}

/** Variáveis ET_* citadas no código do backend. */
function variaveisDoBackend() {
  const dir = path.join(RAIZ, 'backend', 'energytrack_backend');
  const nomes = new Set();
  for (const f of readdirSync(dir, { recursive: true }).map(String).filter((f) => f.endsWith('.py'))) {
    for (const m of readFileSync(path.join(dir, f), 'utf-8').matchAll(/["'](ET_[A-Z0-9_]+)["']/g)) nomes.add(m[1]);
  }
  for (const m of ler('docker-compose.yml').matchAll(/\$\{(ET_[A-Z0-9_]+)/g)) nomes.add(m[1]);
  return nomes;
}

test('@spec:AC-039 — o modelo .env.example documenta todas as opções e o .env fica fora do git', () => {
  const texto = ler('.env.example');
  const vars = variaveisDoModelo(texto);
  const nomes = new Set(vars.map((v) => v.nome));
  const placa = variaveisDaPlaca();

  // Todas as variáveis que o projeto lê estão no modelo, e nenhuma a mais.
  const lidas = new Set([...placa.todas, ...variaveisDoBackend()].filter((n) => !INTERNAS.has(n)));
  assert.deepEqual([...lidas].filter((n) => !nomes.has(n)).sort(), [], 'variáveis que o código lê e o .env.example não traz');
  assert.deepEqual([...nomes].filter((n) => !lidas.has(n)).sort(), [], 'variáveis do .env.example que nenhum código lê');
  assert.equal(vars.length, nomes.size, 'variável repetida no .env.example');

  // Cada variável tem um comentário explicando (o bloco dela começa com um comentário).
  const linhas = texto.split(/\r?\n/);
  for (const v of vars) {
    let i = v.linha - 1;
    while (i >= 0 && RE_VAR.test(linhas[i])) i--;
    assert.ok(i >= 0 && /^#\s*\S/.test(linhas[i]), `${v.nome} precisa de um comentário acima dela no .env.example`);
  }

  // Nenhuma senha de verdade; a rede vem vazia (a placa roda sem rede até preencher).
  const senha = vars.find((v) => v.nome === 'ET_WIFI_SENHA');
  assert.ok(senha && !senha.comentada && senha.valor === '', 'ET_WIFI_SENHA precisa vir vazia no modelo');
  assert.equal(vars.find((v) => v.nome === 'ET_WIFI_SSID').valor, '', 'ET_WIFI_SSID precisa vir vazio no modelo');

  // Limites do medidor: todos comentados, com o padrão do firmware.
  const limites = vars.filter((v) => placa.limites.has(v.nome));
  assert.equal(limites.length, placa.limites.size);
  assert.deepEqual(limites.filter((v) => !v.comentada).map((v) => v.nome), [],
    'limites precisam vir comentados: um .env copiado sem mudanças não muda o firmware');
  const padrao = configDaPlaca(null);
  assert.ok(padrao.ok, padrao.erro);
  const descomentado = texto.replace(/^#\s*(ET_[A-Z0-9_]+=)/gm, '$1');
  const g = gerarHeader(descomentado);
  assert.equal(g.status, 0, `o .env.example com os limites descomentados não é aceito:\n${g.mensagens}`);
  const comPadroes = configDaPlaca(g.header);
  assert.ok(comPadroes.ok, comPadroes.erro);
  assert.deepEqual(comPadroes.cfg, padrao.cfg, 'o valor comentado de algum limite não é o padrão de energy_config.h');

  // Copiado como está: aceito, sem rede, e sem mudar nem o ambiente de demonstração.
  const comoEsta = gerarHeader(texto);
  assert.equal(comoEsta.status, 0, comoEsta.mensagens);
  for (const demo of [false, true]) {
    const a = configDaPlaca(comoEsta.header, { demo });
    const b = configDaPlaca(null, { demo });
    assert.ok(a.ok && b.ok, a.erro || b.erro);
    assert.deepEqual(a.cfg, b.cfg, `o .env.example copiado muda o firmware${demo ? ' (energytrack_demo)' : ''}`);
  }

  // O .env e o header gerado ficam fora do git; o modelo, dentro.
  const ignorado = (rel) => spawnSync('git', ['check-ignore', '-q', rel], { cwd: RAIZ }).status === 0;
  assert.ok(ignorado('.env'), 'o .env precisa estar no .gitignore');
  assert.ok(ignorado('energytrack-fw-3.2/config-gerada/et_env.h'), 'o header gerado precisa estar no .gitignore');
  assert.ok(!ignorado('.env.example'), 'o .env.example precisa ir para o git');
  const versionados = spawnSync('git', ['ls-files', '--', '.env', 'energytrack-fw-3.2/config-gerada'], { cwd: RAIZ, encoding: 'utf-8' });
  assert.equal(versionados.stdout.trim(), '', 'o .env ou o header gerado está versionado');
});

test('@spec:AC-043 — o README da raiz leva do clone ao sistema rodando', () => {
  const readme = ler('README.md');
  for (const [trecho, porque] of [
    ['.env.example', 'copiar o modelo'],
    ['Copy-Item .env.example .env', 'copiar o modelo no Windows'],
    ['cp .env.example .env', 'copiar o modelo no Linux/macOS'],
    ['uv run energytrack-backend', 'subir o backend com uv'],
    ['docker compose up --build', 'subir o backend com Docker'],
    ['pio run -e energytrack_fw -t upload', 'gravar a placa'],
    ['ET_IP_DO_PC', 'o IP do PC'],
    ['ET_PORTA', 'a porta'],
    ['backend/README.md', 'link para o backend'],
    ['energytrack-fw-3.2/README.md', 'link para o firmware'],
  ]) {
    assert.ok(readme.includes(trecho), `o README da raiz precisa citar "${trecho}" (${porque})`);
  }
  assert.match(readme, /http:\/\/<ET_IP_DO_PC>:<ET_PORTA>/, 'o README precisa dizer a URL que o app usa');

  // Os outros documentos apontam para o .env, não para o menuconfig nem para editar energy_config.h.
  const docs = [
    'energytrack-fw-3.2/README.md', 'backend/README.md', 'energytrack-fw-3.2/test/bench/LEIAME.md',
    ...readdirSync(path.join(FW_DIR, 'docs')).filter((f) => f.endsWith('.md')).map((f) => `energytrack-fw-3.2/docs/${f}`),
  ];
  for (const doc of docs) {
    const t = ler(doc);
    assert.doesNotMatch(t, /CONFIG_ET_|Kconfig\.projbuild|-t menuconfig/, `${doc} ainda manda configurar pelo menuconfig`);
  }
  for (const doc of ['energytrack-fw-3.2/README.md', 'backend/README.md']) {
    assert.match(ler(doc), /\.env\b/, `${doc} precisa explicar o .env`);
  }
});

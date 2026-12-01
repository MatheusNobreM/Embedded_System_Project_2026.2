// Backend no Docker (feature configuracao-env, US-015): sobe de verdade o
// docker-compose.yml da raiz com um .env temporário, manda uma leitura, derruba
// e sobe de novo, e confere que ela continua no volume.
//
// Precisa do Docker rodando (Docker Desktop no Windows). Sem ele o teste
// falha dizendo como resolver: teste pulado não é prova.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
const SENHA_DE_TESTE = 'naoEntraNoContainer123';

const LEITURA = {
  device: 'et-0000docker01', seq: 1, uptime_s: 5,
  leitura: { v: 221.3, i: 1.234, p: 271.9, f: 60.0, fp: 0.98, energia_pzem_wh: 102 },
  energia: { dia: 1, dia_wh: 45.312, anterior_wh: 0.0, total_wh: 45.312, pmed_w: 271.5, lacunas_recuperadas: 0 },
  meta: { estado: 'OK', uso_pct: 0, projecao_wh: 6516.0, alerta_potencia: false },
  anomalias: [], tensao_faixa: 'adequada', saltos: 0, pzem: { ok: 601, falha: 0 },
};

function portaLivre() {
  return new Promise((resolve) => {
    const s = net.createServer().listen(0, '127.0.0.1', () => {
      const { port } = s.address();
      s.close(() => resolve(port));
    });
  });
}

/** docker <args>; devolve { status, saida }. */
function docker(args, { timeout = 600000 } = {}) {
  const r = spawnSync('docker', args, { cwd: RAIZ, encoding: 'utf-8', timeout, maxBuffer: 64 * 1024 * 1024 });
  return { status: r.error ? -1 : r.status, saida: r.error ? String(r.error) : `${r.stdout || ''}${r.stderr || ''}` };
}

test('@spec:AC-044 — docker compose sobe o backend com o mesmo .env', { timeout: 1200000 }, async () => {
  const info = docker(['info', '--format', '{{.ServerVersion}}'], { timeout: 60000 });
  assert.equal(info.status, 0,
    `o Docker não está rodando (abra o Docker Desktop e rode de novo):\n${info.saida}`);

  // O compose não manda o .env inteiro ao container: só o que o backend usa.
  const compose = readFileSync(path.join(RAIZ, 'docker-compose.yml'), 'utf-8');
  assert.doesNotMatch(compose, /env_file|ET_WIFI_SENHA|ET_WIFI_SSID/, 'o Wi-Fi não pode ir para o container');
  assert.match(compose, /\$\{ET_PORTA:-8080\}:\$\{ET_PORTA:-8080\}/, 'a porta de fora e de dentro vêm da ET_PORTA');

  const dir = mkdtempSync(path.join(os.tmpdir(), 'et-docker-'));
  const projeto = `et-teste-${process.pid}`;
  const porta = await portaLivre();
  const envArquivo = path.join(dir, '.env');
  writeFileSync(envArquivo, [
    `ET_WIFI_SSID=RedeDeTeste`,
    `ET_WIFI_SENHA=${SENHA_DE_TESTE}`,
    `ET_IP_DO_PC=192.0.2.10`,
    `ET_PORTA=${porta}`,
    '',
  ].join('\n'));
  const compose_ = (...args) => docker(['compose', '-p', projeto, '--env-file', envArquivo, ...args]);
  const base = `http://localhost:${porta}`;

  try {
    const up = compose_('up', '-d', '--build', '--wait', '--wait-timeout', '120');
    assert.equal(up.status, 0, `docker compose up falhou:\n${up.saida}`);

    // A API responde no PC, na ET_PORTA do .env.
    const raiz = await fetch(`${base}/`);
    assert.equal(raiz.status, 200);
    const post = await fetch(`${base}/api/leituras`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(LEITURA),
    });
    assert.equal(post.status, 201, `a leitura não foi aceita: ${await post.text()}`);

    // A senha do Wi-Fi não entra no container.
    const ambiente = compose_('exec', '-T', 'backend', 'env');
    assert.equal(ambiente.status, 0, ambiente.saida);
    assert.ok(!ambiente.saida.includes(SENHA_DE_TESTE) && !/ET_WIFI_/.test(ambiente.saida),
      `o Wi-Fi entrou no container:\n${ambiente.saida}`);

    // A saída manda usar o IP do PC, e mostra a URL que a placa usa.
    const logs = compose_('logs', 'backend');
    assert.match(logs.saida, /IP do PC/, `faltou o aviso do IP do PC:\n${logs.saida}`);
    assert.ok(logs.saida.includes(`http://192.0.2.10:${porta}/api/leituras`), `faltou a URL da placa:\n${logs.saida}`);
    assert.ok(!logs.saida.includes(SENHA_DE_TESTE));

    // down e up de novo: a leitura continua no volume.
    const down = compose_('down');
    assert.equal(down.status, 0, down.saida);
    const up2 = compose_('up', '-d', '--wait', '--wait-timeout', '120');
    assert.equal(up2.status, 0, `docker compose up (2ª vez) falhou:\n${up2.saida}`);
    const placas = await (await fetch(`${base}/api/dispositivos`)).json();
    const minha = placas.find((p) => p.device === LEITURA.device);
    assert.ok(minha && minha.leituras === 1, `a leitura sumiu depois de down/up: ${JSON.stringify(placas)}`);
  } finally {
    compose_('down', '-v', '--rmi', 'local');
    rmSync(dir, { recursive: true, force: true });
  }
});

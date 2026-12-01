"""US-014 / AC-042: o backend lê a porta, o banco e o endereço da placa do .env.

O conftest isola os testes do .env de quem roda; aqui cada teste escreve o
seu .env e aponta ET_ENV_ARQUIVO para ele.
"""

import os
import socket
import sqlite3
import subprocess
import sys
import threading
import time
from pathlib import Path

import httpx
import pytest

from energytrack_backend.core.config import (
    BANCO_PADRAO,
    PORTA_PADRAO,
    ConfiguracaoInvalida,
    caminho_do_banco,
    carregar_env,
    porta,
    url_da_placa,
)

PASTA_BACKEND = Path(__file__).resolve().parent.parent


def porta_livre() -> int:
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


@pytest.fixture
def env_arquivo(tmp_path, monkeypatch):
    """Escreve um .env e aponta ET_ENV_ARQUIVO para ele."""
    arquivo = tmp_path / ".env"

    def escrever(texto: str) -> Path:
        arquivo.write_text(texto, encoding="utf-8")
        monkeypatch.setenv("ET_ENV_ARQUIVO", str(arquivo))
        return arquivo

    return escrever


# ------------------------------------------------------- regras do .env --

@pytest.mark.ac("AC-042")
def test_porta_e_banco_vem_do_env(env_arquivo, tmp_path):
    env_arquivo(f"# comentário\nET_PORTA=9123   # a mesma da placa\nET_BANCO={tmp_path / 'demo.db'}\nET_WIFI_SENHA='abc #1'\n")
    env = carregar_env()
    assert porta(None, env) == 9123
    assert caminho_do_banco(None, env) == (tmp_path / "demo.db").resolve()
    assert env["ET_WIFI_SENHA"] == "abc #1", "o .env é lido no mesmo formato que a placa e o docker compose"


@pytest.mark.ac("AC-042")
def test_argumento_e_ambiente_valem_sobre_o_env(env_arquivo, monkeypatch, tmp_path):
    env_arquivo("ET_PORTA=9123\nET_BANCO=do-env.db\n")
    # Variável de ambiente de verdade vale sobre o .env.
    monkeypatch.setenv("ET_PORTA", "9200")
    assert porta(None, carregar_env()) == 9200
    # Argumento vale sobre os dois.
    assert porta(7000, carregar_env()) == 7000
    assert caminho_do_banco(str(tmp_path / "arg.db"), carregar_env()) == (tmp_path / "arg.db").resolve()


@pytest.mark.ac("AC-042")
def test_vazio_ou_sem_env_fica_com_os_padroes(env_arquivo, monkeypatch, tmp_path):
    env_arquivo("ET_PORTA=\nET_BANCO=\n")
    assert porta(None, carregar_env()) == PORTA_PADRAO
    assert caminho_do_banco(None, carregar_env()) == BANCO_PADRAO
    monkeypatch.setenv("ET_ENV_ARQUIVO", str(tmp_path / "nao-existe.env"))
    sem_env = carregar_env()
    assert not {"ET_PORTA", "ET_BANCO", "ET_IP_DO_PC", "ET_ENV_ARQUIVO"} & sem_env.keys()
    assert porta(None, sem_env) == 8080


@pytest.mark.ac("AC-042")
def test_porta_invalida_no_env_e_recusada(env_arquivo):
    env_arquivo("ET_PORTA=oitenta\n")
    with pytest.raises(ConfiguracaoInvalida, match="ET_PORTA"):
        porta(None, carregar_env())


@pytest.mark.ac("AC-042")
def test_url_da_placa_e_avisos_de_porta():
    # Mesma regra do build da placa: http://ET_IP_DO_PC:ET_PORTA/api/leituras.
    assert url_da_placa({"ET_IP_DO_PC": "192.168.0.10", "ET_PORTA": "9000"}, 9000) == (
        "http://192.168.0.10:9000/api/leituras", [])
    # Backend noutra porta (por --porta): a placa não chega.
    url, avisos = url_da_placa({"ET_IP_DO_PC": "192.168.0.10", "ET_PORTA": "9000"}, 9100)
    assert url == "http://192.168.0.10:9000/api/leituras"
    assert avisos and "9000" in avisos[0] and "9100" in avisos[0]
    # ET_BACKEND_URL vale no lugar de IP e porta, e a porta dela é conferida.
    url, avisos = url_da_placa({"ET_BACKEND_URL": "http://10.0.0.5:7000/api/leituras", "ET_PORTA": "8080"}, 8080)
    assert url == "http://10.0.0.5:7000/api/leituras"
    assert avisos and "7000" in avisos[0] and "não vai alcançá-lo" in avisos[0]
    # Sem nada da placa no .env: sem URL e sem aviso.
    assert url_da_placa({}, 9999) == (None, [])


# ------------------------------------------------- o comando de verdade --

def subir(env_extra: dict[str, str], argumentos: list[str] | None = None, porta_esperada: int | None = None):
    """Roda `python -m energytrack_backend` com o ambiente dado e espera responder."""
    proc = subprocess.Popen(
        [sys.executable, "-m", "energytrack_backend", *(argumentos or [])],
        cwd=PASTA_BACKEND,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        encoding="utf-8",
        errors="replace",
        env={**os.environ, "PYTHONUNBUFFERED": "1", "PYTHONIOENCODING": "utf-8", **env_extra},
    )
    linhas: list[str] = []
    threading.Thread(target=lambda: linhas.extend(proc.stdout), daemon=True).start()
    limite = time.monotonic() + 30
    try:
        while True:
            assert proc.poll() is None, "o backend parou ao subir:\n" + "".join(linhas)
            try:
                if httpx.get(f"http://127.0.0.1:{porta_esperada}/", timeout=1).status_code == 200:
                    break
            except httpx.TransportError:
                pass
            assert time.monotonic() < limite, "o backend não respondeu em 30 s:\n" + "".join(linhas)
            time.sleep(0.2)
        time.sleep(0.3)   # o resto do cabeçalho já saiu
        return proc, "".join(linhas)
    except BaseException:
        proc.terminate()
        proc.wait(timeout=10)
        raise


@pytest.mark.ac("AC-042")
def test_sem_argumentos_o_backend_sobe_com_o_env(tmp_path):
    from energytrack_backend.__main__ import enderecos_locais

    p = porta_livre()
    ip = (enderecos_locais() or ["127.0.0.1"])[0]   # um IP deste PC: sem o aviso de IP trocado
    banco = tmp_path / "pelo-env.db"
    arquivo = tmp_path / ".env"
    arquivo.write_text(f"ET_PORTA={p}\nET_BANCO={banco}\nET_IP_DO_PC={ip}\nET_WIFI_SENHA=naoaparece123\n",
                       encoding="utf-8")
    proc, saida = subir({"ET_ENV_ARQUIVO": str(arquivo)}, porta_esperada=p)
    try:
        assert f"EnergyTrack backend na porta {p}" in saida
        assert str(arquivo) in saida, f"o backend precisa dizer de onde veio a configuração:\n{saida}"
        assert f"URL que a placa usa (do .env): http://{ip}:{p}/api/leituras" in saida, saida
        assert "AVISO" not in saida, saida
        assert "naoaparece123" not in saida, "a senha do Wi-Fi não pode aparecer"
        with sqlite3.connect(banco) as con:
            assert con.execute("select version_num from alembic_version").fetchone() is not None
    finally:
        proc.terminate()
        proc.wait(timeout=10)


@pytest.mark.ac("AC-042")
def test_porta_do_argumento_diferente_da_placa_gera_aviso(tmp_path):
    p = porta_livre()
    arquivo = tmp_path / ".env"
    arquivo.write_text("ET_PORTA=9000\n", encoding="utf-8")
    proc, saida = subir({"ET_ENV_ARQUIVO": str(arquivo)}, ["--porta", str(p), "--banco", str(tmp_path / "x.db")],
                        porta_esperada=p)
    try:
        assert f"EnergyTrack backend na porta {p}" in saida
        assert "AVISO" in saida and "9000" in saida, f"faltou o aviso de porta divergente:\n{saida}"
    finally:
        proc.terminate()
        proc.wait(timeout=10)


@pytest.mark.ac("AC-042")
def test_no_container_o_backend_manda_usar_o_ip_do_pc(tmp_path):
    p = porta_livre()
    proc, saida = subir(
        {"ET_ENV_ARQUIVO": str(tmp_path / "nao-existe.env"), "ET_EM_CONTAINER": "1", "ET_PORTA": str(p),
         "ET_BANCO": str(tmp_path / "c.db")},
        porta_esperada=p,
    )
    try:
        assert "IP do PC" in saida and "ET_IP_DO_PC" in saida, saida
        assert "URL para a placa neste PC" not in saida, "no container o IP listado seria o do container"
    finally:
        proc.terminate()
        proc.wait(timeout=10)

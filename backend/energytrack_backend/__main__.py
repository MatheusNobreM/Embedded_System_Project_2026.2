"""Sobe o backend no PC: `uv run energytrack-backend [--porta 8080] [--banco arquivo.db]`.

Sem argumentos, porta e banco vêm do .env da raiz do repositório (ET_PORTA,
ET_BANCO), o mesmo que a placa usa. No Docker (ET_EM_CONTAINER=1), o
endereço que interessa é o do PC, não o do container.
"""

import argparse
import logging
import os
import socket

import uvicorn

from .app import criar_app
from .core.config import (
    ROTA_LEITURAS,
    ConfiguracaoInvalida,
    arquivo_env,
    caminho_do_banco,
    carregar_env,
    porta,
    url_da_placa,
    url_do_banco,
)


def enderecos_locais() -> list[str]:
    """IPv4 do PC fora do loopback: um deles é o que vai na URL da placa."""
    ips: set[str] = set()
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ips.add(info[4][0])
    except OSError:
        pass
    # IP da rota padrão (não manda pacote nenhum: UDP só escolhe a interface).
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("10.255.255.255", 1))
            ips.add(s.getsockname()[0])
    except OSError:
        pass
    return sorted(ip for ip in ips if not ip.startswith("127.") and ip != "0.0.0.0")


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(
        prog="energytrack-backend",
        description="Backend do EnergyTrack: recebe as leituras da placa e serve a API do app.",
    )
    parser.add_argument("--porta", type=int, help="porta HTTP (padrão: ET_PORTA do .env, ou 8080)")
    parser.add_argument("--banco", help="arquivo SQLite (padrão: ET_BANCO do .env, ou backend/dados/energytrack.db)")
    args = parser.parse_args(argv)

    env = carregar_env()
    try:
        porta_http = porta(args.porta, env)
    except ConfiguracaoInvalida as e:
        parser.error(f"porta inválida no .env: {e}")
    if not 1 <= porta_http <= 65535:
        parser.error(f"porta inválida: {porta_http}")

    # Uma linha por leitura recebida ou recusada (services/telemetria.py, api/erros.py).
    saida = logging.StreamHandler()
    saida.setFormatter(logging.Formatter("[%(asctime)s] %(message)s", "%H:%M:%S"))
    log = logging.getLogger("energytrack_backend")
    log.addHandler(saida)
    log.setLevel(logging.INFO)
    log.propagate = False

    caminho = caminho_do_banco(args.banco, env)
    app = criar_app(url_do_banco(caminho))
    no_container = os.environ.get("ET_EM_CONTAINER") == "1"

    print(f"EnergyTrack backend na porta {porta_http}")
    if no_container:
        print("  configuração: variáveis do docker compose (do .env da raiz)")
    elif arquivo_env().is_file():
        print(f"  configuração: {arquivo_env()}")
    else:
        print("  configuração: sem .env, usando os padrões (copie o .env.example da raiz para .env)")
    print(f"  banco: {caminho} (migrações na versão {app.state.versao_banco})")

    url, avisos = url_da_placa(env, porta_http)
    if url:
        print(f"  URL que a placa usa (do .env): {url}")
    if no_container:
        # O IP do container (172.x) não serve: a placa e o app chegam pelo IP do PC.
        print("  rodando no Docker: a placa e o app usam o IP do PC (ET_IP_DO_PC no .env), não o do container")
        if not url:
            print("  preencha ET_IP_DO_PC no .env com o IP do PC (ipconfig) e grave a placa de novo")
        print(f"  API para o app: http://<IP do PC>:{porta_http}  (neste PC: http://localhost:{porta_http})")
    else:
        ips = enderecos_locais()
        if not ips:
            print("  nenhum endereço de rede encontrado: o PC está conectado?")
            ips = ["IP-DO-PC"]
        ip_env = env.get("ET_IP_DO_PC", "").strip()
        if url and ip_env and "ET_BACKEND_URL" not in env and ip_env not in ips and ips != ["IP-DO-PC"]:
            avisos.append(f"ET_IP_DO_PC={ip_env} não é um IP deste PC agora (o IP mudou?): corrija o .env e grave a placa")
        for ip in ips:
            print(f"  URL para a placa neste PC: http://{ip}:{porta_http}{ROTA_LEITURAS}")
        print(f"  API para o app: http://{ips[0]}:{porta_http}")
    for aviso in avisos:
        print(f"  AVISO: {aviso}")
    print(f"  documentação da API: http://localhost:{porta_http}/docs")
    print("Ctrl+C para parar.", flush=True)

    # Sem o log de acesso do uvicorn: a linha de cada leitura já diz o que chegou.
    uvicorn.run(app, host="0.0.0.0", port=porta_http, access_log=False)


if __name__ == "__main__":
    main()

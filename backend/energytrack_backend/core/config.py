"""Porta, banco e endereço da placa: do .env da raiz, com padrões.

O .env da raiz do repositório é o mesmo que a placa usa (modelo em
.env.example). Ordem de quem vale, do mais forte para o mais fraco:

    argumento (--porta, --banco) > variável de ambiente > .env > padrão

Valor vazio conta como ausente. ET_ENV_ARQUIVO aponta outro arquivo no lugar
do .env da raiz (os testes usam para não ler o .env de quem roda).
"""

import os
from pathlib import Path
from urllib.parse import urlsplit

from dotenv import dotenv_values

# backend/ (este arquivo fica em backend/energytrack_backend/core/)
PASTA_BACKEND = Path(__file__).resolve().parents[2]
ARQUIVO_ENV_PADRAO = PASTA_BACKEND.parent / ".env"
BANCO_PADRAO = PASTA_BACKEND / "dados" / "energytrack.db"
PORTA_PADRAO = 8080

# Rota que a placa usa (a URL sai do .env no build do firmware). A mesma do backend de teste.
ROTA_LEITURAS = "/api/leituras"


class ConfiguracaoInvalida(ValueError):
    """Um valor do .env (ou do ambiente) não serve."""


def arquivo_env() -> Path:
    """O .env da raiz do repositório, ou o de ET_ENV_ARQUIVO."""
    return Path(os.environ.get("ET_ENV_ARQUIVO") or ARQUIVO_ENV_PADRAO)


def carregar_env(arquivo: Path | None = None) -> dict[str, str]:
    """Variáveis ET_* do .env com as do ambiente por cima; vazias ficam de fora."""
    arquivo = arquivo or arquivo_env()
    valores: dict[str, str] = {}
    if arquivo.is_file():
        valores.update({k: v for k, v in dotenv_values(arquivo, encoding="utf-8").items() if v})
    valores.update({k: v for k, v in os.environ.items() if k.startswith("ET_") and v and k != "ET_ENV_ARQUIVO"})
    return valores


def porta(argumento: int | None = None, env: dict[str, str] | None = None) -> int:
    """--porta, senão ET_PORTA, senão 8080."""
    if argumento is not None:
        return argumento
    texto = (carregar_env() if env is None else env).get("ET_PORTA", "").strip()
    if not texto:
        return PORTA_PADRAO
    if not texto.isdigit() or not 1 <= int(texto) <= 65535:
        raise ConfiguracaoInvalida(f"ET_PORTA={texto!r}: use um número de 1 a 65535")
    return int(texto)


def caminho_do_banco(argumento: str | None = None, env: dict[str, str] | None = None) -> Path:
    """Arquivo SQLite: --banco, senão ET_BANCO, senão backend/dados/energytrack.db.

    Caminho relativo é a partir da pasta onde o comando roda (backend/).
    """
    valor = argumento or (carregar_env() if env is None else env).get("ET_BANCO")
    return Path(valor).resolve() if valor else BANCO_PADRAO


def url_do_banco(caminho: Path) -> str:
    return f"sqlite:///{caminho.as_posix()}"


def url_da_placa(env: dict[str, str], porta_do_backend: int) -> tuple[str | None, list[str]]:
    """A URL que o build da placa monta pelo mesmo .env, e os avisos se ela não chega aqui.

    Devolve (url, avisos); url None quando o .env não diz o endereço do PC
    (aí o build da placa usa o IP do PC que compila).
    """
    avisos: list[str] = []
    url = env.get("ET_BACKEND_URL", "").strip()
    if url:
        partes = urlsplit(url)
        porta_url = partes.port or (443 if partes.scheme == "https" else 80)
        if porta_url != porta_do_backend:
            avisos.append(
                f"a ET_BACKEND_URL do .env aponta para a porta {porta_url}, mas este backend está na "
                f"{porta_do_backend}: a placa não vai alcançá-lo"
            )
        return url, avisos

    porta_da_placa = env.get("ET_PORTA", "").strip() or str(PORTA_PADRAO)
    # Sem ET_PORTA nem ET_IP_DO_PC o .env não diz nada da placa: nada a conferir.
    diz_da_placa = bool(env.get("ET_PORTA", "").strip() or env.get("ET_IP_DO_PC", "").strip())
    if diz_da_placa and porta_da_placa != str(porta_do_backend):
        avisos.append(
            f"a placa usa a porta {porta_da_placa} (ET_PORTA do .env), mas este backend está na "
            f"{porta_do_backend}: use a mesma porta ou mude o .env e grave a placa de novo"
        )
    ip = env.get("ET_IP_DO_PC", "").strip()
    if not ip:
        return None, avisos
    return f"http://{ip}:{porta_da_placa}{ROTA_LEITURAS}", avisos

"""Extra script "pre:" do PlatformIO: gera config-gerada/et_env.h a partir do .env.

Roda antes de cada build (platformio.ini, extra_scripts). Lê o .env da raiz do
repositório (ou o arquivo de ET_ENV_ARQUIVO), confere com tools/env_config.py e
grava o header que include/env_config.h inclui. Só regrava quando o conteúdo
muda: o SCons do PlatformIO recompila o que inclui o header só quando o .env
mudou de verdade.

Valor inválido no .env para o build com a lista de problemas. A senha do Wi-Fi
nunca aparece na saída.
"""

import os
import socket
import sys
from pathlib import Path

Import("env")  # noqa: F821 (SCons injeta Import e env)

PROJECT_DIR = Path(env.subst("$PROJECT_DIR"))  # noqa: F821
sys.path.insert(0, str(PROJECT_DIR / "tools"))
sys.dont_write_bytecode = True   # sem tools/__pycache__ no repositório
import env_config  # noqa: E402

DESTINO = PROJECT_DIR / "config-gerada" / "et_env.h"


def ip_deste_pc():
    """IPv4 da rota padrão (não manda pacote: o UDP só escolhe a interface)."""
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("10.255.255.255", 1))
            ip = s.getsockname()[0]
    except OSError:
        return None
    return None if ip.startswith("127.") or ip == "0.0.0.0" else ip


def escrever(texto, saida=sys.stdout):
    """Imprime sem quebrar num console que não aceita acentos (o SSID pode ter)."""
    codificacao = getattr(saida, "encoding", None) or "utf-8"
    saida.write(texto.encode(codificacao, errors="backslashreplace").decode(codificacao))
    saida.flush()


caminho_env = Path(os.environ.get("ET_ENV_ARQUIVO") or PROJECT_DIR.parent / ".env").resolve()
try:
    texto, linhas = env_config.gerar(caminho_env, dict(os.environ), ip_deste_pc())
except env_config.ErroDeConfiguracao as e:
    escrever("".join(f"[.env] erro: {p}\n" for p in e.problemas)
             + f"[.env] corrija {caminho_env} e compile de novo\n", sys.stderr)
    env.Exit(1)  # noqa: F821

DESTINO.parent.mkdir(parents=True, exist_ok=True)
anterior = DESTINO.read_text(encoding="utf-8") if DESTINO.is_file() else None
if anterior != texto:
    DESTINO.write_text(texto, encoding="utf-8", newline="\n")
    linhas.append("config-gerada/et_env.h atualizado")
escrever("".join(f"[.env] {linha}\n" for linha in linhas))

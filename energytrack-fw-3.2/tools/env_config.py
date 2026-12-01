"""Lê o .env da raiz do repositório e monta o header da placa (et_env.h).

Python puro, sem PlatformIO: quem chama no build é tools/env_pio.py (extra
script "pre:" do platformio.ini), e os testes chamam pela linha de comando:

    python tools/env_config.py --env ../.env [--ip-detectado 192.168.0.10]

O header sai na saída padrão; avisos e erros saem na saída de erro, e um erro
termina com código 1. A senha do Wi-Fi nunca é impressa.

O que vira o quê:
  - ET_WIFI_SSID, ET_WIFI_SENHA          -> ET_WIFI_SSID, ET_WIFI_PASSWORD
  - ET_BACKEND_URL, ou ET_IP_DO_PC + ET_PORTA
                                         -> ET_BACKEND_URL (http://IP:PORTA/api/leituras)
  - cada limite do medidor (LIMITES)     -> o CFG_* de include/energy_config.h,
                                            convertido para a unidade interna
Variável vazia ou ausente = o padrão do firmware (energy_config.h).

As mensagens são só em ASCII: o console do PlatformIO no Windows nem sempre
mostra acentos.
"""

from __future__ import annotations

import argparse
import os
import re
import sys
from dataclasses import dataclass
from decimal import Decimal, InvalidOperation
from pathlib import Path

ROTA_LEITURAS = "/api/leituras"   # a mesma do backend (backend/energytrack_backend/core/config.py)
PORTA_PADRAO = 8080
SSID_MAX = 32                     # TELEMETRY_SSID_MAX (src/proc/telemetry.h)
SENHA_MIN, SENHA_MAX = 8, 63      # TELEMETRY_PASS_MIN / TELEMETRY_PASS_MAX


@dataclass(frozen=True)
class Limite:
    """Um limite do medidor: variável do .env (unidade normal) -> CFG_* (unidade interna)."""

    variavel: str
    macro: str
    fator: int            # unidade normal x fator = unidade interna (ex.: W -> dW = 10)
    minimo: Decimal
    maximo: Decimal
    sufixo: str           # "u" onde o padrão de energy_config.h também é unsigned
    unidade: str
    descricao: str
    valores: tuple[int, ...] = ()   # só estes valores (tensão nominal)

    @property
    def casas(self) -> int:
        """Casas decimais aceitas: as que cabem na unidade interna (fator 10 -> 1 casa)."""
        return len(str(self.fator)) - 1


def _d(texto: str) -> Decimal:
    return Decimal(texto)


# A ordem segue include/energy_config.h. As faixas protegem os tipos da
# proc_config_t (uint8_t, uint16_t, uint32_t em microssegundos).
LIMITES: tuple[Limite, ...] = (
    Limite("ET_TENSAO_NOMINAL", "CFG_NOMINAL_VOLTAGE", 1, _d("127"), _d("220"), "", "V",
           "tensao nominal da rede: 220 ou 127 (faixas do PRODIST)", valores=(127, 220)),
    Limite("ET_FREQ_MIN_HZ", "CFG_FREQ_MIN_DHZ", 10, _d("40"), _d("70"), "", "Hz",
           "frequencia minima aceita"),
    Limite("ET_FREQ_MAX_HZ", "CFG_FREQ_MAX_DHZ", 10, _d("40"), _d("70"), "", "Hz",
           "frequencia maxima aceita"),
    Limite("ET_FP_MIN", "CFG_PF_MIN_CENTI", 100, _d("0.01"), _d("1"), "", "",
           "fator de potencia minimo"),
    Limite("ET_FP_POTENCIA_MIN_W", "CFG_PF_MIN_POWER_DW", 10, _d("0"), _d("100000"), "", "W",
           "so avalia o fator de potencia com carga a partir desta potencia"),
    Limite("ET_ALERTA_LEITURAS", "CFG_ALERT_PERSIST", 1, _d("1"), _d("255"), "", "leituras",
           "leituras seguidas para ligar ou desligar um alerta"),
    Limite("ET_SENSOR_FALHAS", "CFG_SENSOR_FAIL_LIMIT", 1, _d("1"), _d("255"), "", "leituras",
           "falhas seguidas do PZEM para o alerta SENSOR_SEM_RESPOSTA"),
    Limite("ET_SALTO_BASE_LEITURAS", "CFG_SPIKE_WARMUP", 1, _d("1"), _d("65535"), "", "leituras",
           "leituras para formar a linha de base do salto de potencia"),
    Limite("ET_SALTO_K", "CFG_SPIKE_K", 1, _d("1"), _d("255"), "", "",
           "multiplo do desvio tipico que conta como salto"),
    Limite("ET_SALTO_MIN_W", "CFG_SPIKE_MIN_STEP_DW", 10, _d("0"), _d("1000000"), "", "W",
           "salto minimo de potencia"),
    Limite("ET_DIA_S", "CFG_DAY_LENGTH_S", 1, _d("60"), _d("864000"), "u", "s",
           "duracao do 'dia' contado do boot"),
    Limite("ET_LACUNA_MAX_S", "CFG_ENERGY_MAX_GAP_S", 1, _d("1"), _d("3600"), "u", "s",
           "lacuna maior que esta usa o contador de energia do PZEM"),
    Limite("ET_META_DIARIA_WH", "CFG_DAILY_GOAL_MWH", 1000, _d("0"), _d("4294967"), "u", "Wh",
           "meta de consumo do dia (0 = sem meta)"),
    Limite("ET_META_ATENCAO_PCT", "CFG_GOAL_WARN_PCT", 1, _d("1"), _d("100"), "u", "%",
           "estado ATENCAO a partir deste uso da meta"),
    Limite("ET_PROJECAO_APOS_S", "CFG_GOAL_MIN_ELAPSED_S", 1, _d("0"), _d("864000"), "u", "s",
           "so projeta o consumo do dia depois deste tempo de dia"),
    Limite("ET_LIMITE_POTENCIA_W", "CFG_POWER_LIMIT_DW", 10, _d("0"), _d("1000000"), "u", "W",
           "limite de potencia (0 = sem limite)"),
    Limite("ET_LIMITE_POTENCIA_S", "CFG_POWER_HOLD_S", 1, _d("1"), _d("4000"), "u", "s",
           "tempo seguido acima do limite para alertar"),
    Limite("ET_LIMITE_LIBERA_PCT", "CFG_POWER_CLEAR_PCT", 1, _d("1"), _d("100"), "u", "%",
           "o alerta de potencia some abaixo deste % do limite"),
)

VARIAVEIS_REDE = ("ET_WIFI_SSID", "ET_WIFI_SENHA", "ET_IP_DO_PC", "ET_PORTA", "ET_BACKEND_URL")
# Lidas só pelo backend (backend/energytrack_backend/core/config.py); a placa ignora.
VARIAVEIS_BACKEND = ("ET_BANCO",)
VARIAVEIS_CONHECIDAS = VARIAVEIS_REDE + VARIAVEIS_BACKEND + tuple(l.variavel for l in LIMITES)


class ErroDeConfiguracao(Exception):
    """Um ou mais valores do .env não servem: o build não deve continuar."""

    def __init__(self, problemas: list[str]):
        super().__init__("\n".join(problemas))
        self.problemas = problemas


# ------------------------------------------------------------- leitura --

_RE_LINHA = re.compile(r"^\s*(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$")
_ESCAPES_ASPAS_DUPLAS = {"n": "\n", "t": "\t", "r": "\r", '"': '"', "\\": "\\"}


def ler_env(texto: str) -> dict[str, str]:
    """NOME=valor por linha, no mesmo formato que o python-dotenv e o docker compose entendem.

    - linhas vazias e as que começam com # são ignoradas; "export " na frente é aceito;
    - valor sem aspas: o que vem depois de " #" é comentário, e os espaços das pontas saem;
    - 'aspas simples': o texto exato; "aspas duplas": aceita \\" \\\\ \\n \\t;
    - a mesma variável duas vezes: vale a última.
    """
    valores: dict[str, str] = {}
    problemas: list[str] = []
    for n, linha in enumerate(texto.lstrip("﻿").splitlines(), start=1):
        if not linha.strip() or linha.lstrip().startswith("#"):
            continue
        m = _RE_LINHA.match(linha)
        if not m:
            problemas.append(f".env linha {n}: esperado NOME=valor")
            continue
        nome, bruto = m.group(1), m.group(2)
        try:
            valores[nome] = _valor(bruto)
        except ValueError as e:
            problemas.append(f".env linha {n} ({nome}): {e}")
    if problemas:
        raise ErroDeConfiguracao(problemas)
    return valores


def _valor(bruto: str) -> str:
    if bruto[:1] in ("'", '"'):
        aspa = bruto[0]
        saida: list[str] = []
        i = 1
        while i < len(bruto):
            c = bruto[i]
            if aspa == '"' and c == "\\" and i + 1 < len(bruto):
                saida.append(_ESCAPES_ASPAS_DUPLAS.get(bruto[i + 1], "\\" + bruto[i + 1]))
                i += 2
                continue
            if c == aspa:
                resto = bruto[i + 1:].strip()
                if resto and not resto.startswith("#"):
                    raise ValueError("texto depois das aspas")
                return "".join(saida)
            saida.append(c)
            i += 1
        raise ValueError("aspas sem fechar")
    return re.split(r"\s+#", bruto, maxsplit=1)[0].strip()


# ----------------------------------------------------------- conversão --

def _numero(limite: Limite, texto: str) -> int:
    """Texto do .env (unidade normal, ponto ou vírgula) -> inteiro na unidade interna."""
    unidade = f" {limite.unidade}" if limite.unidade and limite.unidade != "%" else limite.unidade
    if limite.valores:
        erro = f"{limite.variavel}={texto!r}: use " + " ou ".join(str(v) for v in limite.valores) + unidade
    else:
        erro = f"{limite.variavel}={texto!r}: use um numero de {_fmt(limite.minimo)} a {_fmt(limite.maximo)}{unidade}"
    if not re.fullmatch(r"\d+([.,]\d+)?", texto):
        raise ErroDeConfiguracao([erro])
    try:
        valor = Decimal(texto.replace(",", "."))
    except InvalidOperation:
        raise ErroDeConfiguracao([erro]) from None
    if limite.valores and valor not in [Decimal(v) for v in limite.valores]:
        raise ErroDeConfiguracao([erro])
    if not limite.minimo <= valor <= limite.maximo:
        raise ErroDeConfiguracao([erro])
    interno = valor * limite.fator
    if interno != interno.to_integral_value():
        casas = "sem casas decimais" if limite.casas == 0 else f"no maximo {limite.casas} casa(s) decimal(is)"
        raise ErroDeConfiguracao([f"{limite.variavel}={texto!r}: {casas}"])
    return int(interno)


def _fmt(d: Decimal) -> str:
    return format(d.normalize(), "f")


@dataclass(frozen=True)
class Configuracao:
    """O que vai para o header, já conferido."""

    ssid: str
    senha: str
    url: str
    origem_url: str                     # de onde a URL veio (para o resumo do build)
    limites: dict[str, tuple[int, Limite, str]]  # macro -> (valor interno, limite, texto do .env)
    avisos: tuple[str, ...]


def montar(valores: dict[str, str], ip_detectado: str | None = None) -> Configuracao:
    """Confere os valores do .env e monta a configuração da placa.

    ip_detectado: o IP do PC que está compilando, usado quando ET_IP_DO_PC está vazio.
    """
    problemas: list[str] = []
    avisos: list[str] = []
    # SSID e senha ficam como vieram (entre aspas, espaços nas pontas valem); o resto sem espaços.
    v = {k: val if k in ("ET_WIFI_SSID", "ET_WIFI_SENHA") else val.strip() for k, val in valores.items()}

    desconhecidas = sorted(k for k in v if k.startswith("ET_") and k not in VARIAVEIS_CONHECIDAS
                           and k not in ("ET_ENV_ARQUIVO", "ET_EM_CONTAINER"))
    for k in desconhecidas:
        avisos.append(f"{k} nao e uma variavel do EnergyTrack (erro de digitacao? veja o .env.example)")

    # Wi-Fi
    ssid = v.get("ET_WIFI_SSID", "")
    senha = v.get("ET_WIFI_SENHA", "")
    if len(ssid.encode("utf-8")) > SSID_MAX:
        problemas.append(f"ET_WIFI_SSID: no maximo {SSID_MAX} caracteres (bytes)")
    n_senha = len(senha.encode("utf-8"))
    if senha and not SENHA_MIN <= n_senha <= SENHA_MAX:
        problemas.append(f"ET_WIFI_SENHA: de {SENHA_MIN} a {SENHA_MAX} caracteres, ou vazia para rede aberta "
                         f"(tem {n_senha})")

    # Endereço do backend
    porta_txt = v.get("ET_PORTA", "") or str(PORTA_PADRAO)
    if not re.fullmatch(r"\d{1,5}", porta_txt) or not 1 <= int(porta_txt) <= 65535:
        problemas.append(f"ET_PORTA={porta_txt!r}: use um numero de 1 a 65535")
    url_env = v.get("ET_BACKEND_URL", "")
    ip = v.get("ET_IP_DO_PC", "")
    url, origem = "", "sem URL"
    if url_env:
        if not re.match(r"^https?://[^/\s]", url_env):
            problemas.append("ET_BACKEND_URL: precisa comecar com http:// ou https:// e ter o endereco")
        url, origem = url_env, "ET_BACKEND_URL"
    elif ssid:
        if ip and not re.fullmatch(r"[A-Za-z0-9.\-]+", ip):
            problemas.append(f"ET_IP_DO_PC={ip!r}: so o IP ou o nome do PC (ex.: 192.168.0.10), sem http:// nem porta")
        if not ip:
            if ip_detectado:
                ip = ip_detectado
                origem = f"ET_IP_DO_PC vazio: usando o IP deste PC, {ip}"
            else:
                problemas.append("ET_IP_DO_PC vazio e nao achei o IP deste PC: preencha ET_IP_DO_PC no .env")
        else:
            origem = "ET_IP_DO_PC + ET_PORTA"
        if ip:
            url = f"http://{ip}:{porta_txt}{ROTA_LEITURAS}"

    # Limites do medidor
    limites: dict[str, tuple[int, Limite, str]] = {}
    for limite in LIMITES:
        texto = v.get(limite.variavel, "")
        if not texto:
            continue
        try:
            limites[limite.macro] = (_numero(limite, texto), limite, texto)
        except ErroDeConfiguracao as e:
            problemas.extend(e.problemas)
    fmin, fmax = limites.get("CFG_FREQ_MIN_DHZ"), limites.get("CFG_FREQ_MAX_DHZ")
    if fmin and fmax and fmin[0] >= fmax[0]:
        problemas.append("ET_FREQ_MIN_HZ precisa ser menor que ET_FREQ_MAX_HZ")

    if problemas:
        raise ErroDeConfiguracao(problemas)
    return Configuracao(ssid=ssid, senha=senha, url=url, origem_url=origem, limites=limites, avisos=tuple(avisos))


# -------------------------------------------------------------- header --

def literal_c(texto: str) -> str:
    """Texto -> literal de string em C. Fora do ASCII visível vira escape octal de 3 dígitos
    (UTF-8 byte a byte), que nunca "come" o caractere seguinte como o \\x faria."""
    partes = []
    for b in texto.encode("utf-8"):
        c = chr(b)
        if c in '"\\?':
            partes.append("\\" + c)
        elif 0x20 <= b < 0x7F:
            partes.append(c)
        else:
            partes.append(f"\\{b:03o}")
    return '"' + "".join(partes) + '"'


def header(cfg: Configuracao | None, origem: str) -> str:
    """Texto do et_env.h. cfg None = sem .env (rede desligada e todos os padrões)."""
    linhas = [
        "/*",
        " * GERADO por tools/env_pio.py a partir do .env - NAO edite nem versione",
        " * (tem a senha do Wi-Fi). Mude o .env e compile de novo.",
        f" * Origem: {origem}",
        " */",
        "#ifndef ET_ENV_H",
        "#define ET_ENV_H",
        "",
    ]
    if cfg is None:
        linhas += ["/* Sem .env: rede desligada e os limites padrao de energy_config.h. */", ""]
    else:
        linhas += [
            f"#define ET_WIFI_SSID      {literal_c(cfg.ssid)}",
            f"#define ET_WIFI_PASSWORD  {literal_c(cfg.senha)}",
            f"#define ET_BACKEND_URL    {literal_c(cfg.url)}",
            "",
        ]
        for macro, (valor, limite, texto) in cfg.limites.items():
            linhas.append(f"#define {macro:<24} {valor}{limite.sufixo}   /* {limite.variavel}={texto} */")
        if cfg.limites:
            linhas.append("")
    linhas += ["#endif /* ET_ENV_H */", ""]
    return "\n".join(linhas)


def resumo(cfg: Configuracao | None) -> list[str]:
    """Linhas para o console do build (sem a senha)."""
    if cfg is None:
        return ["sem .env: rede desligada e limites padrao (copie o .env.example para .env)"]
    linhas = []
    if cfg.ssid:
        senha = f"senha com {len(cfg.senha)} caracteres" if cfg.senha else "rede aberta"
        linhas.append(f"Wi-Fi: {cfg.ssid!r} ({senha})")
        linhas.append(f"backend: {cfg.url} ({cfg.origem_url})")
    else:
        linhas.append("Wi-Fi: ET_WIFI_SSID vazio, a placa roda sem rede")
    if cfg.limites:
        linhas.append("limites do .env: " + ", ".join(f"{l.variavel}={t}" for _, l, t in cfg.limites.values()))
    else:
        linhas.append("limites: os padroes do firmware")
    return linhas + [f"aviso: {a}" for a in cfg.avisos]


def gerar(caminho_env: Path, ambiente: dict[str, str] | None = None,
          ip_detectado: str | None = None) -> tuple[str, list[str]]:
    """Lê o .env (se existir), aplica por cima as variáveis ET_* do ambiente e devolve
    (texto do header, linhas do resumo). Levanta ErroDeConfiguracao se algo não serve."""
    ambiente = {k: v for k, v in (ambiente or {}).items() if k in VARIAVEIS_CONHECIDAS}
    if caminho_env.is_file():
        valores = ler_env(caminho_env.read_text(encoding="utf-8"))
        origem = str(caminho_env)
    elif ambiente:
        valores, origem = {}, "variaveis de ambiente (sem .env)"
    else:
        return header(None, "sem .env"), resumo(None)
    valores.update(ambiente)   # como no backend e no docker compose: o ambiente vale sobre o .env
    cfg = montar(valores, ip_detectado)
    return header(cfg, origem), resumo(cfg)


def _escrever(texto: str, saida) -> None:
    saida.buffer.write(texto.encode(saida.encoding or "utf-8", errors="backslashreplace"))
    saida.flush()


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description="Gera o et_env.h da placa a partir do .env")
    p.add_argument("--env", required=True, help="caminho do .env")
    p.add_argument("--ip-detectado", help="IP a usar quando ET_IP_DO_PC estiver vazio")
    p.add_argument("--sem-ambiente", action="store_true", help="ignora as variaveis ET_* do ambiente")
    args = p.parse_args(argv)
    try:
        texto, linhas = gerar(Path(args.env), {} if args.sem_ambiente else dict(os.environ), args.ip_detectado)
    except ErroDeConfiguracao as e:
        _escrever("".join(f"erro no .env: {x}\n" for x in e.problemas), sys.stderr)
        return 1
    _escrever("".join(f"{x}\n" for x in linhas), sys.stderr)
    _escrever(texto, sys.stdout)
    return 0


if __name__ == "__main__":
    sys.exit(main())

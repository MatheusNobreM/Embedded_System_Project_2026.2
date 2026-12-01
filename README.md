# EnergyTrack

Medidor de consumo de energia: um ESP32 com o sensor PZEM-004T mede e
processa o consumo na placa e manda os dados pelo Wi-Fi a um backend, que
guarda o histórico e serve a API para o app.

| Parte | Pasta | Detalhes |
|---|---|---|
| Firmware da placa (ESP32 + PlatformIO) | `energytrack-fw-3.2/` | [energytrack-fw-3.2/README.md](energytrack-fw-3.2/README.md) |
| Backend (FastAPI + SQLite) | `backend/` | [backend/README.md](backend/README.md) |
| App | outro repositório | usa a API do backend |

## Do clone ao sistema rodando

### 1. Configure o `.env` (uma vez)

Toda a configuração fica num arquivo só, o `.env` na raiz: Wi-Fi da placa, IP
do PC, porta do backend e os limites do medidor. Copie o modelo:

```powershell
Copy-Item .env.example .env       # Windows (PowerShell)
```

```bash
cp .env.example .env              # Linux, macOS ou Git Bash
```

E preencha pelo menos:

```ini
ET_WIFI_SSID=NomeDaRede           # rede de 2,4 GHz (o hotspot do celular serve)
ET_WIFI_SENHA=senhaDaRede
ET_IP_DO_PC=192.168.0.10          # IP do PC que roda o backend (veja com ipconfig)
ET_PORTA=8080
```

O `.env` não vai para o git (tem a senha). Cada variável está explicada no
[`.env.example`](.env.example), inclusive os limites do medidor (meta diária,
limite de potência, tensão 127/220 V...).

### 2. Suba o backend

Escolha **uma** das duas formas (não rode as duas na mesma porta):

```bash
# Com Docker (só precisa do Docker Desktop), na raiz:
docker compose up --build

# Ou com uv (https://docs.astral.sh/uv/), dentro de backend/:
cd backend
uv run energytrack-backend
```

Os dois sobem na `ET_PORTA` do `.env` e mostram a URL que a placa vai usar.
Se aparecer um `AVISO`, a placa não vai chegar ao backend (porta diferente ou
IP do PC mudou): corrija o `.env`. No Windows, libere o Docker Desktop (ou o
Python) no firewall quando ele perguntar.

### 3. Grave a placa

Com o [PlatformIO](https://platformio.org/) (extensão do VS Code ou `pio` no
terminal), dentro de `energytrack-fw-3.2/`:

```bash
pio run -e energytrack_fw -t upload -t monitor
```

O build lê o mesmo `.env` e mostra o que usou (`[.env] Wi-Fi: ...`,
`[.env] backend: http://...`). **Mudou o `.env`? Grave a placa de novo.** A
cada 5 s a placa manda uma leitura e o backend mostra uma linha por leitura.

### 4. Conecte o app

O app chama a API em `http://<ET_IP_DO_PC>:<ET_PORTA>`, por exemplo
`http://192.168.0.10:8080/api/dispositivos`. A documentação interativa fica
em `http://localhost:<ET_PORTA>/docs`, e as rotas estão no
[README do backend](backend/README.md#api). O PC, a placa e o celular ou PC
do app precisam estar na **mesma rede**.

## Testes

Na raiz, com `node` (20 ou mais), `gcc`, `uv` e Python no PATH:

```bash
node --test "energytrack-fw-3.2/test/spec/*.spec.test.mjs" "backend/tests/*.spec.test.mjs"
```

O teste de compilação usa o PlatformIO, e o do Docker precisa do Docker
rodando. Os testes não leem o seu `.env`.

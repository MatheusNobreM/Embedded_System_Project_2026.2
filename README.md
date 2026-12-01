# ⚡ EnergyTrack — Monitoramento de Consumo de Energia Elétrica

![ESP32](https://img.shields.io/badge/Hardware-ESP32-red)
![FreeRTOS](https://img.shields.io/badge/RTOS-FreeRTOS-green)
![Python](https://img.shields.io/badge/Backend-FastAPI-009688)
![Kotlin](https://img.shields.io/badge/Android-Kotlin-7F52FF)

## Sobre o projeto

O **EnergyTrack** é um sistema embarcado de monitoramento de consumo de energia, desenvolvido no contexto da disciplina de Sistemas Embarcados do curso de Engenharia da Computação da Universidade Federal do Ceará (UFC), Campus Quixadá, no semestre 2026.2.

O sistema integra um ESP32, um módulo medidor PZEM-004T v3, um backend e um aplicativo Android, permitindo acompanhar o consumo de uma carga elétrica. Uma lâmpada é utilizada como carga de demonstração do protótipo.

## Objetivos

- Monitorar grandezas elétricas de uma carga.
- Integrar a aquisição de dados embarcada a uma aplicação móvel.
- Aplicar conceitos de comunicação serial, sistemas de tempo real e Internet das Coisas (IoT).
- Facilitar a visualização e compreensão do consumo de energia.

## Arquitetura

```mermaid
flowchart LR
    A[Lâmpada / carga] --- B[PZEM-004T v3 + TC]
    B -->|UART / Modbus RTU| C[ESP32 / FreeRTOS]
    C -->|Rede Wi-Fi| D[Backend FastAPI]
    D -->|API REST| E[Aplicativo Android]
```

O sensor realiza a medição elétrica; o ESP32 recebe e processa os dados; o backend disponibiliza as informações para o aplicativo Android.

## Hardware

| Componente | Função |
|---|---|
| ESP32 DevKit | Aquisição, processamento e comunicação |
| PZEM-004T v3 | Medição de grandezas elétricas |
| Transformador de corrente (TC) | Medição de corrente da carga |
| Lâmpada e soquete | Carga de demonstração |
| Fonte USB | Alimentação do ESP32 |

A interface UART2 utiliza GPIO17 (TX) e GPIO16 (RX), conforme a configuração conhecida do protótipo. Confirmar a pinagem e os níveis elétricos na revisão final do firmware.

> **Segurança:** o PZEM e a carga envolvem tensão de rede elétrica. A montagem deve ser realizada com a alimentação desligada, proteção adequada, isolamento e supervisão de pessoa qualificada. Este README não substitui um esquema elétrico validado.

## Grandezas elétricas

O PZEM-004T v3 permite medir:

- Tensão (V);
- Corrente (A);
- Potência ativa (W);
- Energia acumulada (kWh);
- Frequência (Hz);
- Fator de potência.

A disponibilidade de cada grandeza no aplicativo depende da implementação da API e da interface.

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Firmware | ESP-IDF, FreeRTOS, PlatformIO |
| Comunicação com sensor | UART / Modbus RTU |
| Comunicação em rede | Wi-Fi |
| Backend | Python, FastAPI |
| Aplicativo | Android, Kotlin |
| Versionamento | Git e GitHub |

## Instalação e execução

### 1. Obter o código

```bash
git clone https://github.com/MatheusNobreM/Embedded_System_Project_2026.2.git

cd Embedded_System_Project_2026.2
```

### 2. Configurar as variáveis de ambiente

Antes de executar o projeto, crie o arquivo `.env` na raiz do repositório.

**Linux, macOS ou Git Bash:**

```bash
cp .env.example .env
```

**Windows (PowerShell):**

```powershell
Copy-Item .env.example .env
```

Edite o arquivo `.env` e configure as variáveis necessárias.

#### Principais configurações

| Variável | Descrição |
|---|---|
| `ET_WIFI_SSID` | Nome da rede Wi-Fi de 2,4 GHz |
| `ET_WIFI_SENHA` | Senha da rede Wi-Fi |
| `ET_IP_DO_PC` | IP do computador que executa o backend |
| `ET_PORTA` | Porta HTTP do backend |
| `ET_BACKEND_URL` | URL completa do backend (opcional) |
| `ET_BANCO` | Caminho do banco SQLite (opcional) |

#### Configurações adicionais

O arquivo `.env` também permite configurar parâmetros relacionados ao monitoramento:

- Tensão nominal da rede;
- Frequência mínima e máxima;
- Fator de potência mínimo;
- Quantidade de leituras para acionamento de alertas;
- Limites de potência;
- Detecção de falhas do sensor;
- Meta diária de consumo;
- Projeção de consumo;
- Intervalos de leitura e tratamento de lacunas.

Os parâmetros opcionais comentados utilizam os valores padrão definidos no firmware.

> **Importante:** o arquivo `.env` contém credenciais e configurações locais. Ele não deve ser enviado ao GitHub. Utilize o `.env.example` para disponibilizar apenas um modelo de configuração sem informações privadas.

#### Onde as variáveis são utilizadas

- **Placa ESP32:** o build do PlatformIO (`pio run`) lê o `.env` e grava os valores no firmware. Caso o arquivo seja alterado, é necessário compilar e gravar a placa novamente.
- **Backend:** utilizado na execução de `uv run energytrack-backend`, dentro da pasta `backend/`.
- **Docker:** utilizado na execução de `docker compose up`, na raiz do repositório.
- **Backend de teste:** utilizado pelo script `node tools/backend-teste.mjs`, dentro de `energytrack-fw-3.2/`.

### 3. Executar o backend

Acesse a pasta do backend:

```bash
cd backend
```

Execute o serviço:

```bash
uv run energytrack-backend
```

O backend disponibiliza a API para receber e fornecer as medições realizadas pelo ESP32.

Para execução por Docker, utilize:

```bash
docker compose up --build
```

### 4. Executar o firmware

Na raiz do projeto, compile o firmware utilizando o PlatformIO:

```bash
pio run
```

Após a compilação, grave o firmware na placa ESP32:

```bash
pio run --target upload
```

Verifique a comunicação serial para acompanhar o funcionamento do dispositivo:

```bash
pio device monitor
```

> Consulte a configuração do ambiente PlatformIO e os ambientes disponíveis no arquivo `platformio.ini` antes de executar os comandos.

### 5. Executar o aplicativo Android

Abra o projeto no Android Studio, sincronize as dependências Gradle e configure a URL do backend com o IP acessível do computador servidor.

Execute o aplicativo em um dispositivo Android ou emulador.

Para os testes em rede local, confirme a conectividade entre ESP32, servidor e aplicativo. Não publique senhas ou credenciais no repositório.

## Validação do protótipo

A demonstração utiliza uma lâmpada como carga. O roteiro de validação contempla:

- Comunicação entre ESP32 e PZEM.
- Recepção das medições pelo backend.
- Visualização dos dados no aplicativo.
- Comparação das leituras com a carga desligada e ligada.
- Verificação do comportamento diante de interrupções de comunicação.

Os resultados, registros e evidências devem ser adicionados à documentação após a execução dos testes.

## Documentação complementar

Documentos previstos para a entrega final, na pasta `docs/`:

| Arquivo | Descrição |
|---|---|
| `arquitetura.md` | Arquitetura e fluxo de dados |
| `hardware.md` | Componentes, pinagem, esquema elétrico e segurança |
| `firmware.md` | Organização do código, tarefas FreeRTOS e comunicação |
| `backend.md` | Endpoints, formatos de dados e tratamento de erros |
| `aplicativo.md` | Telas, integração e utilização |
| `instalacao.md` | Configuração e reprodução do protótipo |
| `testes.md` | Procedimentos, resultados e evidências |
| `requisitos.md` | Requisitos funcionais e não funcionais |

## Limitações e trabalhos futuros

O protótipo tem finalidade acadêmica e não substitui instrumentos certificados de medição elétrica.

Possíveis evoluções incluem monitoramento de múltiplas cargas, histórico de consumo, estimativa de custos e alertas de consumo, conforme os recursos já implementados ou planejados pela equipe.

## Equipe

Projeto desenvolvido por estudantes de Engenharia da Computação da UFC — Campus Quixadá.

- Ana Beatriz Leite Damascena
- Maria Eduarda Almeida Rodrigues
- Matheus Moreira Nobre
- Nathalia de Oliveira Lima

**Disciplina:** Sistemas Embarcados — 2026.2

## Referências técnicas

- [ESP-IDF](https://docs.espressif.com/projects/esp-idf/)
- [FreeRTOS](https://www.freertos.org/)
- [PlatformIO](https://docs.platformio.org/)
- [FastAPI](https://fastapi.tiangolo.com/)
- [Android Developers](https://developer.android.com/)

---

**Observação:** adicionar à documentação o manual técnico correspondente à variante exata do PZEM-004T utilizada no protótipo.

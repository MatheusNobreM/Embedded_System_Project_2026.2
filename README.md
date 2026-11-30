# ⚡ EnergyTrack — Monitoramento de Consumo de Energia Elétrica

![ESP32](https://img.shields.io/badge/Hardware-ESP32-red)
![FreeRTOS](https://img.shields.io/badge/RTOS-FreeRTOS-green)
![Python](https://img.shields.io/badge/Backend-FastAPI-009688)
![Kotlin](https://img.shields.io/badge/Android-Kotlin-7F52FF)

## Sobre o projeto

O EnergyTrack é um sistema embarcado de monitoramento de grandezas elétricas, desenvolvido no contexto da disciplina de Sistemas Embarcados do curso de Engenharia da Computação da Universidade Federal do Ceará (UFC), Campus Quixadá, no semestre 2026.2.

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

O PZEM-004T v3 permite medir tensão (V), corrente (A), potência ativa (W), energia acumulada (kWh), frequência (Hz) e fator de potência. A disponibilidade de cada grandeza no aplicativo depende da implementação da API e da interface.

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

Utilize a branch que contém a versão integrada do projeto.

### 2. Firmware

Abra a pasta que contém o arquivo `platformio.ini` no VS Code com PlatformIO. Configure as credenciais Wi-Fi e o endereço do backend conforme o código. Com o ESP32 conectado por USB, execute no diretório do firmware:

```bash
pio run
pio run -t upload
pio device monitor
```

### 3. Backend

No diretório do backend, crie um ambiente virtual Python e instale as dependências declaradas pelo projeto.

```bash
python3 -m venv .venv
source .venv/bin/activate
```

Caso exista `requirements.txt`, execute `pip install -r requirements.txt`. Inicie a aplicação FastAPI com o módulo ASGI definido no código, usando o host `0.0.0.0` e a porta `8000`. Por exemplo, se o módulo for `main.py` e a instância se chamar `app`:

```bash
uvicorn main:app --host 0.0.0.0 --port 8000
```

A documentação interativa padrão do FastAPI pode ser acessada em `http://localhost:8000/docs`, se habilitada.

### 4. Aplicativo Android

Abra o projeto no Android Studio, sincronize as dependências Gradle e configure a URL do backend com o IP acessível do computador servidor. Execute o aplicativo em um dispositivo Android ou emulador.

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

- `arquitetura.md`: arquitetura e fluxo de dados.
- `hardware.md`: componentes, pinagem, esquema elétrico e segurança.
- `firmware.md`: organização do código, tarefas FreeRTOS e comunicação.
- `backend.md`: endpoints, formatos de dados e tratamento de erros.
- `aplicativo.md`: telas, integração e utilização.
- `instalacao.md`: configuração e reprodução do protótipo.
- `testes.md`: procedimentos, resultados e evidências.
- `requisitos.md`: requisitos funcionais e não funcionais.

## Limitações e trabalhos futuros

O protótipo tem finalidade acadêmica e não substitui instrumentos certificados de medição elétrica. Possíveis evoluções incluem monitoramento de múltiplas cargas, histórico de consumo, estimativa de custos e alertas de consumo, conforme os recursos já implementados ou planejados pela equipe.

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

Adicionar o manual da variante exata do PZEM-004T utilizada no protótipo.

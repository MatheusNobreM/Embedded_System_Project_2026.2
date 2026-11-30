# Manual de instalação e execução

## Pré-requisitos
Git, VS Code/PlatformIO, Python com venv, Android Studio, SDK Android, ESP32 e montagem elétrica previamente validada. Registrar versões efetivamente testadas; Python 3.13 foi utilizado no desenvolvimento anterior.

## 1. Obter código
```bash
git clone https://github.com/MatheusNobreM/Embedded_System_Project_2026.2.git
cd Embedded_System_Project_2026.2
git branch -a
git switch esp-32
```
A branch `esp-32` existe; confirme com a equipe se é a versão integrada que inclui o aplicativo. Localize os diretórios reais antes de executar:
```bash
find . -name platformio.ini -o -name requirements.txt -o -name gradlew
```

## 2. Backend
Consulte [backend.md](backend.md). Inicie o serviço antes do ESP32 e do aplicativo. No Linux, `hostname -I` ajuda a identificar os endereços do host. Selecione o IP da rede compartilhada e teste `http://IP_DO_SERVIDOR:8000/docs` se habilitado.

## 3. Firmware
Abra a pasta com `platformio.ini`, configure Wi-Fi e endereço do backend de acordo com o código. Execute `pio run`, `pio run -t upload` e `pio device monitor`. Consulte [firmware.md](firmware.md).

## 4. Android
Abra o projeto Android no Android Studio, sincronize Gradle, configure URL e execute em dispositivo físico ou emulador. Consulte [aplicativo.md](aplicativo.md).

## 5. Validação integrada
Com montagem protegida e autorizada, execute os testes de [testes.md](testes.md). Não faça conexões físicas energizadas.

## Solução de problemas
| Sintoma | Verificação |
|---|---|
| ESP32 não grava | Cabo de dados, porta e permissões |
| Sensor não responde | Configuração UART, compatibilidade da interface e montagem desenergizada |
| API inacessível | IP, porta, firewall, rede e processo do servidor |
| Android não exibe dados | URL, conectividade, contrato JSON e logs |
| Erro de fuso horário Python | Conferir traceback e dependências de timezone do ambiente |

## Encerramento
Desenergizar a carga por meio apropriado, interromper o monitor serial e o backend com Ctrl+C e fechar o aplicativo. Não manusear a parte elétrica até confirmar condição segura.

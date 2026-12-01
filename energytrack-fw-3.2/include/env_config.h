/**
 * @file env_config.h
 * @brief O que vem do .env da raiz do repositório (fonte única da configuração).
 *
 * Antes de cada build, tools/env_pio.py (extra_script do platformio.ini) lê o
 * .env e grava config-gerada/et_env.h, que só o build do ESP-IDF enxerga
 * (src/CMakeLists.txt). Ele traz:
 *   - ET_WIFI_SSID, ET_WIFI_PASSWORD e ET_BACKEND_URL (a rede da placa);
 *   - os CFG_* que o .env muda (energy_config.h fica com os padrões do resto).
 *
 * Sem o header (testes em C no PC, build sem o PlatformIO) valem os padrões:
 * rede desligada e os limites de energy_config.h. Mudou o .env? Compile e
 * grave de novo: a placa não lê o arquivo em tempo de execução.
 */
#ifndef ENV_CONFIG_H
#define ENV_CONFIG_H

#if defined(__has_include)
#if __has_include("et_env.h")
#include "et_env.h"
#endif
#endif

/* Vazios = rede desligada; o relatório mostra o motivo (telemetry_check_config). */
#ifndef ET_WIFI_SSID
#define ET_WIFI_SSID      ""
#endif
#ifndef ET_WIFI_PASSWORD
#define ET_WIFI_PASSWORD  ""
#endif
#ifndef ET_BACKEND_URL
#define ET_BACKEND_URL    ""
#endif

#endif /* ENV_CONFIG_H */

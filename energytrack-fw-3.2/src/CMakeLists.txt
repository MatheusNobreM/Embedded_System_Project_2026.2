# Componente principal do EnergyTrack (ESP-IDF).
#
# ET_APP escolhe o firmware (platformio.ini, board_build.cmake_extra_args):
#   energytrack -> WPS 3.1, aquisição e processamento em tempo real, e a
#                  telemetria pelo Wi-Fi (tarefa net no núcleo 0)
#   selftest    -> WPS 3.2, self-test do PZEM, LED e log serial (sem rede)
# Wi-Fi, URL do backend e limites do medidor vêm do .env da raiz (include/env_config.h).
if(NOT DEFINED ET_APP)
    set(ET_APP energytrack)
endif()

set(ET_HAL_COMMON
    hal/board_init.c
    hal/pzem_link.c
    hal/pzem_modbus.c
)
set(ET_REQUIRES esp_driver_uart esp_driver_gpio esp_driver_gptimer esp_timer freertos)

if(ET_APP STREQUAL "energytrack")
    set(ET_SRCS
        ../app/energytrack_main.c
        ${ET_HAL_COMMON}
        hal/acq_timer.c
        hal/http_post.c
        hal/wifi_link.c
        proc/energy.c
        proc/goal.c
        proc/anomaly.c
        proc/processing.c
        proc/telemetry.c
        rt/rt_monitor.c
        rt/rt_tasks.c
    )
    # Rede: Wi-Fi, pilha TCP/IP, cliente HTTP e o pacote de certificados (https://).
    list(APPEND ET_REQUIRES esp_wifi esp_netif esp_event esp_http_client mbedtls)
elseif(ET_APP STREQUAL "selftest")
    set(ET_SRCS
        ../app/selftest_main.c
        ${ET_HAL_COMMON}
    )
else()
    message(FATAL_ERROR "ET_APP deve ser 'energytrack' ou 'selftest' (veio '${ET_APP}')")
endif()

idf_component_register(
    SRCS ${ET_SRCS}
    INCLUDE_DIRS ../include hal proc rt
    REQUIRES ${ET_REQUIRES}
)

# Configuração do .env: tools/env_pio.py (extra_script do platformio.ini) grava
# config-gerada/et_env.h antes do build. Só este componente vê a pasta: os
# testes em C no PC não a enxergam e ficam com os padrões de energy_config.h.
set(ET_ENV_DIR ${CMAKE_CURRENT_LIST_DIR}/../config-gerada)
file(MAKE_DIRECTORY ${ET_ENV_DIR})
target_include_directories(${COMPONENT_LIB} PRIVATE ${ET_ENV_DIR})

# Avisos rigorosos só nos fontes do projeto: o ESP-IDF compila junto, mas não é nosso.
target_compile_options(${COMPONENT_LIB} PRIVATE -Wall -Wextra)

# ET_DEMO=1 (ambiente energytrack_demo): limites reduzidos para a bancada de
# lâmpadas; os valores ficam no fim de include/energy_config.h.
if(ET_DEMO)
    target_compile_definitions(${COMPONENT_LIB} PRIVATE ET_DEMO=1)
endif()

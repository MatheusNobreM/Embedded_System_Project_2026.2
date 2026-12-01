/**
 * @file energy_config.h
 * @brief Metas e limiares do processamento local (padrões do firmware).
 *
 * Quem ajusta é o .env da raiz do repositório (ET_META_DIARIA_WH,
 * ET_LIMITE_POTENCIA_W, ...; veja o .env.example): o build converte cada
 * valor para a unidade interna e o entrega pelo env_config.h. Aqui ficam os
 * padrões, usados quando a variável do .env está vazia ou ausente. A ordem é:
 *   1. o .env (header gerado no build);
 *   2. o perfil de demonstração (pio run -e energytrack_demo), mais abaixo;
 *   3. os padrões deste arquivo.
 * Unidades seguem o PZEM: tensão em dV (0,1 V), frequência em dHz (0,1 Hz),
 * potência em dW (0,1 W), fator de potência em centésimos e energia em mWh.
 */
#ifndef ENERGY_CONFIG_H
#define ENERGY_CONFIG_H

#include "env_config.h"   /* os CFG_* que o .env define valem sobre tudo abaixo */

/* ------------------------------------------------------------------------- */
/* Perfil de demonstração (pio run -e energytrack_demo)                      */
/* ------------------------------------------------------------------------- */
/*
 * Mesmo firmware, com limites que uma bancada só de lâmpadas alcança em
 * poucos minutos: um LED (~9 W) e uma halógena de 60-100 W. Vale sobre os
 * padrões, mas não sobre o .env; fora do energytrack_demo não muda nada.
 */
#if defined(ET_DEMO) && ET_DEMO
#ifndef CFG_PF_MIN_POWER_DW
#define CFG_PF_MIN_POWER_DW          50      /* FP avaliado a partir de 5 W: o LED já entra */
#endif
#ifndef CFG_SPIKE_WARMUP
#define CFG_SPIKE_WARMUP             10      /* linha de base em 10 s */
#endif
#ifndef CFG_SPIKE_MIN_STEP_DW
#define CFG_SPIKE_MIN_STEP_DW        300     /* salto mínimo de 30 W: ligar a halógena */
#endif
#ifndef CFG_DAY_LENGTH_S
#define CFG_DAY_LENGTH_S             3600u   /* "dia" de 1 h (cabe na apresentação) */
#endif
#ifndef CFG_DAILY_GOAL_MWH
#define CFG_DAILY_GOAL_MWH           5000u   /* meta: 5 Wh (~5 min de halógena de 60 W) */
#endif
#ifndef CFG_GOAL_MIN_ELAPSED_S
#define CFG_GOAL_MIN_ELAPSED_S       60u     /* projeção depois de 1 min */
#endif
#ifndef CFG_POWER_LIMIT_DW
#define CFG_POWER_LIMIT_DW           400u    /* limite: 40 W ... */
#endif
#ifndef CFG_POWER_HOLD_S
#define CFG_POWER_HOLD_S             5u      /* ... por 5 s seguidos */
#endif
#endif

/* ------------------------------------------------------------------------- */
/* Rede — faixas de tensão do PRODIST Módulo 8 (ANEEL)                       */
/* ------------------------------------------------------------------------- */
#ifndef CFG_NOMINAL_VOLTAGE
#define CFG_NOMINAL_VOLTAGE          220     /* 220 (sistema 380/220 V) ou 127 (220/127 V) */
#endif

/* As faixas derivam da tensão nominal (não são ajustáveis uma a uma). */
#if CFG_NOMINAL_VOLTAGE == 220
#define CFG_V_ADEQUATE_MIN_DV        2020    /* adequada: 202 <= V <= 231 */
#define CFG_V_ADEQUATE_MAX_DV        2310
#define CFG_V_PRECARIOUS_MIN_DV      1910    /* precária: 191-202 / 231-233; crítica fora */
#define CFG_V_PRECARIOUS_MAX_DV      2330
#elif CFG_NOMINAL_VOLTAGE == 127
#define CFG_V_ADEQUATE_MIN_DV        1170    /* adequada: 117 <= V <= 133 */
#define CFG_V_ADEQUATE_MAX_DV        1330
#define CFG_V_PRECARIOUS_MIN_DV      1100    /* precária: 110-117 / 133-135; crítica fora */
#define CFG_V_PRECARIOUS_MAX_DV      1350
#else
#error "CFG_NOMINAL_VOLTAGE deve ser 220 ou 127 (ET_TENSAO_NOMINAL no .env)"
#endif

#ifndef CFG_FREQ_MIN_DHZ
#define CFG_FREQ_MIN_DHZ             595     /* 59,5 Hz */
#endif
#ifndef CFG_FREQ_MAX_DHZ
#define CFG_FREQ_MAX_DHZ             605     /* 60,5 Hz */
#endif
#if CFG_FREQ_MIN_DHZ >= CFG_FREQ_MAX_DHZ
#error "a frequencia minima precisa ser menor que a maxima (ET_FREQ_MIN_HZ / ET_FREQ_MAX_HZ no .env)"
#endif
#ifndef CFG_PF_MIN_CENTI
#define CFG_PF_MIN_CENTI             92      /* fator de potência de referência da ANEEL */
#endif
#ifndef CFG_PF_MIN_POWER_DW
#define CFG_PF_MIN_POWER_DW          1000    /* só avalia FP com carga >= 100 W */
#endif
#ifndef CFG_ALERT_PERSIST
#define CFG_ALERT_PERSIST            3       /* leituras seguidas para ligar/desligar alertas */
#endif

/* ------------------------------------------------------------------------- */
/* Sensor                                                                    */
/* ------------------------------------------------------------------------- */
#ifndef CFG_SENSOR_FAIL_LIMIT
#define CFG_SENSOR_FAIL_LIMIT        5       /* falhas seguidas -> SENSOR_SEM_RESPOSTA */
#endif

/* ------------------------------------------------------------------------- */
/* Salto de potência atípico                                                 */
/* ------------------------------------------------------------------------- */
#ifndef CFG_SPIKE_WARMUP
#define CFG_SPIKE_WARMUP             30      /* leituras para formar a linha de base */
#endif
#ifndef CFG_SPIKE_K
#define CFG_SPIKE_K                  4       /* múltiplo do desvio típico */
#endif
#ifndef CFG_SPIKE_MIN_STEP_DW
#define CFG_SPIKE_MIN_STEP_DW        10000   /* salto mínimo de 1000 W */
#endif

/* ------------------------------------------------------------------------- */
/* Energia, meta diária e limite de potência                                 */
/* ------------------------------------------------------------------------- */
#ifndef CFG_DAY_LENGTH_S
#define CFG_DAY_LENGTH_S             86400u  /* "dia" de 24 h contado do boot (sem RTC) */
#endif
#ifndef CFG_ENERGY_MAX_GAP_S
#define CFG_ENERGY_MAX_GAP_S         3u      /* lacuna maior usa o contador do PZEM */
#endif
#ifndef CFG_DAILY_GOAL_MWH
#define CFG_DAILY_GOAL_MWH           5000000u /* meta: 5 kWh/dia */
#endif
#ifndef CFG_GOAL_WARN_PCT
#define CFG_GOAL_WARN_PCT            80u     /* ATENCAO a partir de 80% */
#endif
#ifndef CFG_GOAL_MIN_ELAPSED_S
#define CFG_GOAL_MIN_ELAPSED_S       3600u   /* projeção só depois de 1 h de dia */
#endif
#ifndef CFG_POWER_LIMIT_DW
#define CFG_POWER_LIMIT_DW           30000u  /* limite: 3000 W ... */
#endif
#ifndef CFG_POWER_HOLD_S
#define CFG_POWER_HOLD_S             10u     /* ... por 10 s seguidos */
#endif
#ifndef CFG_POWER_CLEAR_PCT
#define CFG_POWER_CLEAR_PCT          95u     /* alerta some abaixo de 95% do limite */
#endif

#endif /* ENERGY_CONFIG_H */

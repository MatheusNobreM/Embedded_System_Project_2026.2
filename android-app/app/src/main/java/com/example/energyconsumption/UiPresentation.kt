package com.example.energyconsumption

/** Formatação de apresentação. Todos os valores de energia recebidos do firmware estão em Wh. */
fun consumoEmKwh(energiaWh: Double?): String {
    if (energiaWh == null || !energiaWh.isFinite()) return "—"
    val kwh = energiaWh.coerceAtLeast(0.0) / 1000.0
    if (kwh > 0.0 && kwh < 0.0000005) return "menos de 0,000001 kWh"
    val casas = when {
        kwh >= 1.0 -> 2
        kwh >= 0.1 -> 3
        kwh >= 0.01 -> 4
        kwh >= 0.001 -> 5
        else -> 6
    }
    return "${decimal(kwh, casas)} kWh"
}

/** A tarifa é uma preferência local (R$/kWh). Não há cálculo de tributos ou bandeiras. */
fun custoEstimado(energiaWh: Double?, tarifa: String): String {
    if (energiaWh == null || !energiaWh.isFinite()) return "—"
    val valorTarifa = tarifa.trim().replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= 0.0 } ?: return "—"
    val custo = energiaWh.coerceAtLeast(0.0) / 1000.0 * valorTarifa
    return if (custo > 0.0 && custo < 0.01) "menos de R$ 0,01" else money(custo)
}

fun estadoConexao(live: LiveReadingDto?): String = when {
    live == null -> "Aguardando conexão"
    !live.online -> "Desconectado"
    !live.sensorOk -> "Conectado, sem corrente"
    else -> "Conectado"
}

fun estadoLampada(ligada: Boolean?): String = when (ligada) {
    true -> "Acesa"
    false -> "Apagada"
    null -> "Não identificado"
}

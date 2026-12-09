package com.example.energyconsumption

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.energyconsumption.ui.theme.BrandGreen
import com.example.energyconsumption.ui.theme.BrandGreenDark
import com.example.energyconsumption.ui.theme.BrandGreenSoft
import com.example.energyconsumption.ui.theme.CardWhite
import com.example.energyconsumption.ui.theme.TextPrimary
import com.example.energyconsumption.ui.theme.TextSecondary

/** Histórico: usa energia.total_wh já presente no JSON, sem criar totais por calendário. */
@Composable
fun HistoricoScreen(registros: List<RegistroTelemetria>, profile: UserProfile,
                   onNavigate: (AppDestination) -> Unit) {
    var detalhesAbertos by rememberSaveable { mutableStateOf(false) }
    val validos = registros.filter { it.energiaSessaoWh != null }
    val ultimo = validos.lastOrNull()
    Scaffold(containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { EnergyBottomNavigationBar(AppDestination.HISTORY, onNavigate) }) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text("Histórico da lâmpada", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = BrandGreenDark)
                Text("Acompanhe como o consumo evoluiu enquanto o dispositivo esteve ligado.",
                    fontSize = 14.sp, color = TextSecondary)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HistorySummary("Consumo desde o último início", consumoEmKwh(ultimo?.energiaSessaoWh), Modifier.weight(1f))
                    HistorySummary("Custo estimado", custoEstimado(ultimo?.energiaSessaoWh, profile.tarifa), Modifier.weight(1f))
                }
            }
            item { ConsumoChart(validos.takeLast(18)) }
            item {
                Text("O gráfico mostra o consumo acumulado desde a inicialização do dispositivo, não o total do mês. Reinicializações podem zerar o valor.",
                    color = TextSecondary, fontSize = 12.sp)
            }
            item {
                Text("Registros recentes", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                TextButton(onClick = { detalhesAbertos = !detalhesAbertos }) {
                    Text(if (detalhesAbertos) "Ocultar detalhes avançados ▲" else "Detalhes avançados ▼")
                }
            }
            if (registros.isEmpty()) {
                item {
                    Surface(color = BrandGreenSoft, shape = RoundedCornerShape(18.dp)) {
                        Text("Ainda não há registros de consumo. Assim que a lâmpada estiver conectada, os dados aparecerão aqui.",
                            color = TextSecondary, modifier = Modifier.padding(18.dp))
                    }
                }
            } else {
                items(registros.takeLast(40).reversed(), key = { it.id }) { registro ->
                    RegistroCard(registro, detalhesAbertos)
                }
            }
        }
    }
}

@Composable
private fun ConsumoChart(dados: List<RegistroTelemetria>) {
    val acumulados = dados.mapNotNull { it.energiaSessaoWh }
    val maxEnergia = (acumulados.maxOrNull() ?: 0.0).coerceAtLeast(0.001)
    Card(shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BarChart, null, tint = BrandGreen)
                Spacer(Modifier.width(9.dp))
                Text("Evolução do consumo (kWh)", fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            if (dados.isEmpty()) {
                Text("Ainda não há medições suficientes para exibir o gráfico.",
                    modifier = Modifier.padding(vertical = 30.dp), color = TextSecondary)
            } else {
                Row(Modifier.fillMaxWidth().height(134.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    dados.forEachIndexed { index, amostra ->
                        val frac = ((amostra.energiaSessaoWh ?: 0.0) / maxEnergia).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.weight(1f).height((4f + 116f * frac).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(if (index == dados.lastIndex) BrandGreen else BrandGreenSoft))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(dados.first().horario.substringAfter(' '), fontSize = 11.sp, color = TextSecondary)
                    Text(dados.last().horario.substringAfter(' '), fontSize = 11.sp, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun HistorySummary(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = CardWhite),
        shape = RoundedCornerShape(17.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = TextSecondary, fontSize = 12.sp)
            Text(value, color = BrandGreenDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RegistroCard(registro: RegistroTelemetria, detalhesAbertos: Boolean) {
    Surface(color = CardWhite, shape = RoundedCornerShape(16.dp), shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(registro.horario, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text("Consumo acumulado", color = TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.width(10.dp))
                Text(consumoEmKwh(registro.energiaSessaoWh),
                    color = BrandGreenDark, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            if (detalhesAbertos) {
                Text("Potência: ${registro.potenciaWatts?.let { "${decimal(it, 1)} W" } ?: "—"} • " +
                    "Corrente: ${registro.correnteAmperes?.let { "${decimal(it, 3)} A" } ?: "—"}",
                    color = TextSecondary, fontSize = 12.sp)
                Text("Contador do PZEM: ${registro.energiaPzemWh?.let { "${decimal(it, 0)} Wh" } ?: "—"}",
                    color = TextSecondary, fontSize = 12.sp)
                if (registro.alertas.isNotEmpty()) {
                    Text("Diagnóstico: ${anomalyDescription(registro.alertas)}",
                        color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        }
    }
}

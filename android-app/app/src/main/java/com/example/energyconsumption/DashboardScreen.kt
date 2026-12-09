package com.example.energyconsumption

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.energyconsumption.ui.theme.BrandGreen
import com.example.energyconsumption.ui.theme.BrandGreenDark
import com.example.energyconsumption.ui.theme.BrandGreenSoft
import com.example.energyconsumption.ui.theme.BrandYellowSoft
import com.example.energyconsumption.ui.theme.CardWhite
import com.example.energyconsumption.ui.theme.TextPrimary
import com.example.energyconsumption.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    profile: UserProfile,
    dashboard: DashboardDados,
    dispositivos: List<Dispositivo>,
    live: LiveReadingDto?,
    onRefresh: () -> Unit,
    connectionError: String?,
    onNavigate: (AppDestination) -> Unit
) {
    var detalhesAbertos by rememberSaveable { mutableStateOf(false) }
    val dispositivo = dispositivos.firstOrNull()
    val conectado = live?.online == true && live.sensorOk
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { EnergyBottomNavigationBar(AppDestination.HOME, onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Olá, ${profile.nome}", fontWeight = FontWeight.Bold, fontSize = 27.sp,
                        color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Acompanhe o consumo da sua lâmpada", color = BrandGreenDark, fontSize = 14.sp)
                }
                Surface(onClick = { onNavigate(AppDestination.PROFILE) }, shape = CircleShape,
                    color = BrandGreen, modifier = Modifier.size(49.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(profile.nome.firstOrNull()?.uppercase() ?: "U", color = Color.White,
                            fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (connectionError != null) {
                Surface(color = BrandYellowSoft, shape = RoundedCornerShape(14.dp)) {
                    Text(connectionError, modifier = Modifier.padding(12.dp), color = TextPrimary, fontSize = 13.sp)
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lightbulb, null, tint = BrandGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(dispositivo?.nome ?: "Minha lâmpada", modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold, fontSize = 19.sp, color = TextPrimary)
                        TextButton(onClick = onRefresh) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Text("Atualizar")
                        }
                    }
                    Text("Consumo no período atual", color = TextSecondary, fontSize = 14.sp)
                    Text(consumoEmKwh(dashboard.energiaPeriodoAtualWh), color = BrandGreenDark,
                        fontWeight = FontWeight.Bold, fontSize = 34.sp)
                    Text("Período de até 24 horas contado a partir da inicialização do dispositivo; não é o mês da conta.",
                        color = TextSecondary, fontSize = 12.sp)
                    Surface(color = BrandGreenSoft.copy(alpha = 0.45f), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Custo estimado neste período", color = TextSecondary, fontSize = 13.sp)
                            Text(custoEstimado(dashboard.energiaPeriodoAtualWh, profile.tarifa),
                                color = BrandGreenDark, fontWeight = FontWeight.Bold, fontSize = 25.sp)
                            Text("Estimativa usando seu preço de energia; não corresponde ao valor final da conta.",
                                color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                    Text("Situação: ${estadoConexao(live)}",
                        color = if (conectado) BrandGreenDark else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (conectado) {
                        Text("Lâmpada: ${estadoLampada(live?.lampadaLigada)}",
                            color = TextSecondary, fontSize = 13.sp)
                    } else {
                        Text("Quando houver uma nova medição, o consumo será atualizado automaticamente.",
                            color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardWhite),
                shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Resumo do acompanhamento", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ResumoCard("Desde o último início", consumoEmKwh(dashboard.energiaDesdeBootWh), Modifier.weight(1f))
                        ResumoCard("Período anterior", consumoEmKwh(dashboard.energiaPeriodoAnteriorWh), Modifier.weight(1f))
                    }
                    Text("Os valores podem reiniciar quando o dispositivo for reiniciado.",
                        color = TextSecondary, fontSize = 12.sp)
                    TextButton(onClick = { onNavigate(AppDestination.HISTORY) }) { Text("Ver evolução do consumo") }
                }
            }
            if (live?.online == true && (live.anomalies.isNotEmpty() || live.powerAlert)) {
                Surface(color = BrandYellowSoft, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Foi detectada uma condição fora do esperado. Veja os detalhes avançados.",
                            fontSize = 13.sp, color = TextPrimary)
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardWhite), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { detalhesAbertos = !detalhesAbertos }) {
                        Text(if (detalhesAbertos) "Ocultar detalhes avançados ▲" else "Detalhes avançados ▼")
                    }
                    if (detalhesAbertos) {
                        Text("Informações técnicas para manutenção e diagnóstico", color = TextSecondary, fontSize = 12.sp)
                        DetalheTecnico("Potência instantânea", formatoTecnico(live?.powerW, 1, "W"))
                        DetalheTecnico("Tensão", formatoTecnico(live?.voltageV, 1, "V"))
                        DetalheTecnico("Corrente", formatoTecnico(live?.currentA, 3, "A"))
                        DetalheTecnico("Frequência", formatoTecnico(live?.frequencyHz, 1, "Hz"))
                        DetalheTecnico("Fator de potência", formatoTecnico(live?.powerFactor, 2, ""))
                        DetalheTecnico("Contador acumulado do PZEM", formatoTecnico(live?.meterEnergyWh, 0, "Wh"))
                        DetalheTecnico("Identificador", live?.deviceId ?: "—")
                        DetalheTecnico("Último envio", live?.ageSeconds?.let { "há $it s" } ?: "—")
                        DetalheTecnico("Sequência / tempo ativo", live?.let { "${it.seq} / ${it.uptimeS} s" } ?: "—")
                        DetalheTecnico("Registros disponíveis", dashboard.quantidadeRegistros.toString())
                        DetalheTecnico("Estado da meta interna", dashboard.metaEstado ?: "—")
                        if (live != null && (live.anomalies.isNotEmpty() || live.powerAlert)) {
                            Text("Diagnóstico: ${anomalyDescription(live.anomalies, live.powerAlert)}",
                                color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun formatoTecnico(valor: Double?, casas: Int, unidade: String): String =
    valor?.let { decimal(it, casas) + if (unidade.isBlank()) "" else " $unidade" } ?: "—"

@Composable
private fun DetalheTecnico(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rotulo, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(valor, color = TextPrimary, fontSize = 12.sp)
    }
}

@Composable
private fun ResumoCard(titulo: String, valor: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = BrandGreenSoft.copy(alpha = 0.42f),
        shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titulo, color = TextSecondary, fontSize = 12.sp)
            Text(valor, color = BrandGreenDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

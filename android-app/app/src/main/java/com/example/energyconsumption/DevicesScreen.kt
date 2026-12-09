package com.example.energyconsumption

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.energyconsumption.ui.theme.BrandGreen
import com.example.energyconsumption.ui.theme.BrandGreenDark
import com.example.energyconsumption.ui.theme.CardWhite
import com.example.energyconsumption.ui.theme.TextPrimary
import com.example.energyconsumption.ui.theme.TextSecondary

@Composable
fun DevicesScreen(
    devices: List<Dispositivo>,
    profile: UserProfile,
    dashboard: DashboardDados?,
    live: LiveReadingDto?,
    onSaveDevice: (Dispositivo) -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    var editing by remember { mutableStateOf<Dispositivo?>(null) }
    var detalhesAbertos by rememberSaveable { mutableStateOf(false) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { EnergyBottomNavigationBar(AppDestination.DEVICES, onNavigate) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Minha lâmpada", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = BrandGreenDark)
            Text("Acompanhe o consumo e o custo estimado de um único dispositivo.",
                fontSize = 14.sp, color = TextSecondary)
            for (device in devices) {
                Card(colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = null,
                                tint = BrandGreen, modifier = Modifier.width(32.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(device.nome, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                Text(device.ambiente, fontSize = 14.sp, color = TextSecondary)
                            }
                        }
                        Text("Consumo no período atual", color = TextSecondary, fontSize = 13.sp)
                        Text(consumoEmKwh(dashboard?.energiaPeriodoAtualWh), color = BrandGreenDark,
                            fontSize = 31.sp, fontWeight = FontWeight.Bold)
                        Text("Custo estimado: ${custoEstimado(dashboard?.energiaPeriodoAtualWh, profile.tarifa)}",
                            fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = BrandGreenDark)
                        Text("Período de até 24 horas desde a inicialização do dispositivo; não é a conta mensal.",
                            color = TextSecondary, fontSize = 12.sp)
                        Text("Situação: ${if (device.isAtivo) estadoConexao(live) else "Desconectado"}",
                            color = if (device.isAtivo && live?.sensorOk == true) BrandGreenDark
                                else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold)
                        if (device.isAtivo && live?.sensorOk == true) {
                            Text("Lâmpada: ${estadoLampada(device.lampadaLigada)}",
                                fontSize = 13.sp, color = TextSecondary)
                        }
                        TextButton(onClick = { onNavigate(AppDestination.HISTORY) }) { Text("Ver gráfico de consumo") }
                        Button(onClick = { editing = device }) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Editar nome e local")
                        }
                        TextButton(onClick = { detalhesAbertos = !detalhesAbertos }) {
                            Text(if (detalhesAbertos) "Ocultar informações do dispositivo ▲"
                                else "Informações do dispositivo ▼")
                        }
                        if (detalhesAbertos) {
                            Text("Dados técnicos para suporte", fontSize = 12.sp, color = TextSecondary)
                            Text("ESP32 DevKit + PZEM-004T v3 + TC PZCT-02 • UART2 GPIO17/16",
                                color = TextSecondary, fontSize = 12.sp)
                            Text("Identificador: ${device.id}", color = TextSecondary, fontSize = 12.sp)
                            Text("Potência: ${device.potenciaAtualWatts?.let { "${decimal(it, 1)} W" } ?: "—"}",
                                color = TextSecondary, fontSize = 12.sp)
                            Text("Contador acumulado do medidor: ${live?.meterEnergyWh?.let { "${decimal(it, 0)} Wh" } ?: "—"}",
                                color = TextSecondary, fontSize = 12.sp)
                            Text("Última sequência: ${device.ultimoSeq ?: "—"}",
                                color = TextSecondary, fontSize = 12.sp)
                            Text("A indicação acesa/apagada é estimada pela potência. O aplicativo não liga nem desliga a lâmpada.",
                                color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (devices.isEmpty()) {
                Text("Nenhuma lâmpada conectada. Verifique a conexão e tente novamente.", color = TextSecondary)
            }
        }
    }
    editing?.let { device ->
        var name by remember(device.id) { mutableStateOf(device.nome) }
        var room by remember(device.id) { mutableStateOf(device.ambiente) }
        var error by remember(device.id) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text("Editar lâmpada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it },
                        label = { Text("Nome da lâmpada") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = room, onValueChange = { room = it },
                        label = { Text("Onde fica?") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (error) Text("Informe nome e local com pelo menos 2 caracteres.",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.trim().length < 2 || room.trim().length < 2) error = true
                    else { onSaveDevice(device.copy(nome = name.trim(), ambiente = room.trim())); editing = null }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } }
        )
    }
}

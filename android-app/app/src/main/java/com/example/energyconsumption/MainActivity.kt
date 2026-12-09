package com.example.energyconsumption

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.energyconsumption.ui.theme.BrandGreen
import com.example.energyconsumption.ui.theme.EnergyConsumptionTheme

private const val ROUTE_LOGIN = "login"
private const val ROUTE_REGISTER = "register"
private const val ROUTE_FORGOT = "forgot"
private const val ROUTE_HOME = "home"
private const val ROUTE_DEVICES = "devices"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_PROFILE = "profile"

// Activity de entrada que inicia a interface Compose do EnergyTrack.
class MainActivity : ComponentActivity() {
    // Inicializa a Activity, aplica o tema e inicia a interface Compose.
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiConfig.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            EnergyConsumptionTheme {
                EnergyTrackApp()
            }
        }
    }
}

// Controla a rota atual, observa o estado do ViewModel e decide qual tela exibir.
@Composable
private fun EnergyTrackApp(viewModel: EnergyViewModel = viewModel()) {
    var route by remember { mutableStateOf(ROUTE_LOGIN) }
    var serverDialogOpen by remember { mutableStateOf(false) }
    val state by viewModel.uiState.collectAsState()
    val dashboard = state.dashboard

    // Converte o destino selecionado na barra inferior para a rota interna do aplicativo.
    fun navigate(destination: AppDestination) {
        route = when (destination) {
            AppDestination.HOME -> ROUTE_HOME
            AppDestination.DEVICES -> ROUTE_DEVICES
            AppDestination.HISTORY -> ROUTE_HISTORY
            AppDestination.PROFILE -> ROUTE_PROFILE
        }
    }

    when (route) {
        ROUTE_LOGIN -> LoginScreen(
            onLoginClick = { email ->
                viewModel.fazerLogin(email)
                route = ROUTE_HOME
            },
            onRegisterClick = { route = ROUTE_REGISTER },
            onForgotPasswordClick = { route = ROUTE_FORGOT }
        )

        ROUTE_REGISTER -> RegisterScreen(
            onRegister = { profile ->
                viewModel.cadastrar(profile)
                route = ROUTE_HOME
            },
            onBack = { route = ROUTE_LOGIN }
        )

        ROUTE_FORGOT -> ForgotPasswordScreen(onBack = { route = ROUTE_LOGIN })

        else -> {
            when {
                state.isLoading -> LoadingScreen()
                state.error != null && dashboard == null -> ErrorScreen(
                    state.error.orEmpty(), viewModel::carregarDados, { serverDialogOpen = true })
                dashboard == null -> LoadingScreen()
                route == ROUTE_HOME -> DashboardScreen(
                    profile = state.profile,
                    dashboard = dashboard,
                    dispositivos = state.dispositivos,
                    live = state.live,
                    onRefresh = viewModel::carregarDados,
                    connectionError = state.error,
                    onNavigate = ::navigate
                )
                route == ROUTE_DEVICES -> DevicesScreen(
                    devices = state.dispositivos,
                    profile = state.profile,
                    dashboard = dashboard,
                    live = state.live,
                    onSaveDevice = viewModel::salvarDispositivo,
                    onNavigate = ::navigate
                )
                route == ROUTE_HISTORY -> HistoricoScreen(
                    registros = state.historico,
                    profile = state.profile,
                    onNavigate = ::navigate
                )
                route == ROUTE_PROFILE -> ProfileScreen(
                    profile = state.profile,
                    onSave = viewModel::atualizarPerfil,
                    onConfigureServer = { serverDialogOpen = true },
                    onLogout = { route = ROUTE_LOGIN },
                    onNavigate = ::navigate
                )
            }
        }
    }
    if (serverDialogOpen) {
        ServerDialog(
            initialUrl = state.apiUrl,
            onDismiss = { serverDialogOpen = false },
            onSave = { url ->
                if (viewModel.configurarServidor(url)) {
                    serverDialogOpen = false
                    true
                } else false
            }
        )
    }
}

// Exibe um indicador enquanto os dados da API estão sendo carregados.
@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = BrandGreen)
    }
}

// Exibe uma mensagem de falha e oferece a ação de tentar carregar novamente.
@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit, onConfigure: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = Color.Red)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Tentar novamente") }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onConfigure) { Text("Conectar dispositivo") }
        }
    }
}


@Composable
private fun ServerDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var validationError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Conectar dispositivo") },
        text = {
            Column {
                Text("Digite o endereço de conexão fornecido na instalação. O celular deve estar na mesma rede do dispositivo.")
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; validationError = false },
                    label = { Text("Endereço de conexão") },
                    placeholder = { Text("http://192.168.1.100:8080/") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                if (validationError) {
                    Text("Endereço inválido. Confira o formato e tente novamente.", color = Color.Red)
                }
            }
        },
        confirmButton = {
            Button(onClick = { validationError = !onSave(url) }) { Text("Conectar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

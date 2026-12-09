package com.example.energyconsumption

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EnergyUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile = UserProfile(),
    val dashboard: DashboardDados? = null,
    val historico: List<RegistroTelemetria> = emptyList(),
    val dispositivos: List<Dispositivo> = emptyList(),
    val live: LiveReadingDto? = null,
    val apiUrl: String = ApiConfig.baseUrl,
    val error: String? = null
)

class EnergyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = EnergyRepository(application)
    private val mutex = Mutex()
    private val _uiState = MutableStateFlow(EnergyUiState(profile = PreferenciasLocais.perfil(application)))
    val uiState: StateFlow<EnergyUiState> = _uiState.asStateFlow()

    init {
        carregarDados()
        viewModelScope.launch {
            while (isActive) {
                delay(3_000)
                refreshFromApi(showLoader = false)
            }
        }
    }

    fun carregarDados() { viewModelScope.launch { refreshFromApi() } }

    fun configurarServidor(url: String): Boolean {
        if (!ApiConfig.save(getApplication(), url)) return false
        _uiState.value = _uiState.value.copy(
            apiUrl = ApiConfig.baseUrl, dashboard = null, live = null,
            dispositivos = emptyList(), historico = emptyList(), error = null
        )
        carregarDados()
        return true
    }

    fun fazerLogin(email: String) {
        val profile = _uiState.value.profile.copy(
            nome = nomeDoEmail(email), email = email.trim()
        )
        PreferenciasLocais.salvarPerfil(getApplication(), profile)
        _uiState.value = _uiState.value.copy(profile = profile)
        carregarDados()
    }

    fun cadastrar(profile: UserProfile) {
        PreferenciasLocais.salvarPerfil(getApplication(), profile)
        _uiState.value = _uiState.value.copy(profile = profile)
        carregarDados()
    }

    fun atualizarPerfil(profile: UserProfile) {
        val tarifa = profile.tarifa.trim().replace(',', '.').toDoubleOrNull()
        if (tarifa == null || !tarifa.isFinite() || tarifa < 0.0) {
            _uiState.value = _uiState.value.copy(error = "Preço da energia inválido. Digite um número maior ou igual a zero.")
            return
        }
        val atualizado = profile.copy(tarifa = decimal(tarifa, 2))
        PreferenciasLocais.salvarPerfil(getApplication(), atualizado)
        _uiState.value = _uiState.value.copy(profile = atualizado, error = null)
        carregarDados()
    }

    fun salvarDispositivo(device: Dispositivo) {
        PreferenciasLocais.salvarLampada(getApplication(), device)
        _uiState.value = _uiState.value.copy(
            dispositivos = _uiState.value.dispositivos.map { it.copy(nome = device.nome, ambiente = device.ambiente) }
        )
        carregarDados()
    }

    private suspend fun refreshFromApi(showLoader: Boolean = true) = mutex.withLock {
        if (showLoader && _uiState.value.dashboard == null) {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        }
        try {
            val snapshot = repository.load(_uiState.value.profile)
            val previous = _uiState.value
            _uiState.value = previous.copy(
                isLoading = false,
                dashboard = snapshot.dashboard.copy(nomeUsuario = previous.profile.nome),
                historico = snapshot.history,
                dispositivos = snapshot.devices,
                live = snapshot.live,
                apiUrl = ApiConfig.baseUrl,
                error = null
            )
        } catch (_: Exception) {
            val previous = _uiState.value
            _uiState.value = previous.copy(
                isLoading = false,
                dashboard = null, historico = emptyList(), live = null,
                dispositivos = emptyList(),
                error = "Não foi possível conectar ao dispositivo. Verifique a conexão ou atualize o endereço nas configurações."
            )
        }
    }

    private fun nomeDoEmail(email: String): String {
        val raw = email.substringBefore('@').replace(Regex("[._-]+"), " ").trim()
        return raw.split(" ").filter { it.isNotBlank() }
            .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
            .ifBlank { "Usuário" }
    }
}

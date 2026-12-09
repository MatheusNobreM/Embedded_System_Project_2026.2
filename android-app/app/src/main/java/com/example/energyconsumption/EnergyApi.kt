package com.example.energyconsumption

import android.content.Context
import com.google.gson.annotations.SerializedName
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Um medidor ESP32/PZEM acompanha apenas a lâmpada da bancada. */
data class Dispositivo(
    val id: String,
    val nome: String,
    val ambiente: String,
    val energiaPeriodoAtualWh: Double?,
    val isAtivo: Boolean,
    val tipo: DeviceType = DeviceType.LIGHT,
    val potenciaAtualWatts: Double? = null,
    val lampadaLigada: Boolean? = null,
    val ultimoSeq: Long? = null
)

data class RegistroTelemetria(
    val id: String,
    val horario: String,
    val potenciaWatts: Double?,
    val correnteAmperes: Double?,
    val energiaPzemWh: Double?,
    val energiaSessaoWh: Double?,
    val alertas: List<String>
)

data class DashboardDados(
    val nomeUsuario: String,
    val mesReferencia: String,
    val energiaDesdeBootWh: Double?,
    val energiaPeriodoAtualWh: Double?,
    val energiaPeriodoAnteriorWh: Double?,
    val custoDesdeBoot: String?,
    val metaEstado: String?,
    val metaUsoPercent: Int?,
    val ultimaAtualizacao: String?,
    val quantidadeRegistros: Int
)

data class UserProfile(
    val nome: String = "Usuário",
    val email: String = "",
    val ambiente: String = "Bancada de testes",
    val tarifa: String = "0,80"
)

/** URL da API do colega: porta 8080. O IP no celular físico é o IP do PC. */
object ApiConfig {
    private const val PREFERENCES = "energytrack_connection"
    private const val SERVER_URL = "server_url"
    private const val DEFAULT_URL = "http://10.0.2.2:8080/" // emulador Android
    var baseUrl: String = DEFAULT_URL
        private set

    fun init(context: Context) {
        baseUrl = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(SERVER_URL, DEFAULT_URL) ?: DEFAULT_URL
    }

    fun save(context: Context, raw: String): Boolean {
        val url = raw.trim().trimEnd('/') + "/"
        val valid = runCatching {
            val parsed = java.net.URI(url)
            (parsed.scheme == "http" || parsed.scheme == "https") &&
                !parsed.host.isNullOrBlank() && parsed.userInfo == null &&
                (parsed.path == "/" || parsed.path.isNullOrBlank()) &&
                parsed.query == null && parsed.fragment == null &&
                parsed.port <= 65535
        }.getOrDefault(false)
        if (!valid) return false
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().putString(SERVER_URL, url).apply()
        baseUrl = url
        return true
    }
}

/** Nome, local e tarifa são preferências do aplicativo; não são enviados à API do colega. */
object PreferenciasLocais {
    private const val ARQUIVO = "energytrack_lamp_preferences"
    private fun pref(ctx: Context) = ctx.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)

    fun nomeLampada(ctx: Context): String = pref(ctx).getString("lamp_name", "Lâmpada monitorada") ?: "Lâmpada monitorada"
    fun ambienteLampada(ctx: Context): String = pref(ctx).getString("lamp_room", "Bancada de testes") ?: "Bancada de testes"
    fun salvarLampada(ctx: Context, dispositivo: Dispositivo) {
        pref(ctx).edit().putString("lamp_name", dispositivo.nome)
            .putString("lamp_room", dispositivo.ambiente)
            .putString("ambiente", dispositivo.ambiente).apply()
    }
    fun perfil(ctx: Context): UserProfile {
        val prefs = pref(ctx)
        return UserProfile(
            nome = prefs.getString("nome", "Usuário") ?: "Usuário",
            email = prefs.getString("email", "") ?: "",
            ambiente = prefs.getString("lamp_room", "Bancada de testes") ?: "Bancada de testes",
            tarifa = prefs.getString("tarifa", "0,80") ?: "0,80"
        )
    }
    fun salvarPerfil(ctx: Context, profile: UserProfile) {
        pref(ctx).edit().putString("nome", profile.nome).putString("email", profile.email)
            .putString("ambiente", profile.ambiente).putString("lamp_room", profile.ambiente)
            .putString("tarifa", profile.tarifa).apply()
    }
}

// Contrato REAL do backend: docs/README.md do colega; JSON preservado em dados.
data class PlacaDto(
    val device: String,
    val leituras: Int,
    @SerializedName("primeira_em") val primeiraEm: String,
    @SerializedName("ultima_em") val ultimaEm: String
)

data class LeituraPzemDto(
    val v: Double, val i: Double, val p: Double, val f: Double, val fp: Double,
    @SerializedName("energia_pzem_wh") val energiaPzemWh: Double
)

data class EnergiaFirmwareDto(
    val dia: Int,
    @SerializedName("dia_wh") val diaWh: Double,
    @SerializedName("anterior_wh") val anteriorWh: Double,
    @SerializedName("total_wh") val totalWh: Double,
    @SerializedName("pmed_w") val potenciaMediaW: Double,
    @SerializedName("lacunas_recuperadas") val lacunasRecuperadas: Int
)

data class MetaFirmwareDto(
    val estado: String,
    @SerializedName("uso_pct") val usoPct: Int,
    @SerializedName("projecao_wh") val projecaoWh: Double,
    @SerializedName("alerta_potencia") val alertaPotencia: Boolean
)

data class PzemContadoresDto(val ok: Long, val falha: Long)

data class TelemetriaFirmwareDto(
    val device: String, val seq: Long,
    @SerializedName("uptime_s") val uptimeS: Long,
    val leitura: LeituraPzemDto?,
    val energia: EnergiaFirmwareDto,
    val meta: MetaFirmwareDto,
    val anomalias: List<String>,
    @SerializedName("tensao_faixa") val tensaoFaixa: String,
    val saltos: Int,
    val pzem: PzemContadoresDto
)

data class LeituraSalvaDto(
    @SerializedName("recebido_em") val recebidoEm: String,
    val dados: TelemetriaFirmwareDto
)

/** status 'online' é da ESP32; sensorOk é a validade da medição do PZEM. */
data class LiveReadingDto(
    val deviceId: String,
    val online: Boolean,
    val sensorOk: Boolean,
    val lastSeenAt: String?,
    val ageSeconds: Int?,
    val voltageV: Double?,
    val currentA: Double?,
    val powerW: Double?,
    val frequencyHz: Double?,
    val powerFactor: Double?,
    val meterEnergyWh: Double?,
    val anomalies: List<String>,
    val powerAlert: Boolean,
    val pzemOk: Long,
    val pzemFail: Long,
    val seq: Long,
    val uptimeS: Long,
    val lampadaLigada: Boolean?
)

interface EnergyRemoteService {
    @GET("api/dispositivos")
    suspend fun getDispositivos(): List<PlacaDto>

    @GET("api/dispositivos/{device}/ultima")
    suspend fun getUltima(@Path("device") device: String): LeituraSalvaDto

    @GET("api/dispositivos/{device}/leituras")
    suspend fun getHistorico(@Path("device") device: String, @Query("limite") limite: Int = 180): List<LeituraSalvaDto>
}

private object RetrofitProvider {
    private var previousUrl = ""
    private var cached: EnergyRemoteService? = null

    @Synchronized
    fun service(): EnergyRemoteService {
        if (cached == null || previousUrl != ApiConfig.baseUrl) {
            cached = Retrofit.Builder()
                .baseUrl(ApiConfig.baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(EnergyRemoteService::class.java)
            previousUrl = ApiConfig.baseUrl
        }
        return requireNotNull(cached)
    }
}

data class EnergySnapshot(
    val dashboard: DashboardDados,
    val devices: List<Dispositivo>,
    val history: List<RegistroTelemetria>,
    val live: LiveReadingDto?
)

/** Usa só endpoints existentes no novo backend, sem simulação e sem endpoints inventados. */
class EnergyRepository(private val context: Context) {
    private var historicoEmCache: List<LeituraSalvaDto> = emptyList()
    private var ultimoHistoricoEm = 0L
    private var ultimoDevice = ""
    private var ultimaUrl = ""

    suspend fun load(profile: UserProfile): EnergySnapshot {
        val api = RetrofitProvider.service()
        val placas = api.getDispositivos()
        // Uma única lâmpada no app. Havendo mais de uma placa no banco, usa a mais recente.
        val placa = placas.maxByOrNull { it.ultimaEm }
        val nome = PreferenciasLocais.nomeLampada(context)
        val ambiente = PreferenciasLocais.ambienteLampada(context)
        val mes = SimpleDateFormat("MMMM yyyy", Locale("pt", "BR")).format(java.util.Date())
        if (placa == null) {
            return EnergySnapshot(
                dashboard = DashboardDados(profile.nome, mes, null, null, null, null, null, null, null, 0),
                devices = listOf(Dispositivo("Aguardando conexão", nome, ambiente, null, false)),
                history = emptyList(), live = null
            )
        }
        val ultima = api.getUltima(placa.device)
        val dados = ultima.dados
        val idade = idadeDaLeitura(ultima.recebidoEm)
        val espOnline = idade != null && idade <= 20
        val sensorOk = dados.leitura != null && !dados.anomalias.contains("SENSOR_SEM_RESPOSTA")
        // Lâmpada acesa/apagada é INFERÊNCIA pela potência, não comando elétrico.
        val lampadaLigada = if (espOnline && sensorOk) dados.leitura?.p?.let { it >= 1.0 } else null
        val leituraAtual = dados.leitura.takeIf { espOnline && sensorOk }
        val live = LiveReadingDto(
            deviceId = placa.device, online = espOnline, sensorOk = sensorOk,
            lastSeenAt = ultima.recebidoEm, ageSeconds = idade,
            voltageV = leituraAtual?.v, currentA = leituraAtual?.i, powerW = leituraAtual?.p,
            frequencyHz = leituraAtual?.f, powerFactor = leituraAtual?.fp,
            meterEnergyWh = dados.leitura?.energiaPzemWh,
            anomalies = dados.anomalias, powerAlert = dados.meta.alertaPotencia,
            pzemOk = dados.pzem.ok, pzemFail = dados.pzem.falha,
            seq = dados.seq, uptimeS = dados.uptimeS, lampadaLigada = lampadaLigada
        )
        val energiaBoot = dados.energia.totalWh.takeIf { dados.leitura != null }?.coerceAtLeast(0.0)
        val tarifa = profile.tarifa.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
        val custo = energiaBoot?.let { money(it / 1000.0 * tarifa.coerceAtLeast(0.0)) }
        val nowMs = System.currentTimeMillis()
        if (placa.device != ultimoDevice || ApiConfig.baseUrl != ultimaUrl || nowMs - ultimoHistoricoEm >= 15_000L) {
            historicoEmCache = api.getHistorico(placa.device, 180)
            ultimoHistoricoEm = nowMs
            ultimoDevice = placa.device
            ultimaUrl = ApiConfig.baseUrl
        }
        val registros = historicoEmCache.map { item ->
            RegistroTelemetria(
                id = "${item.dados.device}-${item.dados.seq}-${item.recebidoEm}",
                horario = horaLocal(item.recebidoEm),
                potenciaWatts = item.dados.leitura?.p,
                correnteAmperes = item.dados.leitura?.i,
                energiaPzemWh = item.dados.leitura?.energiaPzemWh,
                energiaSessaoWh = item.dados.energia.totalWh.takeIf { item.dados.leitura != null },
                alertas = item.dados.anomalias
            )
        }
        val dispositivo = Dispositivo(
            id = placa.device, nome = nome, ambiente = ambiente,
            energiaPeriodoAtualWh = dados.energia.diaWh,
            isAtivo = espOnline, potenciaAtualWatts = leituraAtual?.p,
            lampadaLigada = lampadaLigada, ultimoSeq = dados.seq
        )
        return EnergySnapshot(
            dashboard = DashboardDados(
                nomeUsuario = profile.nome, mesReferencia = mes,
                energiaDesdeBootWh = energiaBoot,
                energiaPeriodoAtualWh = dados.energia.diaWh.takeIf { dados.leitura != null },
                energiaPeriodoAnteriorWh = dados.energia.anteriorWh.takeIf { dados.leitura != null },
                custoDesdeBoot = custo,
                metaEstado = dados.meta.estado,
                metaUsoPercent = dados.meta.usoPct,
                ultimaAtualizacao = horaLocal(ultima.recebidoEm),
                quantidadeRegistros = placa.leituras
            ),
            devices = listOf(dispositivo), history = registros, live = live
        )
    }
}

/** O backend devolve UTC com Z; convertemos para o horário local do Android. */
private fun utcMillis(iso: String): Long? {
    val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX")
    for (pattern in patterns) {
        val formatter = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val result = runCatching { formatter.parse(iso)?.time }.getOrNull()
        if (result != null) return result
    }
    return null
}

private fun idadeDaLeitura(iso: String): Int? = utcMillis(iso)?.let {
    ((System.currentTimeMillis() - it).coerceAtLeast(0L) / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

fun horaLocal(iso: String): String = utcMillis(iso)?.let {
    SimpleDateFormat("dd/MM HH:mm:ss", Locale("pt", "BR")).format(java.util.Date(it))
} ?: iso

private val ptBr = Locale("pt", "BR")
fun decimal(value: Double, digits: Int): String = String.format(ptBr, "%.${digits}f", value)
fun money(value: Double): String = NumberFormat.getCurrencyInstance(ptBr).format(value)

fun anomalyDescription(flags: List<String>, powerAlert: Boolean = false): String {
    val nomes = mapOf(
        "SUBTENSAO" to "Subtensão", "SOBRETENSAO" to "Sobretensão",
        "FREQUENCIA" to "Frequência fora da faixa", "FP_BAIXO" to "Fator de potência baixo",
        "SALTO_POTENCIA" to "Salto de potência", "SENSOR_SEM_RESPOSTA" to "Sensor sem resposta"
    )
    val descricoes = flags.map { nomes[it] ?: it }.toMutableList()
    if (powerAlert) descricoes.add("Alerta de potência")
    return descricoes.joinToString(" • ").ifBlank { "Sem alertas" }
}

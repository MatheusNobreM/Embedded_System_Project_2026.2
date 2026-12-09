# EnergyTrack — auditoria da tarifa e simplificação para o usuário final

**Base:** projeto `EnergyTrack_Lampada_Android_Studio.zip` fornecido anteriormente e backend da branch `esp-32` no ZIP `Embedded_System_Project_2026.2-esp-32 (1)(1).zip`. Linhas abaixo se referem ao **arquivo original, antes das alterações de UX**, para facilitar a comparação. O firmware e o backend não foram modificados.

## Tarefa 2 — como a tarifa funcionava

| Questão | Evidência no projeto original |
|---|---|
| Onde aparece | `app/src/main/java/com/example/energyconsumption/RegisterScreen.kt`, linhas 55 e 73–85; `ProfileScreen.kt`, linhas 67 e 116–131 |
| Onde fica salva | `EnergyApi.kt`, `UserProfile.tarifa`, linhas 50–55; `PreferenciasLocais.perfil()` / `salvarPerfil()`, linhas 100–112: `SharedPreferences("energytrack_lamp_preferences")`, chave `"tarifa"` |
| Cálculo | `EnergyApi.kt`, `EnergyRepository.load()`, linhas 262–264: `energiaBoot / 1000.0 * tarifa` |
| Como é exibido | `DashboardScreen.kt`, linhas 155–157, via `dashboard.custoDesdeBoot` |
| Valor inicial | `0,80` R$/kWh no `UserProfile`, no cadastro e no carregamento de `SharedPreferences` |
| Edição | Cadastro e Perfil. `EnergyViewModel.atualizarPerfil()` valida valor não negativo e o salva localmente (linhas 69–78) |
| Backend | Nenhuma tarifa, custo de energia, bandeira ou imposto calculado nas rotas/serviços de consulta do backend analisado; apenas leitura de telemetria |

**Trecho do código original:**

```kotlin
val energiaBoot = dados.energia.totalWh.takeIf { dados.leitura != null }?.coerceAtLeast(0.0)
val tarifa = profile.tarifa.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
val custo = energiaBoot?.let { money(it / 1000.0 * tarifa.coerceAtLeast(0.0)) }
```

**Fórmula:** `custo (R$) = energia (Wh) / 1000 * tarifa (R$/kWh)`. Não há cálculo de tributos, bandeiras, taxa mínima ou tarifas adicionais. A conversão Wh -> kWh está correta. O problema de interpretação é que `totalWh` é acumulado **desde a inicialização da ESP32**; não significa consumo mensal. Similarmente `dia_wh` é um **período de 24 horas contado desde o boot**, e não necessariamente a data atual. Em leituras pequenas, arredondar o preço para centavos exibe `R$ 0,00` mesmo quando houve consumo.

## Tarefa 1 — termos técnicos auditados

| Tela/arquivo | Antes | Depois |
|---|---|---|
| `DashboardScreen.kt` | “Leitura real do PZEM”, “ESP32 e PZEM online”, potência e tensão na primeira dobra, seq e uptime visíveis | Consumo no período (kWh), custo estimado (R$), “Conectado”; demais informações recolhidas em **Detalhes avançados** |
| `DevicesScreen.kt` | Descrição ESP32/PZEM/TC/UART, energia Wh, potência W e identificador | Uma única lâmpada, consumo, custo, conexão, acesso ao gráfico; especificações sob **Informações do dispositivo** |
| `HistoricoScreen.kt` | “Histórico de telemetria”, gráfico de potência em W, corrente e contador PZEM nos registros | Gráfico do acumulado de energia em kWh, custo aproximado, registros simples; diagnósticos recolhidos |
| `ProfileScreen.kt` | Informações sobre meta/firmware; “tarifa estimada” sem orientação | Campo “Preço da energia (R$ por kWh)” e explicação sobre estimativa; conexão acessível como “Conectar dispositivo” |
| `RegisterScreen.kt` | “Tarifa estimada R$/kWh”, termos de conta demonstrativa | “Preço da energia (R$ por kWh)” com ajuda, sem terminologia do hardware |
| `MainActivity.kt` | “Configurar endereço da API”, “backend”, “IP do PC” | “Conectar dispositivo” e instruções simples; campo técnico somente no diálogo de configuração |
| `EnergyViewModel.kt` | Mensagem “API indisponível” com porta 8080 | “Não foi possível conectar ao dispositivo...” |
| `EnergyApi.kt` | Contrato técnico de leitura, DTOs e Retrofit | DTOs e endpoints preservados. Só foi acrescentado ao modelo de tela o campo `energiaSessaoWh` já disponível em `dados.energia.totalWh` para desenhar o gráfico real |
| Outras telas | Login, recuperação de senha e navegação inferior | Revisadas, sem jargões de telemetria relevantes para remover |

## Decisões e limites para não induzir o usuário a erro

- **Uma única lâmpada.** O aplicativo não controla a alimentação elétrica; estado acesa/apagada continua inferido a partir da potência.
- **Principal:** consumo do período interno atual do firmware, custo correspondente e situação da conexão.
- **Período:** nomeado como período de até 24 horas desde a inicialização; não como dia de calendário ou mês.
- **Histórico:** usa `dados.energia.totalWh` de cada leitura, sem inventar totais de calendário. O gráfico pode apresentar queda em reinicializações.
- **Valores pequenos:** energia em kWh com precisão adaptativa e preço positivo abaixo de um centavo indicado como “menos de R$ 0,01”.
- **Tarifa:** continua salva somente no Android e editável. Não representa preço oficial nem valor final da fatura.
- **Conexão:** mantém `GET /api/dispositivos`, `GET /api/dispositivos/{device}/ultima`, `GET /api/dispositivos/{device}/leituras` e a URL base configurada no Android. Nenhuma alteração no backend nem no firmware.

## Testes e validação

- As funções `consumoEmKwh`, `custoEstimado` e `estadoConexao` passaram em **8 verificações independentes** usando `kotlinc` local e dados de exemplo (inclusive `0,462 Wh`).
- Foram adicionados testes Kotlin em `app/src/test/java/com/example/energyconsumption/UiPresentationTest.kt`.
- **Compilação Android completa ainda não executada neste ambiente**, pois não há Android SDK disponível. Abrir no Android Studio e executar `:app:assembleDebug` ou **Build → Assemble Project** antes de instalar.
- A integração real no seu tablet foi validada anteriormente, mas **o pacote de UX precisa de novo teste no dispositivo**.

## Checklist manual para o Android Studio

1. Faça um backup do aplicativo atual e abra a pasta `EnergyConsumption` deste pacote.
2. Execute `Build → Assemble Project`. Corrija eventuais erros de Kotlin caso apareçam.
3. Abra `Perfil → Conectar dispositivo` e configure o IP do notebook/servidor na porta 8080. O endereço salvo no celular anterior pode permanecer salvo; confirme qual está ativo.
4. Verifique a tela Início: consumo, custo e conexão aparecem primeiro; detalhes avançados estão recolhidos.
5. Verifique a tela Minha lâmpada: há apenas uma lâmpada, é possível renomeá-la e ver o gráfico.
6. Verifique Histórico e Perfil. Altere a tarifa para confirmar que o custo muda no app, sem afetar as leituras elétricas.
7. Desligue somente a comunicação para testar a mensagem “Desconectado”, sem confundir com lâmpada apagada.

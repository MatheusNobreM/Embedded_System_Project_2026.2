# EnergyTrack — aplicativo Android para a lâmpada

Projeto Kotlin/Jetpack Compose adaptado **diretamente à API do colega** (`Embedded_System_Project_2026.2-esp-32/backend/`). O aplicativo mostra **somente uma lâmpada** monitorada pela ESP32-WROOM-32 + PZEM-004T v3 + TC PZCT-02; não simula aparelhos nem leituras.

## Abrir e executar

1. Abra esta pasta `EnergyConsumption/` no Android Studio e sincronize o Gradle.
2. Use **Build > Assemble Project** para compilar; execute no dispositivo ou emulador.
3. Inicie o backend do colega **na porta 8080** (ver `README_INTEGRACAO_LAMPADA.md` no pacote integrado).
4. No app, configure o **endereço base** do backend, sem `/api/leituras`:
   - Emulador Android padrão: `http://10.0.2.2:8080/`
   - Celular físico na mesma rede: `http://IP_DO_PC:8080/`
5. Se este APK atualizou uma instalação anterior, **altere a URL salva**: o backend antigo utilizava porta **8000**, o novo utiliza **8080**.

## Rotas reais consumidas

- `GET /api/dispositivos` — descobre placa(s) que já enviaram medições;
- `GET /api/dispositivos/{device}/ultima` — leitura mais recente (a cada 3 s);
- `GET /api/dispositivos/{device}/leituras?limite=180` — até 180 leituras anteriores (atualizadas a cada 15 s).

O firmware manda `POST /api/leituras` para o backend **a cada 5 s**. A APP **não** envia comandos à lâmpada, não muda metas do firmware e não grava diretamente no SQLite. Quando existem múltiplas placas no banco, a interface apresenta somente a mais recentemente ativa, porque este protótipo possui uma única lâmpada.

### Interpretação dos valores

- Potência, corrente, tensão, frequência e FP: leituras instantâneas somente se foram recebidas recentemente (até 20 s) e o PZEM não indicar falha.
- Online/offline: status da **ESP32**; acesa/apagada: inferência simples da potência (>= 1 W), **não** leitura de um interruptor nem comando remoto.
- `energia.total_wh` é energia **desde o boot da ESP32**, e `energia.dia_wh` é energia do período de 24 h desde o boot; **não são automaticamente consumo do mês ou do dia civil**.
- `leitura.energia_pzem_wh` é o contador acumulado do PZEM, diferente da energia processada pelo firmware.
- A tarifa, o nome do monitor, o ambiente e o login demonstrativo ficam **salvos localmente no celular**. O backend do colega não oferece endpoints de alteração desses dados.
- O histórico apresenta **potência por leitura e horários reais**; não calcula mensalidade ou consumo diário com base em uma janela curta da API.

## Limites e validação

O código de integração foi revisado com o contrato JSON do backend; o backend passou em testes automatizados. É necessário **compilar este APK no Android Studio** e testar fisicamente com ESP32/PZEM. A conexão da rede elétrica e do TC deve ser feita em bancada protegida e revisada por pessoa habilitada.

## Versão de interface simplificada (UX)

Esta versão prioriza **consumo em kWh**, **custo estimado em reais** e **conexão do dispositivo**; dados do ESP32/PZEM ficam em detalhes avançados recolhidos. O histórico apresenta a evolução do acumulado desde a inicialização, não o total mensal.

Confira `RELATORIO_UX_TARIFA.md` para auditoria do cálculo, limitações dos períodos e checklist de teste.

O backend e o firmware **não foram alterados**. A API continua na porta configurada no aplicativo, usando as rotas existentes do colega. Para compilar no Windows, abra esta pasta no Android Studio e execute `:app:assembleDebug`.

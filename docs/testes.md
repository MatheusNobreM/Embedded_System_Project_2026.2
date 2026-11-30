# Plano de testes e validação

## Ambiente e rastreabilidade
Registrar data, responsáveis, commit (`git rev-parse HEAD`), versões de software, variante do sensor, potência nominal da lâmpada e configuração da rede. Não publicar credenciais. Testes elétricos somente com montagem validada e protegida.

| ID | Procedimento | Resultado esperado | Resultado obtido | Status |
|---|---|---|---|---|
| T01 | Observar leitura do sensor no log | Dados válidos sem erro de comunicação | — | Pendente |
| T02 | Observar carga desligada, mantendo medidor operacional | Corrente e potência próximas de zero, respeitada resolução | — | Pendente |
| T03 | Observar carga ligada | Corrente e potência aumentam | — | Pendente |
| T04 | Comparar envio do ESP32 e recepção/consulta na API | Dados e unidades coerentes | — | Pendente |
| T05 | Comparar resposta da API e tela Android | Valores coerentes, considerando arredondamento | — | Pendente |
| T06 | Interromper Wi-Fi de forma controlada | Falha detectável, sem falsa medição | — | Pendente |
| T07 | Restabelecer Wi-Fi | Retomada ou procedimento de recuperação documentado | — | Pendente |
| T08 | Executar por 10 minutos (duração proposta) | Sem travamento observado; perdas registradas | — | Pendente |
| T09 | Enviar payload inválido conforme contrato da API | Erro adequado sem derrubar serviço | — | Pendente |

## Registro das medições
| Estado | Horário | V | A | W | kWh | Hz | FP | Evidência |
|---|---|---|---|---|---|---|---|---|
| Desligada | — | — | — | — | — | — | — | — |
| Ligada | — | — | — | — | — | — | — | — |

## Avaliação
Potência nominal é apenas referência aproximada, não padrão de calibração. Para avaliar precisão, comparar com instrumento de referência adequado, sob supervisão. Energia acumulada pode permanecer diferente de zero após desligar a carga; tensão também pode continuar presente.

## Evidências e conclusão
Salvar logs e capturas em `imagens/` ou subpasta de evidências. Para cada teste informar data, resultado, aprovado/reprovado/bloqueado e observações. Não há resultados numéricos registrados nesta versão; completar após ensaios reais.

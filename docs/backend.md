# Backend e API

## Responsabilidade
Receber medições do ESP32 e disponibilizá-las ao aplicativo Android. A implementação conhecida utiliza Python e FastAPI na porta 8000.

## Execução
No diretório correto do backend, criar ambiente virtual e instalar dependências conforme o projeto. Se a aplicação estiver em `main.py`, com instância `app`:
```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```
O nome do módulo e a existência de `requirements.txt` devem ser conferidos. Em ambiente de desenvolvimento, acessar `http://localhost:8000/docs` se a documentação automática estiver habilitada.

## Inventário da API
| Operação | Método | Rota | Corpo/parâmetros | Resposta |
|---|---|---|---|---|
| Receber medição | A confirmar | A confirmar | A confirmar | A confirmar |
| Consultar medição | A confirmar | A confirmar | A confirmar | A confirmar |

Extrair rotas da aplicação ou do Swagger; registrar códigos HTTP e exemplos reais. Se habilitado, exportar contrato OpenAPI com `curl http://localhost:8000/openapi.json -o openapi.json`.

## Contrato conceitual de dados
| Grandeza | Unidade |
|---|---|
| Tensão | V |
| Corrente | A |
| Potência ativa | W |
| Energia | kWh |
| Frequência | Hz |
| Fator de potência | adimensional |

Os nomes JSON, tipos, campos obrigatórios, identificador da carga e timestamp devem ser obtidos do contrato real; a tabela não define um payload oficial.

## Persistência e erros
Confirmar se dados ficam em memória, arquivo ou banco, e o que ocorre ao reiniciar o serviço. Registrar tratamento de payload inválido, indisponibilidade, ausência de medições e dados antigos. Não expor o servidor de desenvolvimento à internet sem proteção adequada.

Referência: [FastAPI](https://fastapi.tiangolo.com/).

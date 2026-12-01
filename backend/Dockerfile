# Backend do EnergyTrack (FastAPI + SQLite) num container.
#
# Use pelo docker compose, na raiz do repositório: ele lê o mesmo .env que a
# placa usa e passa ao container só o que o backend precisa.
#   docker compose up --build
FROM python:3.12-slim

# uv na mesma versão do desenvolvimento: instala exatamente o uv.lock.
COPY --from=ghcr.io/astral-sh/uv:0.11.28 /uv /uvx /bin/

ENV UV_COMPILE_BYTECODE=1 \
    UV_LINK_MODE=copy \
    UV_PYTHON_DOWNLOADS=never \
    PYTHONUNBUFFERED=1 \
    PYTHONIOENCODING=utf-8

WORKDIR /app

# Dependências numa camada própria: só é refeita quando pyproject.toml ou uv.lock mudam.
COPY pyproject.toml uv.lock .python-version README.md ./
RUN uv sync --frozen --no-dev --no-install-project

# O código, as migrações e o próprio projeto.
COPY alembic.ini ./
COPY alembic ./alembic
COPY energytrack_backend ./energytrack_backend
RUN uv sync --frozen --no-dev

# Roda sem root. /app/dados recebe o volume do banco (docker-compose.yml).
RUN useradd --create-home --uid 10001 energytrack \
    && mkdir -p /app/dados \
    && chown energytrack /app/dados
USER energytrack

# No container o IP que aparece é o interno (172.x): o backend avisa que a
# placa e o app usam o IP do PC (ET_IP_DO_PC no .env).
ENV ET_EM_CONTAINER=1 \
    ET_BANCO=/app/dados/energytrack.db \
    ET_PORTA=8080
EXPOSE 8080

CMD ["/app/.venv/bin/energytrack-backend"]

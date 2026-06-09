#!/usr/bin/env bash
# Ground Control launcher (Docker).
# Builds + runs backend (Java) and frontend (Expo tunnel) in containers.
# Runs everywhere: only Docker required — no Node/pnpm/Java/Maven on the host.
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

# ---------- Docker check ----------
if ! command -v docker >/dev/null 2>&1; then
  echo "[!] Docker nao encontrado. Instale o Docker Desktop / Docker Engine:"
  echo "    https://docs.docker.com/get-docker/"
  exit 1
fi
if ! docker compose version >/dev/null 2>&1; then
  echo "[!] 'docker compose' nao disponivel. Atualize o Docker (plugin compose v2)."
  exit 1
fi

# ---------- .env ----------
if [ ! -f "$ROOT/.env" ]; then
  echo "[*] Criando .env a partir de .env.example..."
  cp "$ROOT/.env.example" "$ROOT/.env"
  echo "    Padrao dev: backend usa H2 em memoria (sem Oracle, dados efemeros)."
  echo "    Para Oracle real, defina SPRING_PROFILES_ACTIVE=prod + ORACLE_* no .env."
  echo "    Defina OPENAI_API_KEY em .env para habilitar o Advisor JPL."
fi

if ! grep -q '^OPENAI_API_KEY=.\+' "$ROOT/.env"; then
  echo ""
  echo "  AVISO: OPENAI_API_KEY vazia em .env."
  echo "  Advisor JPL e mensagens da tripulacao nao vao funcionar."
  echo ""
fi

# ---------- up ----------
echo "[*] Subindo containers (backend Java + Expo tunnel)..."
echo "    Primeira execucao baixa imagens e compila — pode demorar."
echo "    Quando o Expo subir, escaneie o QR com o app Expo Go."
echo ""
exec docker compose up --build

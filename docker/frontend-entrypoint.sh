#!/usr/bin/env bash
# Frontend container entrypoint.
# 1. wait for the backend to be healthy
# 2. open a cloudflared quick tunnel to the backend, capture its public URL
# 3. start Expo in tunnel mode so Expo Go reaches Metro from any network
set -e

BACKEND_HEALTH="http://backend:8080/api/health"
BACKEND_INTERNAL="http://backend:8080"

echo "[*] Aguardando backend ($BACKEND_HEALTH)..."
for i in $(seq 1 60); do
  if curl -sf "$BACKEND_HEALTH" >/dev/null 2>&1; then
    echo "[+] Backend pronto."
    break
  fi
  sleep 2
done

echo "[*] Abrindo tunnel cloudflared para o backend..."
cloudflared tunnel --url "$BACKEND_INTERNAL" --no-autoupdate >/tmp/cf.log 2>&1 &

# Parse the generated https://*.trycloudflare.com URL from cloudflared output
API_URL=""
for i in $(seq 1 30); do
  API_URL=$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' /tmp/cf.log | head -1 || true)
  [ -n "$API_URL" ] && break
  sleep 2
done

if [ -z "$API_URL" ]; then
  echo "[!] Tunnel do backend nao subiu. Log:"
  cat /tmp/cf.log
  echo "[!] Continuando sem URL publica do backend (app pode nao alcancar a API)."
fi

echo "[+] Backend publico: ${API_URL:-<indisponivel>}"
echo "[*] Iniciando Expo em modo tunnel — escaneie o QR com Expo Go"

cd /app/artifacts/ground-control
# EXPO_PUBLIC_API_URL is inlined by Metro at bundle time; no /api suffix (client appends it)
export EXPO_PUBLIC_API_URL="$API_URL"
exec pnpm exec expo start --tunnel --port 8081

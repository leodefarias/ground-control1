# SECURITY-OPS — Passos manuais de segurança (Ground Control / Ares Mission)

Este documento cobre o que **não** é resolvido por código e precisa ser executado por
um operador. Os controles de aplicação (auth JWT/RBAC, CORS allowlist, validação,
rate limiting, idempotency, erros seguros, logging estruturado, auditoria e
criptografia em repouso) já estão implementados no `artifacts/api-server-java`.

---

## 1. Rotacionar segredos expostos (URGENTE)

Os seguintes segredos vazaram no histórico do git e devem ser considerados comprometidos:

- **Chave OpenAI** (`sk-proj-...`, commit `40d19e1`).
- **Credenciais Oracle** (`RM556603` / senha, commit `6e60b6b`, `application.yaml`).

Ações:
1. Revogar a chave OpenAI no painel (https://platform.openai.com/api-keys) e emitir nova.
2. Trocar a senha do usuário Oracle `RM556603` (ou solicitar à FIAP).
3. Preencher os novos valores **apenas** no `.env` (nunca commitado) ou no secret
   manager do ambiente de deploy.

## 2. Purgar segredos do histórico do git

Rotacionar não basta — os valores antigos continuam no histórico. Reescrever:

```bash
# Opção A — git filter-repo (recomendado)
pip install git-filter-repo
git filter-repo --path artifacts/api-server/.env --invert-paths
git filter-repo --replace-text <(printf 'sk-proj-***==>REDACTED\n301105==>REDACTED\n')

# Opção B — BFG
bfg --delete-files .env
bfg --replace-text replacements.txt
```

Depois: `git push --force` em todos os branches/tags e pedir aos colaboradores que
recloncem. Confirme que `**/.env` está no `.gitignore` (já adicionado).

## 3. Gerar os novos segredos da aplicação

```bash
# JWT (HS256) — >= 32 bytes
openssl rand -base64 48          # -> JWT_SECRET

# Chave AES-256 para criptografia em repouso (32 bytes em base64)
openssl rand -base64 32          # -> DATA_ENCRYPTION_KEY
```

Coloque ambos no `.env` / secret manager. A aplicação **falha ao subir** se faltarem
(fail-fast — slide 23).

## 4. Hash bcrypt das senhas de operação (Admin / Analista)

As senhas de login ficam como hash bcrypt (slide 20), nunca em texto puro. O default
de DEV no `application.yaml` corresponde à senha `password` — **troque em produção**:

```bash
# Usando o próprio classpath do projeto (após `mvn compile`/`mvn package`):
mvn -q -pl artifacts/api-server-java exec:java \
  -Dexec.mainClass=org.springframework.security.crypto.bcrypt.BCrypt \
  2>/dev/null
# ou, mais simples, htpasswd:
htpasswd -bnBC 10 "" 'SUA_SENHA' | tr -d ':\n'
```

Defina `ADMIN_PASSWORD_HASH` e `ANALISTA_PASSWORD_HASH` no `.env`.

## 5. HTTPS / TLS (slide 16)

Em dev a API roda em HTTP (8080). Para produção, **duas** abordagens:

- **Recomendada — terminação no reverse-proxy** (Nginx/Traefik/ALB): o proxy fala
  HTTPS com o cliente e HTTP interno com a API. Garanta que o proxy envie
  `X-Forwarded-For` (já consumido por `HttpUtils.clientIp`).
- **Direta no Spring**: gerar keystore e ativar o profile `tls`.

```bash
keytool -genkeypair -alias ares -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore keystore.p12 -validity 365
```

E setar (env / `application-tls.yaml`):
```
server.ssl.enabled=true
server.ssl.key-store=file:/caminho/keystore.p12
server.ssl.key-store-password=${SSL_KEYSTORE_PASSWORD}
server.ssl.key-store-type=PKCS12
```
Rodar com `--spring.profiles.active=tls`.

## 6. Variáveis de ambiente do deploy

Garanta no `docker-compose.yml` / orquestrador (via `.env` / secret manager):

| Variável | Uso |
|----------|-----|
| `ORACLE_JDBC_URL`, `ORACLE_USER`, `ORACLE_PASSWORD` | DB |
| `OPENAI_API_KEY` | Advisor |
| `JWT_SECRET`, `JWT_EXP_MINUTES` | Tokens |
| `DATA_ENCRYPTION_KEY` | Criptografia em repouso |
| `CORS_ALLOWED_ORIGINS` | Allowlist CORS (sem `*`) |
| `ADMIN_PASSWORD_HASH`, `ANALISTA_PASSWORD_HASH` | Login de operação |
| `RATELIMIT_GLOBAL_PER_MIN`, `RATELIMIT_LOGIN_PER_MIN` | Rate limit |

## 7. Monitoramento e alertas (slide 26)

A API emite logs estruturados em JSON (profile `json`: `--spring.profiles.active=json`)
com `traceId` e uma trilha de auditoria (logger `AUDIT` + tabela `audit_log`).

A configurar na stack de observabilidade (ELK / Loki / CloudWatch):
- Dashboard de erros 5xx por `traceId`.
- Alerta de brute-force: eventos `LOGIN_FAILURE` e `LOGIN_RATE_LIMIT` por IP.
- Audit trail de ações críticas (`GAME_START`, `ORDER_SEND`, `LOGIN_SUCCESS`).

## 8. Retenção e LGPD (slide 21)

- `player_name` é PII e está cifrado em repouso (AES-256-GCM).
- Definir política de retenção e rotina de descarte/anonimização de missões antigas
  e de `audit_log` (ex.: expurgo após N meses), conforme a LGPD.

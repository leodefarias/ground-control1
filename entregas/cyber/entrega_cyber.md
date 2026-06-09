# Entregável de Cibersegurança — Ground Control / Ares Mission

**Disciplina:** Cibersegurança — Challenge Ford
**Solução avaliada:** *Ground Control* (app Expo/React Native) + API *Ares Mission* (Spring Boot, Java 21, Oracle, integração OpenAI)
**Total:** 10 pontos

> Este documento descreve a camada de segurança integrada à solução. Cada controle
> citado **já está implementado e testado** no repositório (referências `arquivo:caminho`
> ao longo do texto), de modo que a segurança é o alicerce da solução, não um anexo.

---

## 0. Visão geral da solução

**Ground Control** é um *serious game* (EdTech) da FIAP Global Solution 2026 — tema
*Space Connect*, **ODS 9**. Proposta: formar profissionais para a **economia espacial**
usando a exploração de Marte como laboratório, no celular e com IA generativa analisando
cada decisão. O produto (API *Ares Mission* + app) **simula a física real de operação
espacial**: o jogador ("Diretor de Solo") transmite ordens que sobem com **atraso de sinal**,
recebe **telemetria** descendente, perde o canal em **blackout** (tempestade solar) e, no
silêncio, a tripulação age de forma **autônoma**.

Isso define a postura de segurança em dois planos que se reforçam:

1. **Como EdTech** — trata **dado pessoal do aprendiz** (`player_name`/PII — LGPD) e precisa
   de **disponibilidade e confiança** para ter escala e longevidade. Segurança frágil =
   produto sem adoção.
2. **Como simulador fiel** — a **integridade da simulação** (telemetria, fila de comandos,
   blackout, advisor de IA) é o próprio valor pedagógico. Um estado corrompido ensina errado.

Por isso confidencialidade, integridade e disponibilidade são requisitos de primeira ordem —
e a modelagem de ameaças (§1) usa a linguagem de **segmento solo × segmento espaço**,
**telemetria** e **comando**, tornando o exercício de segurança coerente com o domínio.

A solução é composta por:

- **Frontend** — app Expo/React Native (`artifacts/ground-control`).
- **API REST** — Spring Boot (`artifacts/api-server-java`), endpoints `/api/game/*`,
  `/api/orders/*`, `/api/events/*`, `/api/comms/*`, `/api/advisor`, `/api/auth/login`.
- **Banco** — Oracle (FIAP), tabelas `missions`, `crew_status`, `ship_resources`,
  `orders_queue`, `mission_events`, `comms_log`, `advisor_logs`, `checklists`, `audit_log`.
- **Integração externa** — API OpenAI (advisor + mensagens da tripulação).

---

## 1. Análise de Riscos e Ameaças (Threat Modeling) — 2 pts

### 1.1 Identificação de Ativos (1 pt)

| Ativo | Tipo | Sensibilidade | Onde |
|------|------|---------------|------|
| `player_name` do Diretor | Dado pessoal (PII — LGPD) | Alta | tabela `missions` |
| Estado da missão / telemetria | Dado operacional (integridade crítica) | Média/Alta | `missions`, `ship_resources`, `crew_status` |
| Ordens da tripulação | Comando (integridade crítica) | Alta | `orders_queue` |
| Log de comunicações | Dado operacional | Média | `comms_log` |
| Trilha de auditoria | Evidência de segurança | Alta | `audit_log` |
| **Credenciais Oracle** | Segredo de infraestrutura | Crítica | env (`ORACLE_*`) |
| **Chave OpenAI** | Segredo / custo financeiro | Crítica | env (`OPENAI_API_KEY`) |
| **`JWT_SECRET`** | Segredo de autenticação | Crítica | env |
| **`DATA_ENCRYPTION_KEY`** (AES-256) | Segredo de criptografia | Crítica | env |
| Link app ↔ API | Canal de comunicação | Alta | rede (HTTP/HTTPS) |
| Endpoint do advisor (OpenAI) | Serviço externo pago | Alta | rede saída |

**Infraestruturas:** servidor da API (porta 8080), instância Oracle remota
(`oracle.fiap.com.br:1521`), runtime do app móvel, pipeline de build/deploy (Docker).

### 1.2 Modelo de Ameaças (1 pt)

Análise por **STRIDE**, na linguagem de operação espacial: o **segmento solo** (app do
Diretor + API + banco) e o **segmento "espaço"** (estado da missão/telemetria, fila de
comando com atraso de sinal, janela de blackout). Cada vetor mapeia a uma **mecânica real**
do produto e ao controle que o mitiga.

| # | Vetor de ataque (ótica espacial) | STRIDE | Impacto | Mitigação implementada |
|---|-----------------|--------|---------|------------------------|
| V1 | **Interceptação do uplink/downlink** — sniffing do link solo↔API captura token e telemetria/PII | Information Disclosure | Roubo de sessão, escuta de telemetria | HTTPS/TLS (§2.2); Bearer com expiração curta |
| V2 | **Injeção/replay de comando** — a fila `orders_queue` executa em turno futuro (atraso de sinal); atacante forja ou reenvia uma ordem para outra missão | Tampering / Elevation | Comando espúrio executado na nave alheia; estado corrompido | JWT + RBAC + posse (`Authz.assertMissionAccess`) + **Idempotency-Key** contra replay (§2.1/2.3) — **testado: 403 / ordem única** |
| V3 | **Spoofing de telemetria/integridade** — adulterar vitais da tripulação ou recursos (`ship_resources`, `crew_status`) para "ensinar errado" ou forjar vitória | Tampering | Quebra da integridade pedagógica; decisão baseada em dado falso | Autorização por missão + auditoria de mutações (`audit_log`, §2.3); integridade só via API autenticada |
| V4 | **Exploração da janela de blackout** — durante a perda de canal (autonomia da IA), injetar evento/ordem ou abusar do estado sem supervisão | Tampering / DoS | Manipulação no momento de menor observabilidade | Regras de blackout no servidor (ordens rejeitadas em blackout) + auditoria/trace por requisição |
| V5 | **Indisponibilidade (jamming/DoS) e abuso de custo** — flood do segmento solo, brute-force de login, abuso do **advisor OpenAI** (serviço pago) | Denial of Service | Serviço fora do ar; conta OpenAI estourada (prejuízo) | Rate limiting por IP + limite estrito no login (`RateLimitFilter`, §2.3) — **testado: 429** |
| V6 | **Prompt injection no advisor de IA** — entrada do jogo manipulada para desviar a IA generativa, vazar contexto ou gerar conteúdo malicioso | Tampering / Info Disclosure | IA comprometida; vazamento de contexto da missão | Validação/sanitização de entrada (§2.3) + payload do advisor restrito a `mission_id` validado (`AdvisorRequest`) |
| V7 | **Vazamento de credenciais** — segredos no código/histórico git → acesso direto ao Oracle/OpenAI | Information Disclosure / Spoofing | Exfiltração total do banco; fraude de billing | Segredos só em env, fail-fast, `.gitignore` reforçado (§2.3); rotação/purga (`SECURITY-OPS.md`) |
| V8 | **Spoofing de identidade / SQLi / XSS / overflow** — acesso sem autenticação e injeção por campos | Spoofing / Tampering | Acesso indevido; execução/persistência maliciosa | JWT obrigatório (§2.1); prepared statements + Bean Validation + `Sanitizer` + limites (§2.3) — **testado: 401 / 400** |

**Riscos residuais** alimentam a matriz de risco do SGSI (§3.1).

### 1.3 Exercício Red Team → Blue Team

O enunciado pede pensar como **atacante** para achar fraquezas e depois como **defensor**
para blindá-las. Abaixo, duas *kill-chains* reais contra o Ground Control e como cada elo é
quebrado pelos controles implementados.

**Kill-chain A — "Sequestro de missão durante a tempestade solar" (V1+V2+V4)**

| Fase (Red Team) | Ação do atacante | Quebra (Blue Team) |
|---|---|---|
| Reconhecimento | Observa que ordens têm atraso e que o blackout suspende a supervisão | — |
| Interceptação | Captura o Bearer do Diretor num Wi-Fi aberto (sem TLS) | **TLS** cifra o uplink → sem token em claro (§2.2) |
| Acesso | Tenta usar o token em **outra** missão | **RBAC + posse** → **403** (`Authz`, §2.1) |
| Persistência | Reenvia (replay) a mesma ordem capturada para duplicar efeito | **Idempotency-Key** → 2ª chamada devolve a 1ª resposta, sem duplicar (§2.3) |
| Ação no blackout | Injeta ordem na janela de perda de canal | Servidor **rejeita ordem em blackout** + registro em `audit_log` |
| **Resultado** | — | Cadeia interrompida em 4 elos; tentativa fica na trilha de auditoria com Trace ID |

**Kill-chain B — "Sabotar o aprendizado e estourar o custo" (V5+V6+V7)**

| Fase (Red Team) | Ação do atacante | Quebra (Blue Team) |
|---|---|---|
| Coleta | Vasculha o histórico git em busca de `.env`/chaves | Segredos fora do versionamento (`**/.env` no `.gitignore`) + rotação (`SECURITY-OPS.md`) |
| Abuso de IA | Dispara milhares de chamadas ao advisor (custo OpenAI) e injeta prompt malicioso | **Rate limiting** (429) + entrada validada/sanitizada e escopo restrito (§2.3) |
| Brute-force | Tenta adivinhar o login de Analista/Admin | **Limite estrito no `/auth/login`** + alerta de brute-force (§2.3) — **testado: 429** |
| Exfiltração | Tenta ler PII direto do banco | PII **cifrada (AES-256)** em repouso → dado ilegível sem a chave (§2.2) |
| **Resultado** | — | Custo contido, IA protegida, credenciais inúteis, PII protegida |

> **Tese da entrega:** cada fraqueza encontrada como atacante tem um controle correspondente
> como defensor. É essa simetria Red↔Blue que dá **longevidade e confiança** ao produto —
> condição para o Ground Control escalar como ferramenta de formação da economia espacial.

---

## 2. Arquitetura de Segurança (Controles) — 3 pts

### 2.1 Controles de Acesso (1 pt)

Modelo **stateless** baseado em **JWT + OAuth2 Bearer** com **RBAC** e **privilégio mínimo**.

- **Autenticação (JWT — HS256):** `security/JwtService.java`. Token com `header` (algoritmo),
  `payload` (subject, role, missionId — **sem segredos**) e `signature`. **Expiração
  obrigatória** (`JWT_EXP_MINUTES`, default 120). Segredo (`JWT_SECRET`) só em ambiente.
- **Bearer:** `security/JwtAuthFilter.java` lê `Authorization: Bearer <token>`. Cliente
  envia automaticamente (`app/_layout.tsx` → `setAuthTokenGetter`).
- **RBAC — três papéis** (`security/SecurityConfig.java`, `Authz.java`):
  - **Admin** — acesso global a todas as missões.
  - **Analista (Ford)** — leitura/dashboard de qualquer missão.
  - **User (Diretor/jogador)** — somente a **própria** missão.
- **Privilégio mínimo (posse):** `Authz.assertMissionAccess()` garante que um `User` só
  opere a missão do seu token. Login de operação em `/auth/login` (`AuthController.java`).
- **Fluxo:** `POST /game/start` (público) cria a missão e devolve o JWT do jogador escopado
  àquela missão; todo o resto exige Bearer válido.

**Evidência (teste real contra Oracle):** sem token → **401**; token de outra missão → **403**;
admin acessa qualquer missão → **200**; login `admin` válido → **200 + JWT role ADMIN**.

### 2.2 Proteção de Dados (1 pt)

- **Em trânsito:** **HTTPS/TLS 1.2+** — túnel criptografado, criptografia assimétrica
  (chave pública/privada), evitando sniffing. Configuração por profile `tls` em
  `application.yaml` (keystore via env) ou terminação em reverse-proxy (`SECURITY-OPS.md`).
- **Em repouso:**
  - **AES-256-GCM** para PII (`player_name`) — `service/CryptoService.java`. Valor cifrado
    e prefixado `enc:` na tabela `missions`; chave de 256 bits em `DATA_ENCRYPTION_KEY`.
    **Evidência:** round-trip pela API devolve o nome decifrado; no banco fica cifrado.
  - **bcrypt** para senhas de operação (Admin/Analista) — `BCryptPasswordEncoder`.
    Nunca texto puro. **Proibido DES/MD5.**
- **Pseudoanonimização (LGPD §3.2):** a cifra do `player_name` é **reversível pela chave**
  (não é anonimização irreversível), permitindo uso em dashboards/ML sem expor o titular.

### 2.3 Segurança da Infraestrutura (1 pt)

Princípio **Zero Trust** (nenhuma requisição é confiável por origem; toda chamada autenticada
e autorizada) somado a:

- **CORS por allowlist** — `config/CorsConfig.java`, origens de `CORS_ALLOWED_ORIGINS`.
  **Nunca `*`.**
- **Rate limiting + Idempotency Keys** — `web/filter/RateLimitFilter.java` (limite global por
  IP + limite estrito no `/auth/login` anti brute-force) e `service/IdempotencyService.java`
  (header `Idempotency-Key` impede que clique-duplo crie 2 ordens). **Testado: 429 / mesma ordem.**
- **Validação e sanitização** — DTOs com Bean Validation (`web/dto/*`), tipagem/presença/tamanho
  (bloqueia overflow/flooding) e `web/Sanitizer.java` (XSS); SQLi neutralizado por
  prepared statements. **Testado: 400 para `<script>`.**
- **Tratamento seguro de erros** — `config/GlobalExceptionHandler.java`: 500 devolve mensagem
  genérica + `traceId`, **sem stack trace nem tecnologia**. **Testado: zero vazamento.**
- **Gestão de segredos** — sem defaults no `application.yaml` (fail-fast); `.gitignore`
  cobre `**/.env`; `.env.example` só com placeholders.
- **Logging estruturado + auditoria** — JSON (`logback-spring.xml`), Trace ID por requisição
  (`TraceIdFilter`), trilha `audit_log` (`AuditService`).

---

## 3. Governança e Compliance — 2 pts

### 3.1 Alinhamento Normativo — ISO/IEC 27001 (1 pt)

A solução adota um **SGSI** enxuto baseado nos princípios da ISO 27001:

- **Gestão de riscos (Cláusula 6 / ciclo PDCA):** a matriz da §1.2 é o inventário de riscos;
  cada vetor tem controle e risco residual reavaliados a cada mudança (Plan-Do-Check-Act).
- **Controles do Anexo A mapeados:**
  - **A.5/A.8 — Inventário e classificação de ativos:** tabela da §1.1.
  - **A.9 — Controle de acesso:** RBAC + privilégio mínimo (§2.1).
  - **A.10 — Criptografia:** TLS em trânsito, AES-256/bcrypt em repouso (§2.2).
  - **A.12 — Operações/Logging:** logs estruturados, trilha de auditoria (§2.3).
  - **A.16 — Gestão de incidentes:** plano de resposta (§4).
- **Melhoria contínua (Cláusula 10):** alertas de brute-force e 5xx realimentam a análise
  de risco e o endurecimento dos controles.

### 3.2 Privacidade — LGPD (1 pt)

- **Dado pessoal tratado:** `player_name` (identifica o titular). A solução **não** coleta
  localização nem dados comportamentais sensíveis.
- **Base legal e minimização:** coleta-se apenas o necessário para a sessão de jogo.
- **Proteção:** PII cifrada em repouso (AES-256) e em trânsito (TLS); acesso restrito por RBAC.
- **Pseudoanonimização vs anonimização (slide 22):** usa-se **pseudoanonimização reversível**
  (cifra por chave) para permitir dashboards/ML sem expor o titular; a anonimização
  irreversível é alternativa para descarte analítico.
- **Retenção e descarte (slide 21):** política de expurgo de missões antigas e de `audit_log`
  após período definido (documentada em `SECURITY-OPS.md`), atendendo ao princípio de
  necessidade/temporalidade da LGPD.
- **Direitos do titular:** suporte a eliminação (deleção física) ou anonimização sob demanda.

---

## 4. Plano de Resiliência e Continuidade — Resposta a Incidentes — 3 pts

**Cenário de referência:** vazamento de credenciais (chave OpenAI e/ou senha Oracle expostas
em histórico de versionamento) — risco V4 da §1.2, detectado neste próprio projeto.

Fluxo baseado no **NIST SP 800-61** (Detecção → Contenção → Erradicação → Recuperação →
Lições aprendidas):

### 4.1 Detecção e análise
- Monitoramento de logs JSON: alertas de **5xx**, picos de **LOGIN_FAILURE**/`LOGIN_RATE_LIMIT`
  por IP (brute-force) e ações críticas na trilha `audit_log` ("quem fez o quê, quando, onde").
- Correlação por **Trace ID** liga o relato do cliente ao log do servidor.

### 4.2 Contenção (curto prazo)
1. **Revogar/rotacionar** imediatamente a chave OpenAI e a senha do usuário Oracle.
2. **Bloquear** o IP/ator suspeito (já limitado por rate limiting).
3. Reduzir `JWT_EXP_MINUTES` e, se necessário, **rotacionar `JWT_SECRET`** (invalida tokens
   ativos — força reautenticação).

### 4.3 Erradicação
1. **Purgar segredos do histórico git** (`git filter-repo`/BFG) e **force-push**.
2. Confirmar que `**/.env` está ignorado e que nenhum endpoint de teste/depuração ficou aberto.
3. Aplicar patches e revisar permissões (privilégio mínimo).

### 4.4 Recuperação
1. **Redeploy** com segredos novos vindos de secret manager / env (fail-fast garante que sobe
   só com tudo configurado).
2. Restaurar dados de backup íntegro, se houver corrupção; validar integridade da telemetria.
3. Monitoramento reforçado por janela de observação pós-incidente.

### 4.5 Lições aprendidas
- Pós-mortem registrado; matriz de risco (§1.2) e controles atualizados (ciclo PDCA — §3.1).
- Automatizar varredura de segredos no CI para impedir reincidência.

> Os passos operacionais detalhados (comandos de rotação, purga de histórico, geração de
> certificado TLS, variáveis de ambiente) estão em **`SECURITY-OPS.md`**.

---

## Anexo — Conformidade com `requisitos_cyber.txt` (status pós-implementação)

| Slide / Requisito | Status | Evidência |
|-------------------|--------|-----------|
| 5-7 Validação & Sanitização | ✅ | `web/dto/*`, `Sanitizer.java` — teste 400 |
| 8 Normalização por enum | ✅ | `order_type` validado contra `GameConstants.ORDER_TYPES` |
| 9 Buffer overflow/flooding | ✅ | `@Size` + `max-swallow-size` |
| 10 Erros seguros | ✅ | `GlobalExceptionHandler` — sem vazamento |
| 12 JWT | ✅ | `JwtService` (HS256, sem segredo no payload) |
| 13 OAuth2/Bearer + expiração | ✅ | `JwtAuthFilter`, `JWT_EXP_MINUTES` |
| 14 RBAC | ✅ | `SecurityConfig`, `Authz` — testes 401/403/200 |
| 16 HTTPS/TLS | ⚙️ | profile `tls` / reverse-proxy (`SECURITY-OPS.md`) |
| 17 Rate limit + Idempotency | ✅ | `RateLimitFilter`, `IdempotencyService` — testes 429 / mesma ordem |
| 18 CORS correto | ✅ | `CorsConfig` (allowlist, sem `*`) |
| 20 Cripto em repouso (AES/bcrypt) | ✅ | `CryptoService`, `BCryptPasswordEncoder` |
| 21 Retenção/descarte | ⚙️ | política documentada (`SECURITY-OPS.md`) |
| 22 Pseudoanonimização | ✅ | cifra reversível do `player_name` |
| 23 Exposição de segredos | ✅ | env fail-fast, `.gitignore` `**/.env`; rotação/purga documentadas |
| 25 Logging estruturado | ✅ | `logback-spring.xml` (JSON) + Trace ID |
| 26 Monitoramento/audit | ✅ | `AuditService`/`audit_log` + alertas brute-force/5xx |

**Legenda:** ✅ implementado e testado · ⚙️ implementado em código + passos operacionais
documentados (dependem de infraestrutura de deploy).

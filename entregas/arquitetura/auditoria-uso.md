# Auditoria de uso — Ground Control

> Data: 2026-06-09 · Escopo: o que está **de fato sendo usado** no monorepo, o que foi
> **podado**, e o **rename** da marca. Baseado em evidência direta (imports rastreados, grep
> workspace-wide, mapeamento `openapi` ↔ controllers Java ↔ hooks gerados), não em amostragem.

## TL;DR

- **Ground Control** é um jogo **em tempo real** (não por turnos): o backend Java avança a
  missão sozinho a cada 5s; o cliente Expo só faz *poll* do estado.
- Stack vivo: **jogo Expo** → **`api-client-react`** (cliente gerado) → **backend Java Spring**
  → H2 (dev) / Oracle (prod). `api-spec` gera o client via orval. Docker é o launcher real.
- **Podado** (morto, removido com build verde): 1 componente órfão, o pacote `lib/api-zod`
  (zero consumidores), 16 deps mortas do `catalog` (sobras do stack web Replit) e `zod`.
- **Rename** feito: marca de produto "Ares Mission Control" → "Ground Control"; package Java
  `com.aresmission` → `com.groundcontrol`. A **lore "ARES I"** (nave/missão a Marte) foi mantida.
- **Pendente de decisão (Tier 2):** 3 endpoints do backend que o cliente nunca chama
  (`/game/tick`, `/events/*`). Documentados abaixo; **não removidos** (a feature de eventos é
  viva no servidor).

---

## Arquitetura viva

```
┌────────────────────────┐      HTTP (Bearer JWT)      ┌──────────────────────────┐
│  Jogo (Expo Router)    │  ──────────────────────────▶│  Backend Java (Spring)   │
│  artifacts/ground-     │   useGetGameState (poll),    │  artifacts/api-server-   │
│  control               │   useStartMission, ...       │  java                    │
│                        │◀──────────────────────────── │                          │
│  @tanstack/react-query │   estado da missão + eventos │  MissionTickerService    │
└──────────┬─────────────┘                              │  @Scheduled(5s) → tick   │
           │ importa                                    │  GameEngine, EventEngine │
           ▼                                            │  OpenAI Advisor, JWT     │
┌────────────────────────┐   gera (orval, build-time)  └───────────┬──────────────┘
│ lib/api-client-react   │◀──── lib/api-spec ───────┐               │ JDBC
│ (cliente gerado)       │      (openapi.yaml)      │               ▼
└────────────────────────┘                          │      H2 (dev) / Oracle (prod)
                                                     └─ openapi.yaml é a fonte do client
```

| Camada | Pacote | Papel |
|---|---|---|
| Jogo (frontend) | `artifacts/ground-control` | Expo Router; rotas em `app/**`; UI + polling do estado |
| Backend | `artifacts/api-server-java` | Spring Boot (`com.groundcontrol`); motor da missão, IA, auth JWT |
| Cliente API | `lib/api-client-react` | hooks react-query gerados; importado por ~todas as rotas |
| Spec/codegen | `lib/api-spec` | `openapi.yaml` + orval → gera o client (só build-time) |
| Launcher | `start.sh`/`start.bat` → `docker compose` | sobe backend + Expo (tunnel) |

**Núcleo "tempo, não turnos":** `MissionTickerService.tick()` é `@Scheduled(fixedRate = 5000)`
— a cada 5s o servidor calcula o tempo decorrido e avança a missão (`GameEngineService.tickMission`).
O cliente **não** ticka; ele faz *poll* de `GET /game/{id}/state` e a UI re-renderiza. Os
eventos ativos chegam **dentro** do payload do estado (`state.activeEvents`).

**Módulos internos do jogo:** todos alcançáveis a partir de `app/**` (file-based routing) —
`context/MissionContext`, `context/SoundContext`, `hooks/{useColors,useSounds,useTutorialHints}`,
`utils/formatTime`, `constants/{colors,events}`, e os 10 componentes restantes. Assets: os 5
sons + ícone, usados via `require()`.

---

## O que foi removido (poda Tier 1)

Tudo abaixo foi removido com **typecheck + build + codegen verdes** e o client gerado
**inalterado** (prova de que era morto).

| Item | Por quê era morto |
|---|---|
| `components/KeyboardAwareScrollViewCompat.tsx` | 0 referências no app inteiro (shim órfão). A dep `react-native-keyboard-controller` continua viva (`app/_layout.tsx` usa `KeyboardProvider`). |
| `lib/api-zod` (pacote inteiro) | Schemas zod gerados com **zero consumidores** — nem o `api-client-react` o importa. Removidos também: o *target* `zod` em `orval.config.ts`, o pós-processamento no script `codegen`, e a project-reference no root `tsconfig.json`. |
| `zod` (dep) | Usado só pelo `api-zod` (morto). Removido de `ground-control` e do `catalog`. |
| 16 entradas do `catalog` em `pnpm-workspace.yaml` | Sobras do scaffold web Replit, 0 imports e não referenciadas por nenhum `package.json`: `@replit/vite-plugin-*` (3), `vite`, `@vitejs/plugin-react`, `@tailwindcss/vite`, `tailwindcss`, `wouter`, `framer-motion`, `drizzle-orm`, `class-variance-authority`, `clsx`, `tailwind-merge`, `lucide-react`, `@types/node`, `tsx`. |
| `minimumReleaseAgeExclude` (`@replit/*`, `stripe-replit-sync`) | Vestigial — só excluía pacotes Replit que não existem mais. |

Mantido de propósito: o bloco `overrides` do `pnpm-workspace.yaml` (strips de binários de
plataforma) — benefício de remover é ~zero e o risco/fricção é alto.

---

## Rename: "Ares Mission" → "Ground Control"

O nome do produto é **só "Ground Control"**. Tokens de marca/código são lexicalmente distintos
da lore, então o replace foi por token exato (nunca regex solta `ares`).

| Trocado | Para | Onde |
|---|---|---|
| `com.aresmission` | `com.groundcontrol` | package Java (68 arquivos movidos via `git mv`, histórico preservado), `logback-spring.xml`, `application.yaml`, `pom.xml` (groupId) |
| `AresMissionApplication[Tests]` | `GroundControlApplication[Tests]` | classe principal + teste |
| `"Ares Mission Control"` / `"Ares Mission ..."` | `"Ground Control"` | comentários de `start.sh`, `start.bat`, `docker-compose.yml`, `Dockerfile`; `pom.xml` `<description>` |

**Mantido intacto (lore / não-marca):** `ARES I`, `Ares I`, `Mars Ares I` (nome da nave/missão
a Marte — você é o "Ground Control" comandando a ARES I); `jdbc:h2:mem:ares` e o placeholder de
JWT (identificadores dev, não-marca); todo o vocabulário de **solar flares** em `entregas/ia/`.

Verificação pós-rename: `mvn test` → **BUILD SUCCESS** (o context Spring sobe sob o novo
package); `aresmission|ares mission` no código = **0**; `ARES I` = **18** (igual ao baseline);
`flares|solares` em `entregas/ia/` = **45** (intacto).

---

## Cobertura backend (endpoint ↔ cliente)

14 endpoints Java. Mapeamento path → hook gerado → uso no jogo:

| Endpoint | Hook gerado | Usado pelo cliente? |
|---|---|---|
| POST `/game/start` | `useStartMission` | ✅ briefing |
| GET `/game/{id}/state` | `useGetGameState` | ✅ polling central |
| POST `/game/{id}/pause` · `/resume` | `usePauseMission` · `useResumeMission` | ✅ tabs/index |
| POST `/orders/send` · GET `/orders/{id}` | `useSendOrder` · `useGetOrders` | ✅ orders |
| GET `/comms/{id}` | `useGetComms` | ✅ comms, crew |
| POST `/advisor` | `useRequestAdvisor` | ✅ advisor, game-over |
| **POST `/game/{id}/tick`** | `useTickMission` | ❌ **0 usos** — o servidor ticka sozinho (`@Scheduled` 5s) |
| **GET `/events/{id}`** | `useGetEvents` | ❌ **0 usos** — eventos já vêm em `state.activeEvents` |
| **POST `/events/{id}/resolve`** | `useResolveEvent` | ❌ **0 usos** — eventos resolvidos no servidor (expiração/tempestade) |
| GET `/health` · `/healthz` | `useHealthCheck[Alt]` | ❌ hook não usado, **mas** o endpoint é usado pelo healthcheck do `docker-compose` → manter |
| POST `/auth/login` | (sem hook) | ⚠️ não está no `openapi.yaml` → login via `custom-fetch` cru (`setAuthTokenGetter`). Usado, porém não tipado/gerado |

---

## Tier 2 — pendente de decisão (NÃO removido)

**Candidatos a endpoint morto-do-cliente:** `POST /game/{id}/tick`, `GET /events/{id}`,
`POST /events/{id}/resolve`.

⚠️ **Endpoint morto ≠ feature morta.** O subsistema de eventos é **vivo internamente**:
`EventEngineService` (ref. em 3 `.java`), `EventRepository` (5), `MissionEvent` (8) — o tick do
servidor aplica modificadores, penalidades e expiração de eventos. Só a **superfície HTTP** do
`EventController` (e seus 2 hooks) é que o cliente ignora.

Por isso **não foram removidos** automaticamente: mexem em `openapi.yaml` + controllers Java +
regeneração do orval, e podem ser usados por testes/debug. Recomendação caso queira enxugar:
- `/game/tick`: provavelmente só debug (o autoticker cobre o jogo). Avaliar manter como
  endpoint de teste/manual ou remover.
- `/events/*`: a leitura é redundante com `state.activeEvents`; a resolução manual não é usada
  pelo cliente. Remover só após confirmar que nenhum teste/integração depende.

*Limite:* esta cobertura é **nível-de-endpoint** (path→hook→uso), não alcançabilidade Java
classe-a-classe. Os 3 acima são o fio para um eventual passo "dead Java code", se quiser ir além.

---

## Como verificar (end-to-end)

```bash
pnpm install                      # lockfile sem api-zod/zod
pnpm run typecheck                # tsc --build (libs) + ground-control  → verde
cd lib/api-spec && pnpm run codegen   # regenera o client sem o target zod → verde
cd artifacts/api-server-java && mvn test   # BUILD SUCCESS (rename do package)
# redes de segurança do rename:
rg -ic 'aresmission|ares mission' -g '!entregas/**' .   # → 0
rg -c 'ARES I|Ares I' artifacts/ground-control artifacts/api-server-java   # → 18
# runtime (opcional): ./start.sh  → backend /api/health healthy + Expo
```

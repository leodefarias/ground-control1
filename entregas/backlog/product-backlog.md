# Entregável 2 — Product Backlog da Solução

## Ground Control — Diretor de Solo de Marte

**Disciplina:** Global Solution 2026 — FIAP
**Tema:** *Space Connect* · **ODS 9** — Indústria, Inovação e Infraestrutura
**Solução:** *Ground Control* — app Expo/React Native + API *Ares Mission* (Spring Boot, Java 21, Oracle, integração OpenAI)

### Integrantes

| Nome | RM |
|------|----|
| Leonardo de Farias | 555211 |
| Gustavo Laur | 556603 |
| Giancarlo Cestarolli | 555248 |

---

## 1. Visão do Produto

**Ground Control** é um *serious game* (EdTech) que forma profissionais para a **economia
espacial** usando a operação de Marte como laboratório. O jogador assume o papel de **Diretor
de Solo**: transmite ordens que sobem com **atraso de sinal**, recebe **telemetria**
descendente, perde o canal em **blackout** (tempestade solar) e, no silêncio, a **tripulação
age de forma autônoma** — com uma **IA generativa** analisando cada decisão.

**Objetivo da 1ª versão (MVP):** entregar um **núcleo jogável, fiel e seguro** — autenticar,
iniciar missão, enviar ordens com atraso, ler telemetria, sobreviver a eventos/blackout e
encerrar a missão — com **segurança e privacidade (LGPD) desde o primeiro commit**. O
conselheiro de IA e refinamentos de experiência entram como incrementos imediatos.

---

## 2. Legenda de Priorização e Estimativa

**Prioridade (MoSCoW):**

| Sigla | Significado | Uso na v1 |
|-------|-------------|-----------|
| 🔴 **M** — Must | Indispensável; sem isso não há produto | Núcleo do MVP |
| 🟡 **S** — Should | Alto valor; entra assim que o Must fechar | Incremento 1 |
| 🟢 **C** — Could | Desejável; entra se houver espaço | Incremento 2 |
| ⚪ **W** — Won't (now) | Fora do escopo da v1; backlog futuro | Próximas releases |

**Story Points (Fibonacci):** `1, 2, 3, 5, 8, 13` — esforço relativo (complexidade +
incerteza + volume), **não** horas. Referência: `1` = trivial · `3` = padrão · `8` = grande
· `13` = candidato a quebrar.

---

## 3. Épicos

| ID | Épico | Descrição | Prioridade |
|----|-------|-----------|------------|
| **E1** | Acesso & Identidade | Autenticação, papéis (RBAC) e escopo de sessão | 🔴 M |
| **E2** | Ciclo de Missão | Iniciar, avançar turnos (tick), estado, pausar/retomar, encerrar | 🔴 M |
| **E3** | Comando & Atraso de Sinal | Fila de ordens, latência uplink, idempotência | 🔴 M |
| **E4** | Telemetria & Tripulação | Downlink de recursos e vitais da tripulação | 🔴 M |
| **E5** | Eventos & Blackout | Tempestade solar, perda de canal e autonomia da nave | 🟡 S |
| **E6** | Conselheiro de IA | Advisor generativo (OpenAI) que analisa decisões | 🟡 S |
| **E7** | Segurança, Privacidade & Operação | LGPD, auditoria, rate limiting, suporte técnico | 🔴 M |

---

## 4. Histórias de Usuário

> Formato: **Como [usuário], quero [funcionalidade], para [benefício].**
> Cada história traz prioridade MoSCoW, Story Points e critérios de aceite testáveis.

---

### E1 — Acesso & Identidade

#### US-01 · Iniciar missão como jogador anônimo 🔴 M · **SP 3**
**Como** Diretor de Solo, **quero** começar uma nova missão informando só meu nome de jogador,
**para** entrar no jogo rapidamente, sem cadastro burocrático.

**Critérios de aceite**
- Dado que informo um nome válido, quando inicio a missão, então recebo um **token de sessão (JWT)** escopado àquela missão e caio direto no painel.
- Dado um nome vazio ou acima do limite, quando tento iniciar, então recebo erro de validação **400** e mensagem clara.
- Dado o token recebido, quando ele expira, então as ações passam a exigir nova sessão.

#### US-02 · Login de operação com papéis (RBAC) 🔴 M · **SP 5**
**Como** Admin ou Analista, **quero** autenticar com usuário e senha, **para** acessar funções
de operação conforme meu papel.

**Critérios de aceite**
- Dado credenciais válidas, quando faço login, então recebo um JWT com meu papel (**ADMIN** ou **ANALISTA**).
- Dada uma senha incorreta, quando faço login, então recebo **401** e a senha **nunca** trafega/armazena em texto puro (hash bcrypt).
- Dado um Analista, quando tento uma ação exclusiva de Admin, então recebo **403** (privilégio mínimo).

#### US-03 · Isolamento de missão por posse 🔴 M · **SP 3**
**Como** Diretor de Solo, **quero** que minha missão seja acessível só por mim (ou Admin),
**para** que ninguém interfira no meu jogo.

**Critérios de aceite**
- Dado meu token, quando acesso **outra** missão, então recebo **403**.
- Dado um Admin, quando acessa qualquer missão, então recebe **200** (supervisão).

---

### E2 — Ciclo de Missão

#### US-04 · Iniciar e visualizar o estado da missão 🔴 M · **SP 5**
**Como** Diretor de Solo, **quero** iniciar uma missão e ver seu estado completo, **para**
acompanhar recursos, fase e tripulação em um só painel.

**Critérios de aceite**
- Dado que inicio a missão, quando ela é criada, então recebo o estado inicial (fase, recursos, tripulação, dia/turno).
- Dado uma missão ativa, quando consulto o estado, então recebo dados consistentes e atualizados do servidor (fonte da verdade).
- Dado um `missionId` inexistente, quando consulto, então recebo **404**.

#### US-05 · Avançar o tempo da missão (tick) 🔴 M · **SP 5**
**Como** Diretor de Solo, **quero** avançar os turnos da missão, **para** que o tempo passe,
recursos sejam consumidos e eventos possam ocorrer.

**Critérios de aceite**
- Dado uma missão ativa, quando ocorre um tick, então recursos/vitais são recalculados pelo motor do servidor e o turno avança.
- Dado que um recurso crítico chega a zero, quando o tick processa, então a missão sinaliza condição de falha/fim.
- Dado um tick, quando ele é aplicado, então o resultado é determinístico e auditável.

#### US-06 · Pausar e retomar a missão 🟡 S · **SP 2**
**Como** Diretor de Solo, **quero** pausar e retomar a missão, **para** interromper a sessão
sem perder progresso.

**Critérios de aceite**
- Dado uma missão ativa, quando pauso, então o relógio para e nenhuma ordem/evento é processado.
- Dado uma missão pausada, quando retomo, então o estado continua exatamente de onde parou.

#### US-07 · Encerramento de missão e tela de resultado 🟡 S · **SP 3**
**Como** Diretor de Solo, **quero** ver uma tela de fim de missão (vitória/derrota) com
resumo, **para** entender o desfecho e aprender com ele.

**Critérios de aceite**
- Dada uma condição de fim, quando ela é atingida, então a missão é marcada como encerrada e exibe o resultado.
- Dado o encerramento, quando vejo a tela, então há um resumo das decisões/desfecho.

---

### E3 — Comando & Atraso de Sinal

#### US-08 · Enviar ordens com atraso de sinal 🔴 M · **SP 8**
**Como** Diretor de Solo, **quero** enviar ordens que demoram a chegar à nave, **para**
vivenciar a física real da comunicação solo↔espaço.

**Critérios de aceite**
- Dado que envio uma ordem, quando ela é aceita, então entra em uma **fila** e só executa em um turno futuro (latência de uplink).
- Dada a fila, quando consulto minhas ordens, então vejo status (pendente/em trânsito/executada).
- Dado o atraso, quando a ordem chega, então é aplicada ao estado no turno correto.

#### US-09 · Idempotência de comandos (anti-replay) 🔴 M · **SP 5**
**Como** Diretor de Solo, **quero** que reenvios da mesma ordem não a dupliquem, **para**
não corromper a missão por falha de rede.

**Critérios de aceite**
- Dada uma ordem com **Idempotency-Key**, quando a reenvio, então o servidor registra **uma única** ordem.
- Dado um replay malicioso da mesma chave, quando recebido, então é rejeitado/ignorado e fica na auditoria.

#### US-10 · Bloqueio de comandos durante blackout 🟡 S · **SP 3**
**Como** Diretor de Solo, **quero** que o sistema rejeite ordens durante o blackout, **para**
respeitar a perda real de canal.

**Critérios de aceite**
- Dado um blackout ativo, quando tento enviar ordem, então recebo recusa explícita e a tentativa é auditada.
- Dado o fim do blackout, quando o canal volta, então o envio de ordens é reabilitado.

---

### E4 — Telemetria & Tripulação

#### US-11 · Receber telemetria de recursos 🔴 M · **SP 5**
**Como** Diretor de Solo, **quero** ver a telemetria de recursos da nave (energia, oxigênio,
água, combustível), **para** decidir com base no estado real.

**Critérios de aceite**
- Dada uma missão ativa, quando abro o painel, então vejo os recursos atuais com unidade e tendência.
- Dado um recurso em nível crítico, quando exibido, então há destaque visual de alerta.

#### US-12 · Acompanhar vitais da tripulação 🔴 M · **SP 3**
**Como** Diretor de Solo, **quero** ver o estado/vitais de cada tripulante, **para** proteger
a vida da equipe nas decisões.

**Critérios de aceite**
- Dada a tela de tripulação, quando a abro, então vejo cada membro com status (saúde/condição).
- Dado um tripulante em risco, quando exibido, então recebo indicação clara de prioridade.

#### US-13 · Registro de comunicações (comms log) 🟢 C · **SP 3**
**Como** Diretor de Solo, **quero** um histórico de mensagens trocadas com a nave, **para**
acompanhar a narrativa e revisar o que foi comunicado.

**Critérios de aceite**
- Dada uma missão, quando consulto o log, então vejo mensagens em ordem cronológica com origem (solo/nave).
- Dado um blackout, quando ele ocorre, então o log indica a interrupção do canal.

---

### E5 — Eventos & Blackout

#### US-14 · Eventos de missão para resolver 🟡 S · **SP 5**
**Como** Diretor de Solo, **quero** que surjam eventos (falhas, anomalias) exigindo decisão,
**para** que o jogo teste minha capacidade de operação sob pressão.

**Critérios de aceite**
- Dado o avanço da missão, quando um evento dispara, então ele aparece com opções de resolução.
- Dada uma resolução escolhida, quando confirmada, então o estado é afetado conforme a decisão e o evento é fechado.
- Dado um evento não resolvido a tempo, quando o prazo expira, então há consequência automática.

#### US-15 · Blackout por tempestade solar 🟡 S · **SP 5**
**Como** Diretor de Solo, **quero** vivenciar blackouts que cortam meu canal, **para**
entender a dependência e o risco da comunicação espacial.

**Critérios de aceite**
- Dado um gatilho de tempestade solar, quando ocorre, então o canal entra em blackout por uma janela de turnos.
- Durante o blackout, quando tento agir, então o painel sinaliza "sem sinal" e comandos ficam bloqueados (ver US-10).

#### US-16 · Autonomia da tripulação no silêncio 🟡 S · **SP 8**
**Como** Educador/Jogador, **quero** que a tripulação tome decisões sozinha durante o
blackout, **para** ensinar que sistemas remotos precisam operar sem supervisão.

**Critérios de aceite**
- Dado um blackout, quando o canal está mudo, então o motor de autonomia aplica decisões plausíveis ao estado.
- Dado o retorno do canal, quando o blackout termina, então o jogador recebe um resumo do que a tripulação fez.

---

### E6 — Conselheiro de IA

#### US-17 · Conselheiro de IA analisa decisões 🟡 S · **SP 8**
**Como** Diretor de Solo, **quero** consultar um conselheiro de IA sobre a situação da missão,
**para** receber análise e recomendações que apoiem meu aprendizado.

**Critérios de aceite**
- Dada uma missão válida, quando peço análise, então recebo um parecer contextual ao estado atual da missão.
- Dada a consulta, quando processada, então o pedido é escopado ao meu `missionId` validado (sem vazar outras missões).
- Dada uma resposta de IA, quando exibida, então fica registrada para revisão posterior.

#### US-18 · Proteção do advisor contra abuso e prompt injection 🟡 S · **SP 5**
**Como** Operador/Educador, **quero** que o advisor seja protegido contra abuso de uso e
injeção de prompt, **para** controlar custo e impedir desvio da IA.

**Critérios de aceite**
- Dado um volume excessivo de chamadas, quando excede o limite, então o servidor responde **429** (rate limiting).
- Dada uma entrada maliciosa, quando recebida, então é validada/sanitizada e o escopo permanece restrito à missão.

---

### E7 — Segurança, Privacidade & Operação

#### US-19 · Privacidade do nome do jogador (LGPD) 🔴 M · **SP 5**
**Como** Aprendiz, **quero** que meu nome de jogador (PII) seja protegido, **para** ter minha
privacidade respeitada conforme a LGPD.

**Critérios de aceite**
- Dado meu nome de jogador, quando armazenado, então é **cifrado em repouso (AES-256)**.
- Dado o tráfego, quando dados sensíveis trafegam, então usam **HTTPS/TLS**.
- Dado um pedido de descarte, quando aplicável, então há política de retenção/expurgo definida.

#### US-20 · Trilha de auditoria de ações críticas 🔴 M · **SP 5**
**Como** Admin, **quero** uma trilha de auditoria de quem fez o quê e quando, **para**
investigar incidentes e garantir integridade.

**Critérios de aceite**
- Dada uma ação crítica (login, ordem, resolução de evento), quando ocorre, então é registrada no **audit_log** com ator, ação, horário e Trace ID.
- Dada uma tentativa negada (403/401), quando acontece, então também é auditada.

#### US-21 · Operação de suporte e diagnóstico (health) 🟢 C · **SP 2**
**Como** Operador de Suporte, **quero** verificar a saúde do sistema e investigar problemas,
**para** manter o serviço disponível e responder a incidentes.

**Critérios de aceite**
- Dado o endpoint de health, quando consultado, então retorna status do serviço sem exigir autenticação.
- Dado um incidente, quando investigo, então consigo correlacionar logs estruturados por Trace ID.

#### US-22 · Painel/relatório do educador ⚪ W (futuro) · **SP 8**
**Como** Educador, **quero** acompanhar o desempenho dos aprendizes em turma, **para** avaliar
o aprendizado e orientar a evolução.

**Critérios de aceite**
- Dado um conjunto de missões, quando abro o painel, então vejo métricas agregadas (decisões, desfechos, tempo).
- Dado um aprendiz, quando seleciono, então vejo seu histórico respeitando privacidade (dados pseudoanonimizados).

---

## 5. Backlog Priorizado (Visão Consolidada)

> Ordenado por prioridade e dependência. A faixa **v1 (MVP)** define a primeira versão.

| Ordem | ID | História | Épico | Prioridade | SP | Release |
|:-----:|----|----------|:-----:|:----------:|:--:|:-------:|
| 1 | US-01 | Iniciar missão (jogador anônimo) | E1 | 🔴 M | 3 | **v1 — MVP** |
| 2 | US-19 | Privacidade do nome (LGPD/AES-256) | E7 | 🔴 M | 5 | **v1 — MVP** |
| 3 | US-02 | Login de operação (RBAC) | E1 | 🔴 M | 5 | **v1 — MVP** |
| 4 | US-03 | Isolamento de missão por posse | E1 | 🔴 M | 3 | **v1 — MVP** |
| 5 | US-04 | Iniciar e ver estado da missão | E2 | 🔴 M | 5 | **v1 — MVP** |
| 6 | US-05 | Avançar o tempo (tick) | E2 | 🔴 M | 5 | **v1 — MVP** |
| 7 | US-11 | Telemetria de recursos | E4 | 🔴 M | 5 | **v1 — MVP** |
| 8 | US-12 | Vitais da tripulação | E4 | 🔴 M | 3 | **v1 — MVP** |
| 9 | US-08 | Ordens com atraso de sinal | E3 | 🔴 M | 8 | **v1 — MVP** |
| 10 | US-09 | Idempotência de comandos | E3 | 🔴 M | 5 | **v1 — MVP** |
| 11 | US-20 | Trilha de auditoria | E7 | 🔴 M | 5 | **v1 — MVP** |
| 12 | US-06 | Pausar e retomar | E2 | 🟡 S | 2 | Incremento 1 |
| 13 | US-07 | Encerramento e resultado | E2 | 🟡 S | 3 | Incremento 1 |
| 14 | US-14 | Eventos de missão | E5 | 🟡 S | 5 | Incremento 1 |
| 15 | US-15 | Blackout (tempestade solar) | E5 | 🟡 S | 5 | Incremento 1 |
| 16 | US-10 | Bloqueio de ordens no blackout | E3 | 🟡 S | 3 | Incremento 1 |
| 17 | US-16 | Autonomia da tripulação | E5 | 🟡 S | 8 | Incremento 1 |
| 18 | US-17 | Conselheiro de IA | E6 | 🟡 S | 8 | Incremento 1 |
| 19 | US-18 | Proteção do advisor (rate limit/injeção) | E6 | 🟡 S | 5 | Incremento 1 |
| 20 | US-13 | Registro de comunicações | E4 | 🟢 C | 3 | Incremento 2 |
| 21 | US-21 | Operação/health & diagnóstico | E7 | 🟢 C | 2 | Incremento 2 |
| 22 | US-22 | Painel do educador | E7 | ⚪ W | 8 | Futuro |

---

## 6. Resumo de Esforço

**Por release**

| Release | Histórias | Story Points |
|---------|:---------:|:------------:|
| **v1 — MVP** (Must) | 11 | **52** |
| Incremento 1 (Should) | 8 | 39 |
| Incremento 2 (Could) | 2 | 5 |
| Futuro (Won't-now) | 1 | 8 |
| **Total** | **22** | **104** |

**Por épico**

| Épico | Story Points |
|-------|:------------:|
| E1 — Acesso & Identidade | 11 |
| E2 — Ciclo de Missão | 15 |
| E3 — Comando & Atraso de Sinal | 16 |
| E4 — Telemetria & Tripulação | 11 |
| E5 — Eventos & Blackout | 18 |
| E6 — Conselheiro de IA | 13 |
| E7 — Segurança, Privacidade & Operação | 20 |

---

## 7. Justificativa da Priorização

A **v1 (MVP)** entrega o **laço de jogo mínimo e seguro**: o jogador autentica, inicia a
missão, lê telemetria, comanda **com atraso de sinal** e o tempo avança — tudo sobre uma base
de **segurança e privacidade (LGPD, RBAC, auditoria)** tratada como Must, não como anexo.
Isso garante um produto **demonstrável, íntegro e adotável** desde a primeira entrega.

O **Incremento 1** adiciona a **tensão pedagógica** que diferencia o produto — eventos,
**blackout**, **autonomia** da tripulação e o **conselheiro de IA** — só depois que o núcleo
está estável. **Could** e **Futuro** reúnem refinamentos de experiência e a camada de
acompanhamento docente, valiosos porém não essenciais à primeira versão.

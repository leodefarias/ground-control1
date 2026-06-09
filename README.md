# Ground Control

Jogo de estratégia e simulação **em tempo real** (não por turnos) ambientado na missão
unidirecional **ARES I** rumo a Marte. Você é o **controle em terra**: comanda a nave a partir
da Terra, gerencia recursos e tripulação, e mantém a missão viva até a chegada.

> Projeto da **FIAP — Global Solution 2026**.

## 🚀 Sobre o jogo

A missão avança sozinha no servidor (um *tick* a cada 5 segundos) — o tempo corre, com ou sem
você. Como controle em terra, cabe a você:

- **Gerenciar recursos** da nave (oxigênio, energia) antes que acabem.
- **Cuidar da tripulação** (saúde e moral) sob estresse de uma viagem sem volta.
- **Responder a eventos** em tempo real — tempestades solares, falhas, crises — antes que expirem.
- **Enviar ordens** sujeitas a **atraso de sinal** (quanto mais longe de Marte, maior o delay).
- **Consultar o Advisor (JPL)**, um conselheiro de IA que analisa o estado da missão e orienta.

## 🛰️ Arquitetura

| Camada | Stack | Papel |
|---|---|---|
| App (mobile) | Expo / React Native (`artifacts/ground-control`) | Interface jogada via **Expo Go**; faz *poll* do estado da missão |
| Backend | Java Spring Boot (`artifacts/api-server-java`) | Motor da missão (tick agendado), IA Advisor, autenticação JWT |
| Banco | H2 em memória (dev) / Oracle (prod) | Persistência do estado |
| Cliente API | TypeScript gerado do OpenAPI (`lib/api-client-react`) | Ponte tipada entre app e backend |

Tudo é orquestrado por **Docker Compose**: serviço `backend` (porta `8080`) + serviço `app`/Expo
(porta `8081`, com tunnel para acesso de qualquer rede).

## ✅ Pré-requisitos

- **[Docker Desktop](https://docs.docker.com/get-docker/)** (com `docker compose` v2) — **a única
  coisa obrigatória no seu computador**. Não precisa instalar Node, pnpm, Java nem Maven: tudo
  roda dentro de containers.
- **App [Expo Go](https://expo.dev/go)** no celular (iOS ou Android) — para escanear o QR Code e
  jogar.

> ℹ️ Os containers rodam como `linux/amd64`. Em Macs Apple Silicon (M1/M2/M3) eles funcionam sob
> emulação (mais lento, mas funciona).

## ▶️ Como rodar

Na raiz do projeto:

**Linux / macOS**
```bash
./start.sh
```

**Windows**
```bat
start.bat
```
(ou dê duplo-clique no `start.bat`)

**Alternativa manual** (qualquer SO)
```bash
docker compose up --build
```

O script de inicialização:
1. Verifica se o Docker está instalado e disponível.
2. Cria o arquivo `.env` a partir do `.env.example` (se ainda não existir).
3. Sobe os containers do backend e do frontend.

> ⏳ A **primeira execução** baixa as imagens e compila o backend — pode demorar alguns minutos.
> Quando o Expo subir no terminal, **escaneie o QR Code com o app Expo Go**. Pronto: o jogo abre
> no seu celular.

## ⚙️ Configuração (`.env`)

Os valores padrão de **desenvolvimento já funcionam de imediato** — o backend sobe com **H2 em
memória** (dados efêmeros, sem necessidade de Oracle nem de segredos reais).

Variável opcional relevante:

- **`OPENAI_API_KEY`** — habilita o **Advisor (JPL)** e as mensagens da tripulação geradas por IA.
  Sem ela, esses recursos ficam desligados (o resto do jogo funciona normalmente).

Para **produção**: defina `SPRING_PROFILES_ACTIVE=prod` e preencha as credenciais do Oracle e os
segredos reais. A lista completa de variáveis está documentada em [`.env.example`](.env.example).

## 📁 Estrutura do repositório

```
.
├── artifacts/
│   ├── ground-control/     # App Expo / React Native (o jogo)
│   └── api-server-java/    # Backend Java Spring Boot (motor da missão)
├── lib/
│   ├── api-spec/           # openapi.yaml + orval (geração do cliente)
│   └── api-client-react/   # Cliente de API gerado (usado pelo app)
├── entregas/               # Entregas acadêmicas (arquitetura, backlog, cyber, IA)
├── docker/                 # Entrypoint do container do frontend
├── docker-compose.yml      # Orquestração (backend + app)
├── start.sh / start.bat    # Launchers (Docker)
└── .env.example            # Modelo de configuração
```

## 👥 Integrantes do grupo

| Nome | RM |
|---|---|
| Leonardo de Farias | 555211 |
| Gustavo Laur | 556603 |
| Giancarlo Cestarolli | 555248 |

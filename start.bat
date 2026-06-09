@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

:: Ground Control launcher (Docker).
:: Builds + runs backend (Java) and frontend (Expo tunnel) in containers.
:: Runs everywhere: only Docker Desktop required — no Node/pnpm/Java/Maven on the host.

:: ---------- Docker check ----------
where docker >nul 2>&1
if %errorlevel% neq 0 (
    echo [!] Docker nao encontrado. Instale o Docker Desktop:
    echo     https://docs.docker.com/get-docker/
    pause
    exit /b 1
)
docker compose version >nul 2>&1
if %errorlevel% neq 0 (
    echo [!] 'docker compose' nao disponivel. Atualize o Docker Desktop ^(compose v2^).
    pause
    exit /b 1
)

:: ---------- .env ----------
if not exist "%~dp0.env" (
    echo [*] Criando .env a partir de .env.example...
    copy /y "%~dp0.env.example" "%~dp0.env" >nul
    echo     Padrao dev: backend usa H2 em memoria ^(sem Oracle, dados efemeros^).
    echo     Para Oracle real, defina SPRING_PROFILES_ACTIVE=prod + ORACLE_* no .env.
    echo     Defina OPENAI_API_KEY em .env para habilitar o Advisor JPL.
)

findstr /r "^OPENAI_API_KEY=..*" "%~dp0.env" >nul 2>&1
if %errorlevel% neq 0 (
    echo.
    echo   AVISO: OPENAI_API_KEY vazia em .env.
    echo   Advisor JPL e mensagens da tripulacao nao vao funcionar.
    echo.
)

:: ---------- up ----------
echo [*] Subindo containers ^(backend Java + Expo tunnel^)...
echo     Primeira execucao baixa imagens e compila — pode demorar.
echo     Quando o Expo subir, escaneie o QR com o app Expo Go.
echo.
docker compose up --build

endlocal

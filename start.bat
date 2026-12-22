@echo off
setlocal EnableExtensions
cd /d "%~dp0"
set "ROOT=%CD%"
set "MODE=auto"
set "OPEN_BROWSER=1"

:parse_args
if "%~1"=="" goto args_done
if /I "%~1"=="--docker" (
  set "MODE=docker"
  shift
  goto parse_args
)
if /I "%~1"=="--local" (
  set "MODE=local"
  shift
  goto parse_args
)
if /I "%~1"=="--no-browser" (
  set "OPEN_BROWSER=0"
  shift
  goto parse_args
)
if /I "%~1"=="--help" goto usage
if /I "%~1"=="-h" goto usage
echo Unknown option: %~1
echo.
goto usage

:args_done
if /I "%MODE%"=="auto" goto detect_mode
goto mode_chosen

:detect_mode
where docker >nul 2>&1
if errorlevel 1 goto use_local
docker info >nul 2>&1
if errorlevel 1 goto use_local
docker compose version >nul 2>&1
if errorlevel 1 goto use_local
set "MODE=docker"
goto mode_chosen

:use_local
set "MODE=local"

:mode_chosen
if /I "%MODE%"=="docker" goto docker_mode
if /I "%MODE%"=="local" goto local_mode
echo [ERROR] Unknown mode: %MODE%
exit /b 2

rem ---------------------------------------------------------------------------
rem Docker Compose mode: PostgreSQL/PostGIS + backend + dashboard
rem ---------------------------------------------------------------------------
:docker_mode
where docker >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Docker CLI was not found. Install Docker Desktop or run: start.bat --local
  exit /b 1
)
docker info >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Docker daemon is not running. Start Docker Desktop or run: start.bat --local
  exit /b 1
)
if not exist ".env" (
  copy /Y ".env.example" ".env" >nul
  echo Created root .env from .env.example
)
echo Starting JanDrishti with Docker Compose (first run builds images)...
docker compose up --build -d
if errorlevel 1 (
  echo [ERROR] docker compose up failed.
  exit /b 1
)
echo Waiting for backend health at http://localhost:8000/health ...
call :wait_health "http://localhost:8000/health" 120
if errorlevel 1 (
  echo [ERROR] Backend did not become healthy. Recent backend logs:
  docker compose logs --tail=40 backend
  exit /b 1
)
echo Seeding demo data ^(idempotent^)...
docker compose exec -T backend python -m app.seed
if errorlevel 1 (
  echo [ERROR] Demo seed failed.
  exit /b 1
)
call :wait_health "http://localhost:5173" 45
if errorlevel 1 echo [WARN] Dashboard is still starting; open http://localhost:5173 in a few seconds.
call :print_ready "http://localhost:8000" "http://localhost:5173"
echo   Mode       : Docker Compose
echo   Stop       : docker compose down
if "%OPEN_BROWSER%"=="1" start "" "http://localhost:5173"
exit /b 0

rem ---------------------------------------------------------------------------
rem Local mode: Python venv + SQLite + Vite dev server (no Docker required)
rem ---------------------------------------------------------------------------
:local_mode
set "PY_CMD="
where py >nul 2>&1
if not errorlevel 1 set "PY_CMD=py -3"
if not defined PY_CMD (
  where python >nul 2>&1
  if not errorlevel 1 set "PY_CMD=python"
)
if not defined PY_CMD (
  echo [ERROR] Python 3.11+ was not found on PATH. Install Python and retry.
  exit /b 1
)
%PY_CMD% -c "import sys; raise SystemExit(0 if sys.version_info >= (3, 11) else 1)" >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Python 3.11+ is required.
  exit /b 1
)
where npm >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Node.js 20+ / npm was not found on PATH. Install Node.js and retry.
  exit /b 1
)

if not exist "%ROOT%\backend\.venv\Scripts\python.exe" (
  echo Creating backend virtual environment...
  %PY_CMD% -m venv "%ROOT%\backend\.venv"
  if errorlevel 1 (
    echo [ERROR] Could not create backend\.venv.
    exit /b 1
  )
)
set "VENV_PY=%ROOT%\backend\.venv\Scripts\python.exe"
if not exist "%ROOT%\backend\.venv\.jandrishti-deps-ok" (
  echo Installing backend Python dependencies...
  "%VENV_PY%" -m pip install --disable-pip-version-check -q -r "%ROOT%\backend\requirements-dev.txt"
  if errorlevel 1 (
    echo [ERROR] pip install failed. Check your network connection.
    exit /b 1
  )
  type nul > "%ROOT%\backend\.venv\.jandrishti-deps-ok"
)
if not exist "%ROOT%\dashboard\node_modules" (
  echo Installing dashboard npm dependencies...
  pushd "%ROOT%\dashboard"
  call npm install
  if errorlevel 1 (
    popd
    echo [ERROR] npm install failed. Check your network connection.
    exit /b 1
  )
  popd
)

if not exist "%ROOT%\backend\var" mkdir "%ROOT%\backend\var"
set "DATABASE_URL=sqlite+pysqlite:///./var/jandrishti.db"
set "AUTO_CREATE_TABLES=true"
set "OTP_DEV_MODE=true"
if not defined MEDIA_ROOT set "MEDIA_ROOT=./var/media"

echo Preparing local SQLite demo database ^(idempotent seed^)...
pushd "%ROOT%\backend"
"%VENV_PY%" -m app.seed
if errorlevel 1 (
  popd
  echo [ERROR] Demo seed failed.
  exit /b 1
)
popd

echo Launching backend window on http://127.0.0.1:8000 ...
start "JanDrishti API" /D "%ROOT%\backend" cmd /k ""%VENV_PY%" -m uvicorn app.main:app --host 127.0.0.1 --port 8000"
call :wait_health "http://127.0.0.1:8000/health" 60
if errorlevel 1 (
  echo [ERROR] Backend did not become healthy. Check the "JanDrishti API" window for errors.
  exit /b 1
)

echo Launching dashboard window on http://127.0.0.1:5173 ...
start "JanDrishti Dashboard" /D "%ROOT%\dashboard" cmd /k "npm run dev -- --host 127.0.0.1 --port 5173 --strictPort"
call :wait_health "http://127.0.0.1:5173" 60
if errorlevel 1 echo [WARN] Dashboard is still starting; check the "JanDrishti Dashboard" window.

call :print_ready "http://localhost:8000" "http://localhost:5173"
echo   Mode       : Local ^(SQLite fallback, data in backend\var^)
echo   Stop       : close the "JanDrishti API" and "JanDrishti Dashboard" windows
if "%OPEN_BROWSER%"=="1" start "" "http://localhost:5173"
exit /b 0

rem ---------------------------------------------------------------------------
rem Helpers
rem ---------------------------------------------------------------------------
:wait_health
set "HEALTH_URL=%~1"
set /a HEALTH_TRIES=%~2
:wait_health_loop
powershell -NoProfile -ExecutionPolicy Bypass -Command "try { $r = Invoke-WebRequest -UseBasicParsing -Uri '%HEALTH_URL%' -TimeoutSec 2; if ($r.StatusCode -ge 200 -and $r.StatusCode -lt 400) { exit 0 } else { exit 1 } } catch { exit 1 }" >nul 2>&1
if not errorlevel 1 exit /b 0
set /a HEALTH_TRIES-=1
if %HEALTH_TRIES% LEQ 0 exit /b 1
timeout /t 1 /nobreak >nul 2>&1
goto wait_health_loop

:print_ready
echo.
echo JanDrishti is ready.
echo   API        : %~1
echo   API docs   : %~1/docs
echo   Dashboard  : %~2
echo   Operator   : +91 9000000001  /  OTP 123456 ^(dev OTP mode^)
echo   Citizen    : +91 9876543210  /  OTP 123456
echo   Android    : cd android ^&^& gradlew.bat :app:installDebug  ^(emulator/device required^)
echo.
exit /b 0

:usage
echo Usage: start.bat [--docker ^| --local] [--no-browser]
echo.
echo   --docker      Start PostgreSQL/PostGIS + backend + dashboard with Docker Compose.
echo   --local       Use local Python venv + SQLite + Vite dev server ^(no Docker^).
echo   --no-browser  Do not open the dashboard in the default browser.
echo   --help        Show this help.
echo.
echo With no flags, Docker is used when Docker Desktop is running; otherwise local mode is used.
echo The Android app is built/installed separately from android\ ^(emulator or device required^).
exit /b 0

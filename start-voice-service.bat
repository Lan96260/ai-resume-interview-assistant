@echo off
setlocal EnableDelayedExpansion

REM =====================================================
REM start-voice-service.bat
REM Auto-start the ASR/TTS voice sidecar (uvicorn on port 8001).
REM Idempotent: if the port is already listening, do nothing.
REM Custom port: pass as %1 or use env VOICE_SERVICE_PORT.
REM =====================================================

set "PORT=%~1"
if "%PORT%"=="" set "PORT=%VOICE_SERVICE_PORT%"
if "%PORT%"=="" set "PORT=8001"

set "VOICE_DIR=%~dp0voice-service"

netstat -ano | findstr ":%PORT% " | findstr "LISTENING" >nul 2>nul
if not errorlevel 1 (
  echo [voice-service] already listening on port %PORT%, skip.
  exit /b 0
)

where python >nul 2>nul
set "PY_EXE="
python -c "import uvicorn" >nul 2>nul
if not errorlevel 1 set "PY_EXE=python"
if not defined PY_EXE (
  py -3 -c "import uvicorn" >nul 2>nul
  if not errorlevel 1 set "PY_EXE=py -3"
)
if not defined PY_EXE (
  echo [voice-service] no python with uvicorn found in PATH, skip autostart.
  exit /b 2
)

if not exist "%VOICE_DIR%\main.py" (
  echo [voice-service] voice-service directory not found: %VOICE_DIR%
  exit /b 3
)

echo [voice-service] starting uvicorn on 0.0.0.0:%PORT% ... (interpreter: !PY_EXE!)
start "voice-service-%PORT%" /min cmd /c "cd /d ""%VOICE_DIR%"" && !PY_EXE! -m uvicorn main:app --host 0.0.0.0 --port %PORT%"
exit /b 0
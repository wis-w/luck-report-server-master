@echo off
setlocal EnableExtensions

cd /d "%~dp0"
set "PID_FILE=%CD%\luck-report.pid"

if not exist "%PID_FILE%" (
    echo [INFO] Luck-Report is not running
    endlocal
    exit /b 0
)

set /p APP_PID=<"%PID_FILE%"
if not defined APP_PID (
    del /q "%PID_FILE%" >nul 2>&1
    echo [INFO] PID file was empty and has been removed
    endlocal
    exit /b 0
)

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$pidValue = %APP_PID%; $p = Get-Process -Id $pidValue -ErrorAction SilentlyContinue; if (-not $p) { exit 1 }; Stop-Process -Id $pidValue -Force -ErrorAction SilentlyContinue; Start-Sleep -Milliseconds 500; if (Get-Process -Id $pidValue -ErrorAction SilentlyContinue) { exit 2 } else { exit 0 }"
set "RC=%ERRORLEVEL%"

if "%RC%"=="0" (
    del /q "%PID_FILE%" >nul 2>&1
    echo [INFO] Luck-Report stopped
    endlocal
    exit /b 0
)
if "%RC%"=="1" (
    del /q "%PID_FILE%" >nul 2>&1
    echo [INFO] Luck-Report is not running; stale PID file removed
    endlocal
    exit /b 0
)

echo [ERROR] Failed to stop Luck-Report, PID=%APP_PID%
endlocal
exit /b 1

@echo off
setlocal EnableExtensions

cd /d "%~dp0"
set "APP_HOME=%CD%"
set "PID_FILE=%APP_HOME%\luck-report.pid"
set "JAR_FILE=%APP_HOME%\lib\luck-report-pub.jar"

if not exist "%JAR_FILE%" (
    echo [ERROR] Missing %JAR_FILE%
    echo [ERROR] Build first: mvn -Pdist -pl luck-report-pub -am clean package -DskipTests
    exit /b 1
)

if exist "%PID_FILE%" (
    set /p OLD_PID=<"%PID_FILE%"
    powershell -NoProfile -Command "if (Get-Process -Id %OLD_PID% -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }" >nul 2>&1
    if not errorlevel 1 (
        echo [INFO] Luck-Report is already running, PID=%OLD_PID%
        exit /b 0
    )
    del /q "%PID_FILE%" >nul 2>&1
)

if not exist "%APP_HOME%\logs" mkdir "%APP_HOME%\logs"
set "LR_JAVA_CMD=java"
if defined JAVA_HOME set "LR_JAVA_CMD=%JAVA_HOME%\bin\java.exe"
set "LR_HOME=%APP_HOME%"
set "LR_PID_FILE=%PID_FILE%"
set "LR_JAVA_OPTS=%JAVA_OPTS%"

echo [INFO] Starting Luck-Report...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$argList = @(); if ($env:LR_JAVA_OPTS) { $argList += ($env:LR_JAVA_OPTS -split '\s+' | Where-Object { $_ }) }; $argList += @('-Dlogging.config=file:./config/log4j2.xml', '-cp', 'lib\*', 'com.luck.report.pub.LuckReportApplication'); $p = Start-Process -FilePath $env:LR_JAVA_CMD -WorkingDirectory $env:LR_HOME -ArgumentList $argList -RedirectStandardOutput (Join-Path $env:LR_HOME 'logs\console.log') -RedirectStandardError (Join-Path $env:LR_HOME 'logs\console-error.log') -WindowStyle Hidden -PassThru; Set-Content -LiteralPath $env:LR_PID_FILE -Value $p.Id -Encoding Ascii; Write-Host ('[INFO] Luck-Report started, PID=' + $p.Id)"
if errorlevel 1 (
    echo [ERROR] Luck-Report failed to start, see logs\console.log
    exit /b 1
)

echo [INFO] Log directory: %APP_HOME%\logs
endlocal

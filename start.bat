@echo off
setlocal

cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start.ps1" %*
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if not "%EXIT_CODE%"=="0" (
    echo Startup failed with exit code %EXIT_CODE%.
    echo Full log: %~dp0start.last.log
    pause
    exit /b %EXIT_CODE%
)

echo Startup finished.
echo Frontend: http://localhost:5173
echo Backend:  configured by backend\.env (see startup log)
echo.
pause

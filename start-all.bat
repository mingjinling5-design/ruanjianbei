@echo off
setlocal

cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-all.ps1"
set "EXIT_CODE=%ERRORLEVEL%"

echo.
if not "%EXIT_CODE%"=="0" (
    echo Startup failed with exit code %EXIT_CODE%.
    echo Full log: %~dp0start-all.last.log
    pause
    exit /b %EXIT_CODE%
)

echo Startup finished.
echo Frontend: http://localhost:5173
echo User:     http://localhost:5173/user/login
echo Admin:    http://localhost:5173/admin/login
echo Backend:  http://localhost:8080
echo.
pause

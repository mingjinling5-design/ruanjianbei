@echo off
setlocal

cd /d "%~dp0"
set "BACKEND_PORT=8080"
for /f "usebackq tokens=1,* delims==" %%A in ("%~dp0backend\.env.local") do (
    if /I "%%A"=="BACKEND_PORT" set "BACKEND_PORT=%%B"
)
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
echo Backend:  http://localhost:%BACKEND_PORT%
echo.
pause

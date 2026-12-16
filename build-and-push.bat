@echo off
setlocal enabledelayedexpansion

:: ==============================================================================
:: Script: build-and-push.bat
:: Mo ta: Build Docker images cho Backend & Frontend va Push len Docker Hub tren Windows CMD
:: Cach dung: build-and-push.bat <DockerHub_Username> [tag] [api_url] [ws_url]
:: Vi du:    build-and-push.bat huynhf1
:: ==============================================================================

set "USERNAME=%~1"
set "TAG=%~2"
set "VITE_API_URL=%~3"
set "VITE_WS_URL=%~4"

if "%TAG%"=="" set "TAG=latest"
if "%VITE_API_URL%"=="" set "VITE_API_URL=http://localhost:8080/api"
if "%VITE_WS_URL%"=="" set "VITE_WS_URL=http://localhost:8080"

if "%USERNAME%"=="" (
    echo =====================================================================
    echo [LOI] Ban chua nhap Docker Hub Username!
    echo.
    echo Cach dung:
    echo   build-and-push.bat ^<username^> [tag] [api_url] [ws_url]
    echo.
    echo Vi du:
    echo   build-and-push.bat huynhf1
    echo   build-and-push.bat huynhf1 v1.0.0
    echo =====================================================================
    exit /b 1
)

echo =====================================================================
echo   DONG GOI VA DAY IMAGE LEN DOCKER HUB
echo   Docker Hub Username : %USERNAME%
echo   Image Tag           : %TAG%
echo   Frontend API URL    : %VITE_API_URL%
echo   Frontend WS URL     : %VITE_WS_URL%
echo =====================================================================
echo.

:: 1. Kiem tra docker command
where docker >nul 2>nul
if %errorlevel% neq 0 (
    echo [LOI] Khong tim thay lenh 'docker'!
    echo Vui long kiem tra lai:
    echo  1. Ban da cai dat Docker Desktop chua?
    echo  2. Docker Desktop da duoc bat len chua?
    echo  3. Neu vua cai xong, hay khoi dong lai Terminal / CMD.
    exit /b 1
)

:: 2. Dang nhap Docker Hub
echo [1/5] Dang nhap Docker Hub...
docker login
if %errorlevel% neq 0 (
    echo [LOI] Dang nhap Docker Hub that bai!
    exit /b 1
)

set "BACKEND_IMAGE=%USERNAME%/sport-backend:%TAG%"
set "FRONTEND_IMAGE=%USERNAME%/sport-frontend:%TAG%"

:: 3. Build Backend Image
echo.
echo [2/5] Dang build Backend image: %BACKEND_IMAGE% ...
docker build -t %BACKEND_IMAGE% ./backend
if %errorlevel% neq 0 (
    echo [LOI] Build Backend that bai!
    exit /b 1
)
echo --^> Build Backend thanh cong!

:: 4. Build Frontend Image
echo.
echo [3/5] Dang build Frontend image: %FRONTEND_IMAGE% ...
docker build --build-arg VITE_API_BASE_URL=%VITE_API_URL% --build-arg VITE_WS_URL=%VITE_WS_URL% -t %FRONTEND_IMAGE% ./frontend
if %errorlevel% neq 0 (
    echo [LOI] Build Frontend that bai!
    exit /b 1
)
echo --^> Build Frontend thanh cong!

:: 5. Push Backend
echo.
echo [4/5] Dang push Backend image len Docker Hub: %BACKEND_IMAGE% ...
docker push %BACKEND_IMAGE%
if %errorlevel% neq 0 (
    echo [LOI] Push Backend that bai!
    exit /b 1
)

:: 6. Push Frontend
echo.
echo [5/5] Dang push Frontend image len Docker Hub: %FRONTEND_IMAGE% ...
docker push %FRONTEND_IMAGE%
if %errorlevel% neq 0 (
    echo [LOI] Push Frontend that bai!
    exit /b 1
)

echo.
echo =====================================================================
echo  HOAN TAT DONG GOI VA PUSH IMAGE LEN DOCKER HUB!
echo  1. Backend Image  : %BACKEND_IMAGE%
echo  2. Frontend Image : %FRONTEND_IMAGE%
echo =====================================================================

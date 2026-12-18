# ==============================================================================
# Script: build-and-push.ps1
# Mo ta: Build Docker images cho Backend & Frontend va Push len Docker Hub
# ==============================================================================

param (
    [Parameter(Mandatory = $true, HelpMessage = "Nhap ten Docker Hub Username cua ban")]
    [string]$Username,

    [Parameter(Mandatory = $false)]
    [string]$Tag = "latest",

    [Parameter(Mandatory = $false)]
    [string]$ViteApiUrl = "http://localhost:8080/api",

    [Parameter(Mandatory = $false)]
    [string]$ViteWsUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

Write-Host "======================================================" -ForegroundColor Cyan
Write-Host "  DONG GOI VA DAY IMAGE LEN DOCKER HUB" -ForegroundColor Cyan
Write-Host "  Docker Hub Username : $Username" -ForegroundColor Yellow
Write-Host "  Image Tag           : $Tag" -ForegroundColor Yellow
Write-Host "  Frontend API URL    : $ViteApiUrl" -ForegroundColor Yellow
Write-Host "  Frontend WS URL     : $ViteWsUrl" -ForegroundColor Yellow
Write-Host "======================================================" -ForegroundColor Cyan

# 1. Kiem tra Docker da duoc cai dat va dang chay chua
try {
    docker info > $null 2>&1
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Docker daemon chua duoc khoi dong hoac chua cai dat Docker Desktop! Vui long bat Docker Desktop truoc."
    }
} catch {
    Write-Error "Khong tim thay lenh 'docker'. Vui long cai dat Docker Desktop va them vao PATH."
}

# 2. Xac thuc dang nhap Docker Hub
Write-Host "`n[1/5] Kiem tra dang nhap Docker Hub..." -ForegroundColor Green
docker login

$BACKEND_IMAGE = "${Username}/sport-backend:${Tag}"
$FRONTEND_IMAGE = "${Username}/sport-frontend:${Tag}"

# 3. Build Backend Image
Write-Host "`n[2/5] Dang build Backend image: $BACKEND_IMAGE ..." -ForegroundColor Green
docker build -t $BACKEND_IMAGE ./backend
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build Backend that bai!"
}
Write-Host " Build Backend thanh cong!" -ForegroundColor Green

# 4. Build Frontend Image
Write-Host "`n[3/5] Dang build Frontend image: $FRONTEND_IMAGE ..." -ForegroundColor Green
docker build `
    --build-arg VITE_API_BASE_URL=$ViteApiUrl `
    --build-arg VITE_WS_URL=$ViteWsUrl `
    -t $FRONTEND_IMAGE ./frontend
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build Frontend that bai!"
}
Write-Host " Build Frontend thanh cong!" -ForegroundColor Green

# 5. Push Backend Image len Docker Hub
Write-Host "`n[4/5] Dang push Backend image len Docker Hub: $BACKEND_IMAGE ..." -ForegroundColor Green
docker push $BACKEND_IMAGE
if ($LASTEXITCODE -ne 0) {
    Write-Error "Push Backend that bai!"
}

# 6. Push Frontend Image len Docker Hub
Write-Host "`n[5/5] Dang push Frontend image len Docker Hub: $FRONTEND_IMAGE ..." -ForegroundColor Green
docker push $FRONTEND_IMAGE
if ($LASTEXITCODE -ne 0) {
    Write-Error "Push Frontend that bai!"
}

Write-Host "`n======================================================" -ForegroundColor Cyan
Write-Host " HOAN TAT DONG GOI VA PUSH IMAGE LEN DOCKER HUB!" -ForegroundColor Green
Write-Host " 1. Backend Image  : $BACKEND_IMAGE" -ForegroundColor White
Write-Host " 2. Frontend Image : $FRONTEND_IMAGE" -ForegroundColor White
Write-Host "======================================================" -ForegroundColor Cyan

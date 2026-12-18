#!/usr/bin/env bash
set -e

# ==============================================================================
# Script: build-and-push.sh
# Mo ta: Build Docker images cho Backend & Frontend va Push len Docker Hub
# Usage: ./build-and-push.sh <dockerhub_username> [tag] [api_url] [ws_url]
# ==============================================================================

USERNAME=$1
TAG=${2:-latest}
VITE_API_URL=${3:-http://localhost:8080/api}
VITE_WS_URL=${4:-http://localhost:8080}

if [ -z "$USERNAME" ]; then
    echo "=========================================================="
    echo "Loi: Ban chua truyen Docker Hub username!"
    echo "Su dung: ./build-and-push.sh <username> [tag] [api_url] [ws_url]"
    echo "Vi du:  ./build-and-push.sh huynh159 v1.0.0"
    echo "=========================================================="
    exit 1
fi

echo "======================================================"
echo "  DONG GOI VA DAY IMAGE LEN DOCKER HUB"
echo "  Docker Hub Username : $USERNAME"
echo "  Image Tag           : $TAG"
echo "  Frontend API URL    : $VITE_API_URL"
echo "  Frontend WS URL     : $VITE_WS_URL"
echo "======================================================"

# 1. Login Docker Hub
echo -e "\n[1/5] Dang nhap Docker Hub..."
docker login

BACKEND_IMAGE="${USERNAME}/sport-backend:${TAG}"
FRONTEND_IMAGE="${USERNAME}/sport-frontend:${TAG}"

# 2. Build Backend
echo -e "\n[2/5] Dang build Backend image: ${BACKEND_IMAGE} ..."
docker build -t "${BACKEND_IMAGE}" ./backend

# 3. Build Frontend
echo -e "\n[3/5] Dang build Frontend image: ${FRONTEND_IMAGE} ..."
docker build \
    --build-arg VITE_API_BASE_URL="${VITE_API_URL}" \
    --build-arg VITE_WS_URL="${VITE_WS_URL}" \
    -t "${FRONTEND_IMAGE}" ./frontend

# 4. Push Backend
echo -e "\n[4/5] Dang push Backend image: ${BACKEND_IMAGE} ..."
docker push "${BACKEND_IMAGE}"

# 5. Push Frontend
echo -e "\n[5/5] Dang push Frontend image: ${FRONTEND_IMAGE} ..."
docker push "${FRONTEND_IMAGE}"

echo -e "\n======================================================"
echo " HOAN TAT DONG GOI VA PUSH IMAGE LEN DOCKER HUB!"
echo " 1. Backend Image  : ${BACKEND_IMAGE}"
echo " 2. Frontend Image : ${FRONTEND_IMAGE}"
echo "======================================================"

# Hướng dẫn cho AI Agent — Dự án S-Mart Sport Shop

## 🏗 Kiến trúc Hệ thống
Ứng dụng Full-Stack: **React (Vite) Frontend** + **Java (Spring Boot) Backend** + **PostgreSQL**.

- **Frontend (`/frontend`)**: React 19, Vite, TailwindCSS v4. State quản lý qua React Context (`AuthContext`, `CartContext`). Routing bằng React Router.
- **Backend (`/backend`)**: Java 21, Spring Boot 4. Chia lớp `controller` → `service` → `repository` → `entity`; `integration` gọi dịch vụ ngoài; `security`, `socket`, `scheduler`. Bảng do Flyway quản lý (`src/main/resources/db/migration`). Chi tiết: `doc/KIEN_TRUC.md` và `backend/README.md`.
- **Giao tiếp**: RESTful API (CRUD) + WebSocket/Socket.io (Chat, Notifications).

## 🛠 Lệnh thường dùng

**Backend (`/backend`)** (Windows dùng `mvnw.cmd`):
- `./mvnw spring-boot:run` (cổng 8080, cần PostgreSQL và `DATABASE_URL`)
- `./mvnw verify` (chạy test, tự mở PostgreSQL riêng)
- Đổi bảng: thêm file migration mới, không sửa file đã chạy

**Frontend (`/frontend`)**:
- `npm install` → `npm run dev`

## 🧩 Quy ước
- **API calls**: Đóng gói trong `frontend/src/services/` (Axios). Không gọi trực tiếp trong component.
- **Layouts**: `MainLayout.jsx` (public), `AdminLayout.jsx` (admin), `AuthLayout.jsx` (auth).
- **Bảo mật**: JWT + BCrypt + Role enum (CUSTOMER, STAFF, ADMIN) qua Spring Security (`config/SecurityConfig.java`).
- **Lỗi**: `react-toastify` ở frontend.

## 🔌 Tích hợp bên ngoài
- **Thanh toán**: VNPay (`service/PaymentService.java`).
- **Xác thực**: JWT email/password + Google OAuth2 (`@react-oauth/google`). Không có OTP: đăng ký xong là đăng nhập luôn.
- **Real-time**: Socket.io (`socket/RealtimeGateway.java`) cho Chat & Notifications.

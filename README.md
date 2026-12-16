# S-Mart Sport Shop

Website bán đồ thể thao: khách tìm sản phẩm, đặt hàng, thanh toán VNPay hoặc trả tiền khi nhận, chat với cửa hàng. Cửa hàng quản lý sản phẩm, đơn hàng, khuyến mãi và doanh thu trên trang quản trị.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)

![Trang chủ S-Mart](doc/demo-screenshot.png)

<details>
<summary>Xem trang chi tiết sản phẩm</summary>

![Trang chi tiết sản phẩm](doc/demo-product.png)

</details>

## Chức năng chính

- **Mua sắm:** sản phẩm nhiều màu và size, giỏ hàng, đánh giá kèm ảnh
- **Tìm kiếm:** theo từ khóa, hoặc theo ý nghĩa câu hỏi bằng Google Gemini
- **Khuyến mãi:** voucher giảm giá, miễn phí vận chuyển, flash sale có giới hạn suất
- **Đơn hàng:** COD và VNPay, theo dõi, hủy đơn, trả hàng và hoàn tiền
- **Tức thời:** chat với cửa hàng và thông báo đơn hàng qua Socket.IO
- **Tài khoản:** email có xác minh OTP, đăng nhập Google, ba quyền khách hàng, nhân viên và quản trị
- **Quản trị:** thống kê doanh thu, xuất PDF, quản lý sản phẩm, đơn hàng, khuyến mãi, tài khoản

## Chạy nhanh bằng Docker

```bash
git clone https://github.com/huynh159/sport-ecommerce.git
cd sport-ecommerce
docker compose up -d --build
```

| Địa chỉ | Nội dung |
|---|---|
| http://localhost:3001 | Trang web |
| http://localhost:8080/health | Kiểm tra backend |

Lần chạy đầu tiên tự tạo bảng, nạp sản phẩm và đơn hàng mẫu.

### Tạo tài khoản quản trị

1. Đăng ký tài khoản trên web. Khi chưa cấu hình email, mã OTP nằm trong log:

   ```bash
   docker compose logs backend
   ```

2. Cấp quyền quản trị, thay bằng email của bạn:

   ```bash
   docker compose exec postgres psql -U postgres -d sport_shop_demo -c "UPDATE users SET role = 'ADMIN' WHERE email = 'email-cua-ban'"
   ```

3. Đăng xuất, đăng nhập lại rồi mở http://localhost:3001/admin.

### Dịch vụ ngoài

Web chạy được khi chưa có các dịch vụ này, nhưng chức năng tương ứng sẽ tắt: thanh toán VNPay, tải ảnh (Cloudinary), tìm kiếm AI (Gemini), gửi email (Brevo). Muốn bật thì chép `.env.example` thành `.env`, điền khóa rồi chạy lại `docker compose up -d`.

## Chạy khi phát triển

Cần JDK 21 trở lên, npm 10 trở lên và Docker để chạy PostgreSQL. Nếu đã chạy cả dự án bằng Docker, dừng hai phần sẽ chạy trực tiếp: `docker compose stop backend frontend`.

```bash
# Database, cổng 5433
docker compose up -d postgres

# Backend, cổng 8080 (Windows CMD hoặc PowerShell: dùng .\mvnw.cmd)
cd backend
./mvnw spring-boot:run

# Frontend, cổng 3001 (mở cửa sổ lệnh khác)
cd frontend
npm install
npm run dev
```

Backend mặc định kết nối tới database `sport_shop`. Docker tạo sẵn `sport_shop_demo`, nên cần đặt biến môi trường trước khi chạy backend:

```bash
# Bash
export DATABASE_URL=postgresql://postgres:1@localhost:5433/sport_shop_demo

# PowerShell
$env:DATABASE_URL = "postgresql://postgres:1@localhost:5433/sport_shop_demo"
```

Muốn nạp dữ liệu mẫu vào database trống thì đặt thêm `SEED_CATALOG=true` và `SEED_DEMO_DATA=true`.

## Kiểm thử

```bash
cd backend && ./mvnw verify                  # tự mở PostgreSQL riêng, không cần Docker
cd frontend && npm run lint && npm run build
```

## Kiến trúc

```mermaid
graph LR
    FE[React] -->|REST| BE[Spring Boot]
    FE <-->|Socket.IO| BE
    BE --> DB[(PostgreSQL)]
    BE --> EXT[VNPay, Gemini, Cloudinary, Brevo, GHTK]
```

```
backend/             Máy chủ Java: controller, service, repository, entity
frontend/            Giao diện React
doc/                 Tài liệu và ảnh minh họa
.github/             Kiểm thử và phát hành tự động
docker-compose.yml   Chạy toàn bộ dự án trên máy
render.yaml          Cấu hình backend trên Render
```

## Tài liệu

| Tài liệu | Nội dung |
|---|---|
| [Mô tả dự án](doc/MO_TA_DU_AN.md) | Người dùng, chức năng, luồng đơn hàng |
| [Kiến trúc backend](doc/KIEN_TRUC.md) | Các lớp, bảo mật, database, cách thêm chức năng |
| [Danh sách API](doc/API_Documentation.md) | Đường dẫn, quyền, dữ liệu gửi |
| [Hướng dẫn backend](backend/README.md) | Quy tắc nghiệp vụ, biến môi trường, đưa lên Render, Vercel và Neon |
| [CODEMAP](CODEMAP.md) | Tra file cần sửa theo chức năng |

Ảnh và thông tin sản phẩm mẫu thuộc về chủ sở hữu tương ứng, chỉ dùng để trình diễn.

# S-Mart Sport Shop

Website bán đồ thể thao: khách tìm sản phẩm, đặt hàng, thanh toán VNPay hoặc trả tiền khi nhận, chat với cửa hàng. Cửa hàng quản lý sản phẩm, đơn hàng, khuyến mãi và doanh thu trên trang quản trị.

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)

## 🌐 Xem trực tiếp

**👉 [s-mart-ecommerce.vercel.app](https://s-mart-ecommerce.vercel.app)**

Không cần đăng ký: trên [trang đăng nhập](https://s-mart-ecommerce.vercel.app/login) bấm một trong hai nút tài khoản dùng thử là vào ngay.

| Vai trò | Email | Mật khẩu | Xem được gì |
|---|---|---|---|
| Khách mua hàng | `khachhang@example.com` | `Demo@123` | Mua hàng, giỏ hàng, voucher, đơn mua, chat với cửa hàng |
| Quản trị viên | `admin@example.com` | `Demo@123` | [Trang quản trị](https://s-mart-ecommerce.vercel.app/admin): doanh thu, sản phẩm, đơn hàng, khuyến mãi, tài khoản |

> ⏳ Backend chạy gói miễn phí của Render nên tự ngủ khi không có ai dùng. Lần mở đầu tiên có thể mất khoảng **1 phút** để sản phẩm hiện ra, các lần sau sẽ nhanh.
>
> Thanh toán VNPay dùng môi trường **sandbox** (thử nghiệm), không trừ tiền thật. Dữ liệu trên web là dữ liệu mẫu và sẽ được đặt lại khi cần.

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
- **Tài khoản:** đăng ký bằng email và mật khẩu (không cần xác minh), đăng nhập Google, ba quyền khách hàng, nhân viên và quản trị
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

Có sẵn hai tài khoản dùng thử giống bản trên mạng: `khachhang@example.com` và `admin@example.com`, mật khẩu `Demo@123`.

Muốn cấp quyền quản trị cho tài khoản của mình thì đăng ký trên web, chạy lệnh dưới (thay email), rồi đăng xuất và đăng nhập lại:

```bash
docker compose exec postgres psql -U postgres -d sport_shop_demo -c "UPDATE users SET role = 'ADMIN' WHERE email = 'email-cua-ban'"
```

### Dịch vụ ngoài

Web chạy được khi chưa có các dịch vụ này, nhưng chức năng tương ứng sẽ tắt: thanh toán VNPay, tải ảnh (Cloudinary), tìm kiếm AI (Gemini). Muốn bật thì chép `.env.example` thành `.env`, điền khóa rồi chạy lại `docker compose up -d`.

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

## Đưa lên mạng

| Phần | Dịch vụ | Địa chỉ |
|---|---|---|
| Frontend | Vercel | https://s-mart-ecommerce.vercel.app |
| Backend | Render (Docker) | https://sport-shop-backend-bx0z.onrender.com/health |
| Database | Neon (PostgreSQL) | |

Đẩy code lên nhánh `main` là Vercel và Render tự build, deploy. Render chỉ build lại khi thư mục `backend` thay đổi. Cách cài từ đầu xem [hướng dẫn backend](backend/README.md#đưa-lên-mạng).

## Kiến trúc

```mermaid
graph LR
    FE[React] -->|REST| BE[Spring Boot]
    FE <-->|Socket.IO| BE
    BE --> DB[(PostgreSQL)]
    BE --> EXT[VNPay, Gemini, Cloudinary, GHTK]
```

```
backend/             Máy chủ Java: controller, service, repository, entity
frontend/            Giao diện React
doc/                 Tài liệu và ảnh minh họa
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

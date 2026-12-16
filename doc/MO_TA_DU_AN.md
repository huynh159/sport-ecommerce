# Mô tả dự án S-Mart Sport Shop

## Giới thiệu

S-Mart là website bán đồ thể thao: quần áo, giày, phụ kiện. Khách xem và tìm sản phẩm, đặt hàng, trả tiền khi nhận hoặc qua VNPay, theo dõi đơn và nhắn tin với cửa hàng. Cửa hàng quản lý sản phẩm, đơn hàng, khuyến mãi và xem doanh thu trên trang quản trị.

Dự án gồm hai phần: giao diện web viết bằng React và máy chủ viết bằng Java (Spring Boot). Dữ liệu lưu trong PostgreSQL.

## Người dùng

| Vai trò | Làm được gì |
|---|---|
| Khách chưa đăng nhập | Xem, tìm sản phẩm, xem đánh giá, flash sale và voucher công khai |
| Khách hàng (`CUSTOMER`) | Giỏ hàng, đặt hàng, thanh toán, hủy đơn, trả hàng, đánh giá, chat |
| Nhân viên (`STAFF`) | Xử lý đơn hàng, trả hàng, hoàn tiền và trả lời chat |
| Quản trị (`ADMIN`) | Mọi việc của nhân viên, thêm sản phẩm, danh mục, voucher, flash sale, tài khoản và thống kê |

## Chức năng

**Phía khách hàng**

- Đăng ký bằng email có xác minh OTP, đăng nhập bằng mật khẩu hoặc Google, quên mật khẩu
- Tìm kiếm theo từ khóa, hoặc theo ý nghĩa câu hỏi bằng AI (Google Gemini)
- Sản phẩm có nhiều màu và size, gợi ý sản phẩm tương tự
- Giỏ hàng, xem trước tổng tiền gồm khuyến mãi và phí giao hàng
- Voucher giảm phần trăm, giảm tiền hoặc miễn phí vận chuyển; flash sale có giới hạn số suất
- Thanh toán khi nhận hàng (COD) hoặc qua VNPay
- Theo dõi lịch sử đơn, hủy đơn, yêu cầu trả hàng
- Đánh giá sản phẩm đã mua, kèm ảnh
- Chat và thông báo tức thời

**Phía cửa hàng**

- Trang tổng quan: doanh thu, số đơn, sản phẩm bán chạy, hàng sắp hết, xuất báo cáo PDF
- Quản lý sản phẩm, danh mục, voucher, flash sale
- Xử lý đơn theo từng bước, duyệt trả hàng, xác nhận hoàn tiền
- Khóa và mở khóa tài khoản
- Hộp thư chung để mọi nhân viên cùng trả lời khách

## Một đơn hàng đi như thế nào

1. Khách chọn sản phẩm, địa chỉ và voucher. Máy chủ tính giá và phí giao hàng.
2. Khách đặt hàng. Hàng trong kho, suất flash sale và lượt voucher được giữ ngay.
3. Nếu chọn VNPay, khách có 15 phút để thanh toán. Quá hạn thì đơn tự hủy và trả lại hàng.
4. Cửa hàng xác nhận, giao hàng, rồi đánh dấu đã giao.
5. Trong 7 ngày sau khi nhận, khách có thể yêu cầu trả hàng. Nhân viên chuyển tiền hoàn bên ngoài rồi xác nhận trên hệ thống.

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Giao diện | React 19, Vite, TailwindCSS v4 |
| Máy chủ | Java 21, Spring Boot 4, Spring Security, Spring Data JPA |
| Cơ sở dữ liệu | PostgreSQL, Flyway |
| Tức thời | Socket.IO |
| Dịch vụ ngoài | VNPay, Google đăng nhập, Gemini, Cloudinary, Brevo, Giao Hàng Tiết Kiệm |
| Triển khai | Docker, GitHub Actions, Render, Vercel |

## Cấu trúc thư mục

```
backend/             Máy chủ Java
frontend/            Giao diện React
doc/                 Tài liệu
.github/             Kiểm thử và phát hành tự động
docker-compose.yml   Chạy toàn bộ dự án trên máy
render.yaml          Cấu hình máy chủ trên Render
```

## Chạy thử

Cần Docker.

```bash
docker compose up -d --build
```

Mở http://localhost:3001. Lần chạy đầu tiên tự nạp sản phẩm và đơn hàng mẫu. Khi chưa cấu hình email, mã OTP được in trong log: `docker compose logs backend`.

Database mới chưa có tài khoản quản trị. Đăng ký một tài khoản trên web, cấp quyền bằng lệnh dưới đây, rồi đăng nhập lại:

```bash
docker compose exec postgres psql -U postgres -d sport_shop_demo \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = 'email-cua-ban'"
```

## Giới hạn hiện tại

- Hoàn tiền phải chuyển khoản bằng tay, hệ thống chỉ ghi nhận.
- Phiên đăng nhập kéo dài 24 giờ và chưa có refresh token.
- Ảnh sản phẩm mẫu thuộc bản quyền của bên thứ ba, chỉ dùng để trình diễn.

## Tài liệu khác

- [Kiến trúc backend Java](KIEN_TRUC.md)
- [Danh sách API](API_Documentation.md)
- [Quy tắc nghiệp vụ, biến môi trường, cách đưa lên mạng](../backend/README.md)
- [Tra file cần sửa theo chức năng](../CODEMAP.md)

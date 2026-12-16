# Backend Java cho S-Mart Sport Shop

Java 21, Spring Boot 4, PostgreSQL, Socket.IO. Kiến trúc chi tiết: [`doc/KIEN_TRUC.md`](../doc/KIEN_TRUC.md). Danh sách API đầy đủ: [`doc/API_Documentation.md`](../doc/API_Documentation.md).

## Cấu trúc

Mã nguồn nằm trong `src/main/java/com/smart/sport`:

| Thư mục | Việc của nó |
|---|---|
| `controller` | Nhận request, gọi service |
| `service` | Nghiệp vụ và giao dịch (transaction) |
| `repository` | Truy vấn dữ liệu |
| `entity` | Bảng trong database |
| `dto` | Dữ liệu vào và ra của API |
| `integration` | Gọi dịch vụ ngoài: Cloudinary (lưu ảnh), Brevo, GHTK, Gemini |
| `security`, `socket`, `scheduler` | JWT, realtime, tự hủy đơn quá hạn |

Bảng được tạo và nâng cấp tự động bằng Flyway khi khởi động (`src/main/resources/db/migration`). Muốn đổi bảng thì thêm file `V5__...sql`, không sửa file đã chạy.

## Chạy và test trên máy

Cần JDK 21 trở lên. Trên Windows dùng `mvnw.cmd` thay cho `./mvnw`.

```bash
./mvnw verify          # chạy toàn bộ test, tự mở PostgreSQL riêng, không cần cài gì thêm
./mvnw spring-boot:run # chạy server ở cổng 8080, cần DATABASE_URL
```

## Quy tắc nghiệp vụ

**Giá.** Server luôn tự tính giá, theo thứ tự: giá flash sale, giá của biến thể, giá sale, giá gốc. Nếu tổng tiền khách đang xem khác tổng server tính (trường `expectedTotal`), đơn bị từ chối để khách xem lại.

**Flash sale.** Mỗi sản phẩm có giá riêng, số suất và giới hạn mỗi khách. Giá flash phải thấp hơn giá đang bán. Hủy đơn thì trả lại suất.

**Voucher.** Có ba loại: giảm phần trăm (có mức tối đa), giảm tiền, miễn phí vận chuyển. Mỗi đơn dùng được một mã giảm giá và một mã freeship. Có đơn tối thiểu, ngày bắt đầu, tổng lượt và lượt mỗi khách. Hủy đơn thì trả lại lượt.

**Đơn hàng.**

- Luồng chính: `PENDING` → `PAID` (nếu trả online) → `CONFIRMED` → `SHIPPING` → `DELIVERED`. Nhánh phụ: `CANCELLED`, `RETURNED`.
- Mỗi lần đổi trạng thái đều được ghi vào lịch sử đơn.
- Đơn VNPay có 15 phút để thanh toán, sau khoảng 17 phút sẽ tự hủy và trả lại hàng, suất, voucher.
- Tiền VNPay về sau khi đơn đã hủy thì đơn chuyển sang "Chờ hoàn tiền".
- Gửi trùng cùng một `idempotencyKey` chỉ tạo một đơn.

**Trả hàng, hoàn tiền.** Khách gửi yêu cầu trong `RETURN_DAYS` ngày kể từ khi nhận (mặc định 7). Cửa hàng duyệt hoặc từ chối, nhận lại hàng (chọn có nhập lại kho hay không), rồi bấm xác nhận đã hoàn. Hệ thống **không tự chuyển tiền**: người quản lý chuyển tiền bên ngoài rồi mới xác nhận.

**Quyền.** `ADMIN` làm được mọi việc. `STAFF` chỉ xử lý đơn hàng, trả hàng và chat.

**Chat.** Admin và nhân viên dùng chung một hộp thư: ai cũng thấy mọi hội thoại và trả lời được, có ghi tên người trả lời. Một người đọc thì cả cửa hàng hết báo chưa đọc. Khách chỉ thấy câu trả lời, không thấy email nhân viên. Chỉ người gửi mới thu hồi được tin của mình.

## Một số API chính

| API | Dùng để |
|---|---|
| `POST /api/orders/quote` | Xem trước giá, body giống lúc đặt hàng |
| `GET /api/orders/{id}` | Chi tiết và lịch sử đơn |
| `POST /api/orders/{id}/return` | Khách yêu cầu trả hàng |
| `GET /api/coupons/available` | Voucher dùng được cho đơn |
| `GET /api/flash-sales` | Flash sale đang và sắp diễn ra |
| `/api/admin/flash-sales` | Quản lý flash sale |
| `PUT /api/admin/returns/{id}/approve`, `reject`, `receive` | Xử lý trả hàng |
| `PUT /api/admin/orders/{id}/refund` | Xác nhận đã hoàn tiền |
| `GET /api/payment/vnpay-ipn` | VNPay gọi để báo kết quả thanh toán |
| `DELETE /api/notifications/{id}` | Xóa một thông báo |

## Sản phẩm mẫu

Khi `SEED_CATALOG=true` và bảng `products` trống, server tự nạp 114 sản phẩm thuộc 15 danh mục từ `src/main/resources/seed/catalog.json`. Database đã có sản phẩm thì không bị đụng tới. Ảnh nằm trong `frontend/public/catalog`, nên `FRONTEND_BASE_URL` phải đúng từ lần chạy đầu tiên vì địa chỉ ảnh được ghép với biến này.

Tên, giá, size và ảnh lấy từ trang MaxxSport tháng 12/2026 (địa chỉ gốc ở trường `source`), mô tả tự viết. Ảnh thuộc bản quyền của MaxxSport và các hãng: chỉ dùng để trình diễn, không dùng để bán hàng thật.

Khi `SEED_DEMO_DATA=true`, server nạp thêm dữ liệu **giả** từ `seed/demo.sql`: khách hàng, voucher, flash sale, 240 đơn hàng, đánh giá, chat, thông báo, giỏ hàng. Việc này chỉ chạy khi có sản phẩm mẫu mà chưa có đơn hàng nào. Các tài khoản `*.demo@example.com` không có mật khẩu nên không đăng nhập được. Bán hàng thật thì phải tắt biến này.

## CI/CD: nâng và lùi phiên bản

- **Kiểm thử** (`.github/workflows/ci.yml`): tự chạy khi đẩy code lên `main` hoặc mở pull request. Chưa đưa gì lên web thật.
- **Nâng hoặc lùi phiên bản** (`.github/workflows/release.yml`): chạy tay trong GitHub → Actions → Run workflow. Nâng bản thì test lại, gắn tag `vX.Y.Z` rồi cập nhật nhánh `production`. Lùi bản thì đưa code của tag cũ lên lại, không test lại.
- Render và Vercel chỉ deploy từ nhánh `production`. Không sửa hoặc đẩy code thẳng lên nhánh này.

Cài một lần, theo đúng thứ tự:

1. Đẩy code lên `main`, chờ **Kiểm thử** đạt, rồi chạy **Nâng phiên bản** để tạo nhánh `production`.
2. Render đọc `render.yaml`, đã trỏ sẵn vào nhánh `production`.
3. Vercel: Root Directory là `frontend`; Settings → Environments → Production → Branch Tracking đổi thành `production`.
4. GitHub: Settings → Secrets and variables → Actions → Variables, thêm `BACKEND_URL` = địa chỉ Render. Nhờ đó quy trình báo được backend đã chạy bản mới hay chưa.

**Lùi bản không lùi database.** Bản cũ vẫn phải chạy được với bảng mới, nên file migration chỉ được thêm bảng, hoặc thêm cột cho phép trống hay có giá trị mặc định. Muốn xóa hoặc đổi tên cột thì làm ở một phiên bản sau, khi không còn cần lùi về bản đang dùng cột đó.

## Đưa lên mạng

Frontend và backend phải lên cùng lúc, vì hai bên dùng chung một bộ API.

1. **Neon (database).** Tạo project, lấy chuỗi kết nối trực tiếp (tắt "Connection pooling"). Nếu muốn giữ dữ liệu đang có, sao lưu database cũ và nhập vào Neon trước khi chạy backend lần đầu.
2. **Render (backend).** Tạo Blueprint từ `render.yaml` ở thư mục gốc rồi nhập các giá trị được hỏi. Sửa địa chỉ Vercel và Render trong file nếu tên của bạn khác.
3. **Vercel (frontend).** Thư mục gốc `frontend`, đặt hai biến rồi build lại:
   - `VITE_API_BASE_URL=https://<tên-render>.onrender.com/api`
   - `VITE_WS_URL=https://<tên-render>.onrender.com`
4. **VNPay.** Khai báo IPN URL: `https://<tên-render>.onrender.com/api/payment/vnpay-ipn`.
5. **Tài khoản admin.** Database mới chưa có admin. Đăng ký một tài khoản trên web, rồi chạy trong Neon SQL Editor:

   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'email-cua-ban';
   ```

   Đăng xuất và đăng nhập lại để nhận quyền.

| Biến | Ghi chú |
|---|---|
| `DATABASE_URL`, `JWT_SECRET` | Bắt buộc |
| `FRONTEND_BASE_URL`, `CORS_ORIGIN` | Địa chỉ Vercel, không có `/` ở cuối. Sai `CORS_ORIGIN` thì cả API lẫn realtime bị chặn |
| `VNP_TMN_CODE`, `VNP_HASH_SECRET`, `VNP_URL`, `VNP_RETURN_URL` | Thanh toán VNPay. `VNP_URL` lấy trong email VNPay gửi, phải đi cùng bộ với mã |
| `CLOUDINARY_*` | Lưu ảnh. Ổ đĩa của Render mất dữ liệu sau mỗi lần deploy |
| `BREVO_API_KEY`, `BREVO_SENDER_EMAIL` | Gửi OTP |
| `GOOGLE_CLIENT_ID`, `GEMINI_API_KEY` | Đăng nhập Google, tìm kiếm AI |
| `SEED_CATALOG` | `true` thì tự nạp sản phẩm mẫu khi database chưa có sản phẩm nào, mặc định `false` |
| `SEED_DEMO_DATA` | `true` thì nạp thêm đơn hàng, đánh giá, voucher giả để trình diễn, mặc định `false` |
| `RETURN_DAYS` | Số ngày được trả hàng, mặc định 7 |

Bản Render miễn phí ngủ khi không có khách, lần mở đầu tiên sẽ chậm. Không nên dùng dịch vụ ping giữ server luôn thức: server đọc database đều đặn nên sẽ tiêu hết giờ miễn phí của Neon.

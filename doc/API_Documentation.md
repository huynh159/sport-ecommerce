# Danh sách API

Địa chỉ gốc khi chạy trên máy: `http://localhost:8080`. Dữ liệu gửi và nhận dạng JSON.

API cần đăng nhập phải có header `Authorization: Bearer <token>`. Lỗi trả về dạng `{ "error": "...", "message": "..." }`.

Cột **Quyền**: *Công khai*, *Đăng nhập* (mọi tài khoản), *Cửa hàng* (`ADMIN` hoặc `STAFF`), *Admin*.

## Tài khoản

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| POST | `/api/auth/register` | Đăng ký, gửi OTP | Công khai | `email, password` |
| POST | `/api/auth/verify-otp` | Xác minh email | Công khai | `email, otp` |
| POST | `/api/auth/login` | Đăng nhập, trả về token | Công khai | `email, password` |
| POST | `/api/auth/google-login` | Đăng nhập Google | Công khai | `idToken` |
| POST | `/api/auth/forgot-password` | Gửi OTP đặt lại mật khẩu | Công khai | `email` |
| POST | `/api/auth/reset-password` | Đặt lại mật khẩu | Công khai | `email, otp, newPassword` |
| PUT | `/api/auth/change-password` | Đổi mật khẩu | Đăng nhập | `currentPassword, newPassword` |
| GET | `/api/auth/me` | Thông tin tài khoản | Đăng nhập | |

## Sản phẩm và danh mục

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| GET | `/api/products` | Danh sách, tìm kiếm | Công khai | Query: `page, size, search, categoryId` |
| GET | `/api/products/search/ai` | Tìm kiếm AI | Công khai | Query: `q, limit` |
| GET | `/api/products/pinned` | Sản phẩm được ghim | Công khai | |
| GET | `/api/products/category/{categoryId}` | Theo danh mục | Công khai | |
| GET | `/api/products/{id}` | Một sản phẩm | Công khai | |
| GET | `/api/products/{id}/detail` | Sản phẩm kèm đánh giá | Công khai | |
| GET | `/api/products/{id}/recommend` | Sản phẩm tương tự | Công khai | |
| GET | `/api/products/admin/all` | Danh sách gồm cả sản phẩm ẩn | Admin | Query như trên |
| POST | `/api/products` | Thêm sản phẩm | Admin | Thông tin sản phẩm |
| PUT | `/api/products/{id}` | Sửa sản phẩm | Admin | Thông tin sản phẩm |
| PUT | `/api/products/{id}/pin` | Ghim hoặc bỏ ghim | Admin | |
| DELETE | `/api/products/{id}` | Xóa; đã có đơn hàng thì chuyển sang ẩn | Admin | |
| POST | `/api/products/embed-all` | Tạo lại vector tìm kiếm AI | Admin | |
| GET | `/api/products/embed-status` | Số sản phẩm đã có vector | Admin | |
| GET | `/api/categories` | Danh sách danh mục | Công khai | |
| POST | `/api/categories` | Thêm danh mục | Admin | `name, description` |
| PUT, DELETE | `/api/categories/{id}` | Sửa, xóa danh mục | Admin | `name, description` |
| POST | `/api/upload/image` | Tải ảnh lên Cloudinary | Đăng nhập | Form-data: `image` |

## Đánh giá

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| GET | `/api/reviews/product/{productId}` | Đánh giá của sản phẩm | Công khai | |
| GET | `/api/reviews/product/{productId}/stats` | Điểm trung bình, số lượng theo sao | Công khai | |
| GET | `/api/reviews/my` | Đánh giá của tôi | Đăng nhập | |
| POST | `/api/reviews` | Đánh giá món đã nhận | Đăng nhập | `orderItemId, rating, comment, images, variation` |
| PUT | `/api/reviews/{id}` | Sửa đánh giá | Đăng nhập | `rating, comment, images` |
| PUT | `/api/reviews/{id}/like` | Thích hoặc bỏ thích | Đăng nhập | |

## Giỏ hàng

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| GET | `/api/cart` | Xem giỏ | Đăng nhập | |
| POST | `/api/cart` | Thêm vào giỏ | Đăng nhập | `productId, quantity, color, size` |
| PUT | `/api/cart/{id}` | Đổi số lượng | Đăng nhập | Query: `quantity` |
| DELETE | `/api/cart/{id}` | Xóa một món | Đăng nhập | |
| DELETE | `/api/cart/clear` | Xóa cả giỏ | Đăng nhập | |

## Đơn hàng và thanh toán

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| POST | `/api/orders/calculate-fee` | Tính phí giao hàng | Đăng nhập | `province, district, ward, weight` |
| POST | `/api/orders/quote` | Xem trước tổng tiền | Đăng nhập | Như đặt hàng |
| POST | `/api/orders` | Đặt hàng | Đăng nhập | Xem bên dưới |
| GET | `/api/orders` | Đơn của tôi | Đăng nhập | |
| GET | `/api/orders/{id}` | Chi tiết và lịch sử đơn | Chủ đơn, Cửa hàng | |
| PUT | `/api/orders/{id}/cancel` | Hủy khi chưa giao | Chủ đơn | `reason` |
| POST | `/api/orders/{id}/return` | Yêu cầu trả hàng | Chủ đơn | `reason, images` |
| POST | `/api/payment/vnpay/create-payment` | Lấy địa chỉ thanh toán | Chủ đơn | Query: `orderId` |
| GET | `/api/payment/vnpay-ipn` | VNPay báo kết quả | Công khai, kiểm tra chữ ký | Do VNPay gửi |
| GET | `/api/payment/vnpay-callback` | Khách quay về từ VNPay | Công khai, kiểm tra chữ ký | Do VNPay gửi |

Dữ liệu đặt hàng:

| Trường | Ý nghĩa |
|---|---|
| `cartItemIds` hoặc `items` | Món trong giỏ, hoặc danh sách `{productId, quantity, color, size}` khi mua ngay |
| `address, phone, note` | Thông tin nhận hàng; `address` và `phone` bắt buộc |
| `province, district, ward` | Dùng để tính phí giao hàng |
| `paymentMethod` | `COD` (mặc định) hoặc `VNPAY` |
| `couponCode, shippingCouponCode` | Mã giảm giá, mã miễn phí vận chuyển |
| `expectedTotal` | Tổng tiền khách đang thấy; giá thật cao hơn thì đơn bị từ chối (409) |
| `idempotencyKey` | Gửi lại cùng khóa thì nhận lại đơn cũ, không tạo đơn mới |

## Khuyến mãi

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| GET | `/api/coupons/public` | Voucher đang có | Công khai | |
| GET | `/api/coupons/available` | Voucher dùng được cho đơn | Đăng nhập | Query: `subtotal, shippingFee` |
| GET | `/api/coupons/apply/{code}` | Kiểm tra một mã | Đăng nhập | |
| GET, POST | `/api/admin/coupons` | Danh sách, tạo voucher | Admin | Thông tin voucher |
| PUT | `/api/admin/coupons/{id}` | Sửa voucher | Admin | Thông tin voucher |
| PUT | `/api/admin/coupons/{id}/toggle` | Bật hoặc tắt | Admin | |
| DELETE | `/api/coupons/{id}` | Xóa voucher | Admin | |
| GET | `/api/flash-sales` | Flash sale đang và sắp diễn ra | Công khai | |
| GET, POST | `/api/admin/flash-sales` | Danh sách, tạo flash sale | Admin | `name, startAt, endAt, items` |
| PUT, DELETE | `/api/admin/flash-sales/{id}` | Sửa, xóa flash sale | Admin | Như trên |

Thông tin voucher: `code, name, type` (`PERCENT`, `FIXED`, `FREE_SHIPPING`), `discountPercent, discountAmount, maxDiscount, minOrderAmount, startAt, expiryDate, quantity, perUserLimit, isActive`.

## Quản trị

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| GET | `/api/admin/stats` | Số liệu tổng quan | Admin | Query: `year, range, startDate, endDate` |
| GET | `/api/admin/users` | Danh sách tài khoản | Admin | |
| PUT | `/api/admin/users/{id}/toggle-lock` | Khóa hoặc mở khóa | Admin | |
| GET | `/api/admin/orders` | Mọi đơn hàng | Cửa hàng | |
| PUT | `/api/admin/orders/{id}/status` | Đổi trạng thái đơn | Cửa hàng | `status, reason` |
| PUT | `/api/admin/orders/{id}/refund` | Xác nhận đã hoàn tiền | Cửa hàng | `note` |
| PUT | `/api/admin/returns/{id}/approve` | Duyệt trả hàng | Cửa hàng | `refundAmount, note` |
| PUT | `/api/admin/returns/{id}/reject` | Từ chối trả hàng | Cửa hàng | `note` |
| PUT | `/api/admin/returns/{id}/receive` | Đã nhận lại hàng | Cửa hàng | `restock, note` |

## Chat và thông báo

| Method | Đường dẫn | Chức năng | Quyền | Dữ liệu gửi |
|---|---|---|---|---|
| POST | `/api/chat/send` | Gửi tin nhắn | Đăng nhập | `content`; cửa hàng gửi thêm `receiverId` |
| GET | `/api/chat/history/{partnerId}` | Lịch sử; khách chỉ xem được của mình | Đăng nhập | |
| GET | `/api/chat/conversations` | Mọi hội thoại | Cửa hàng | |
| PUT | `/api/chat/mark-seen/{partnerId}` | Đánh dấu đã xem | Đăng nhập | |
| GET | `/api/chat/unread-count` | Số tin chưa đọc | Đăng nhập | |
| PUT | `/api/chat/{id}/recall` | Thu hồi tin của mình | Đăng nhập | |
| GET | `/api/chat/admin-id` | Id tài khoản cửa hàng | Công khai | |
| GET | `/api/notifications` | Thông báo của tôi | Đăng nhập | |
| PUT | `/api/notifications/{id}/read` | Đánh dấu đã đọc | Đăng nhập | |
| DELETE | `/api/notifications/{id}` | Xóa thông báo | Đăng nhập | |

Kết nối Socket.IO tới cùng địa chỉ, gửi token trong `auth: { token }`. Danh sách sự kiện nằm trong [KIEN_TRUC.md](KIEN_TRUC.md#tức-thời-socketio).

## Hệ thống

| Method | Đường dẫn | Chức năng | Quyền |
|---|---|---|---|
| GET | `/health` | Kiểm tra server còn chạy | Công khai |

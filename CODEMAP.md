# 🗺 CODEMAP — Bản Đồ Luồng Code Dự Án S-Mart

> Tra nhanh file nào cần sửa cho từng chức năng. Quy tắc nghiệp vụ và biến môi trường xem ở [`backend/README.md`](backend/README.md).

## Luồng chung

`Page` → `frontend/src/services/*.service.js` → `controller` → `service` → `repository` → PostgreSQL

Code backend nằm trong `backend/src/main/java/com/smart/sport/`. Cấu trúc bảng nằm trong `backend/src/main/resources/db/migration/` (Flyway), mỗi bảng có một class trong `entity/`.

## Chức năng → file

| Chức năng | Frontend (`pages/`) | Controller | Service và phần liên quan |
|---|---|---|---|
| Đăng nhập, OTP, Google | `Login`, `Register`, `VerifyOtp`, `ForgotPassword`, `ResetPassword` | `AuthController` | `AuthService`, `security/*`, `integration/EmailService` |
| Sản phẩm, tìm kiếm | `Home`, `ProductDetail`, `admin/AdminProducts` | `ProductController` | `ProductService`, `SearchText`, `Variations` |
| Tìm kiếm AI | `Home` | `ProductController` (`/search/ai`, `/embed-all`) | `EmbeddingService`, `integration/GeminiEmbeddingClient`, `ProductVectorRepository` |
| Danh mục | `Home`, `admin/AdminProducts` | `CategoryController` | `CategoryService` |
| Giỏ hàng | `Cart`, `context/CartContext` | `CartController` | `CartService` |
| Đặt hàng, tính giá | `Checkout` | `OrderController` (`/quote`, `POST /`) | `OrderService`, `PricingService`, `StockService`, `integration/ShippingFeeClient` |
| Theo dõi, hủy đơn | `Orders`, `SingleOrder` | `OrderController` | `OrderService`, `OrderWorkflow` |
| Trả hàng, hoàn tiền | `Orders`, `components/ReturnRequestModal`, `admin/AdminOrders` | `OrderController`, `AdminController` | `ReturnService`, `OrderWorkflow` |
| Thanh toán VNPay | `Checkout`, `PaymentCallback` | `PaymentController` | `PaymentService`, `scheduler/OrderCleanupJob` |
| Voucher | `Checkout`, `Vouchers`, `admin/AdminCoupons` | `CouponController`, `AdminController` | `CouponService` |
| Flash sale | `components/FlashSaleSection`, `admin/AdminFlashSales` | `FlashSaleController` | `FlashSaleService` |
| Chat | `Chat`, `admin/AdminChat` | `ChatController` | `ChatService`, `socket/RealtimeGateway` |
| Thông báo | `components/NotificationDropdown`, `admin/AdminNotifications` | `NotificationController` | `NotificationService`, `socket/RealtimeGateway` |
| Đánh giá | `ProductDetail`, `Orders` | `ReviewController` | `ReviewService` |
| Tải ảnh | `admin/AdminProducts` | `UploadController` | `integration/ImageStorage` |
| Tổng quan, người dùng | `admin/AdminDashboard`, `admin/AdminUsers` | `AdminController` | `StatsService`, `StatsRepository`, `UserAdminService` |

## Việc thường gặp

| Muốn | Sửa |
|---|---|
| Thêm cột vào bảng | File migration mới → class trong `entity/` → `dto/Views.java` (JSON trả về) |
| Đổi quyền truy cập API | `config/SecurityConfig.java` |
| Thêm trạng thái đơn | `entity/OrderStatus.java`, migration, `OrderWorkflow`, `frontend/src/utils/order.js` |
| Đổi dữ liệu mẫu | `backend/src/main/resources/seed/` |

## 🔗 Bảng Frontend Routes

| Path | Page | Layout |
|---|---|---|
| `/` | `Home.jsx` | MainLayout |
| `/product/:id` | `ProductDetail.jsx` | MainLayout |
| `/cart` | `Cart.jsx` | MainLayout |
| `/checkout` | `Checkout.jsx` | MainLayout |
| `/orders` | `Orders.jsx` | MainLayout |
| `/orders/:id` | `SingleOrder.jsx` | MainLayout |
| `/profile` | `Profile.jsx` | MainLayout |
| `/vouchers` | `Vouchers.jsx` | MainLayout |
| `/chat` | `Chat.jsx` | MainLayout |
| `/login` | `Login.jsx` | AuthLayout |
| `/register` | `Register.jsx` | AuthLayout |
| `/verify-otp` | `VerifyOtp.jsx` | AuthLayout |
| `/forgot-password` | `ForgotPassword.jsx` | AuthLayout |
| `/reset-password` | `ResetPassword.jsx` | AuthLayout |
| `/payment-status` | `PaymentCallback.jsx` | Standalone |
| `/admin` | `AdminDashboard.jsx` | AdminLayout |
| `/admin/products` | `AdminProducts.jsx` | AdminLayout |
| `/admin/orders` | `AdminOrders.jsx` | AdminLayout |
| `/admin/users` | `AdminUsers.jsx` | AdminLayout |
| `/admin/flash-sales` | `AdminFlashSales.jsx` | AdminLayout |
| `/admin/coupons` | `AdminCoupons.jsx` | AdminLayout |
| `/admin/notifications` | `AdminNotifications.jsx` | AdminLayout |
| `/admin/chat` | `AdminChat.jsx` | AdminLayout |

---

## 🔗 Bảng Frontend Services → Backend API

| FE Service | Backend Route | Ghi chú |
|---|---|---|
| `api.js` | — | Axios instance, baseURL, interceptor token |
| `auth.service.js` | `/api/auth/*` | login, register, google, otp |
| `product.service.js` | `/api/products/*` | list, detail, search, category filter |
| `cart.service.js` | `/api/cart/*` | get, add, update, remove, clear |
| `order.service.js` | `/api/orders/*` | create, history, detail, cancel |
| `coupon.service.js` | `/api/coupons/*` | apply coupon |
| `flashSale.service.js` | `/api/flash-sales`, `/api/admin/flash-sales` | xem và quản lý flash sale |
| `chat.service.js` | `/api/chat/*` | send, history |
| `admin.service.js` | `/api/admin/*` | stats, users, products CRUD |

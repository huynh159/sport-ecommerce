# Kiến trúc backend Java

Backend là một ứng dụng Spring Boot duy nhất, chia theo lớp. REST API và Socket.IO chạy chung một cổng (8080).

Mã nguồn: `backend/src/main/java/com/smart/sport/`

## Tổng quan

```mermaid
graph TB
    FE[Frontend React]

    subgraph APP[Ứng dụng Spring Boot]
        SEC[security: kiểm tra JWT và quyền]
        CTL[controller]
        SVC[service]
        REPO[repository]
        INT[integration]
        SOCK[socket: RealtimeGateway]
        JOB[scheduler: OrderCleanupJob]
    end

    DB[(PostgreSQL)]
    EXT[Cloudinary, Gemini, GHTK]
    VNP[VNPay]

    FE -->|REST| SEC --> CTL --> SVC
    FE <-->|Socket.IO| SOCK
    SVC --> REPO --> DB
    SVC --> INT --> EXT
    SVC --> SOCK
    JOB --> SVC
    JOB --> REPO
    FE -->|chuyển trang thanh toán| VNP
    VNP -->|IPN, callback| SEC
```

## Các lớp

| Thư mục | Nhiệm vụ |
|---|---|
| `controller` | Nhận request, lấy người dùng đang đăng nhập, gọi service. Không chứa nghiệp vụ |
| `service` | Nghiệp vụ và transaction |
| `repository` | Truy vấn: Spring Data JPA cho bảng, `JdbcClient` cho thống kê và vector |
| `entity` | Mỗi class ứng với một bảng, kèm các enum trạng thái |
| `dto` | `Body` đọc JSON gửi lên, `Views` quyết định JSON trả về |
| `integration` | Gọi dịch vụ ngoài qua HTTP |
| `security` | Tạo và kiểm tra JWT, băm mật khẩu, kiểm tra token Google |
| `socket` | Gửi sự kiện tức thời |
| `scheduler` | Hủy đơn VNPay quá hạn, chạy mỗi 30 giây |
| `config` | Phân quyền, CORS, kết nối database, định dạng JSON |
| `exception` | `ApiException` cho lỗi nghiệp vụ, `ApiExceptionHandler` đổi lỗi thành JSON |

Không trả thẳng entity ra ngoài. Mọi JSON đi qua `Views`, nhờ đó mật khẩu không bị lộ.

## Một request đi qua hệ thống

Ví dụ `POST /api/orders`:

```mermaid
sequenceDiagram
    participant C as Trình duyệt
    participant S as JwtAuthFilter
    participant O as OrderService
    participant D as PostgreSQL
    participant N as NotificationService

    C->>S: Bearer token
    S->>D: đọc trạng thái và quyền hiện tại
    S->>O: create(userId, body)
    O->>O: tính phí giao hàng (có thể gọi GHTK)
    rect rgb(240, 240, 240)
        Note over O,D: Một transaction
        O->>D: khóa các sản phẩm
        O->>O: tính giá, kiểm tra voucher
        O->>D: lưu đơn, trừ kho, trừ suất flash sale và lượt voucher
    end
    O->>N: báo cho khách và cửa hàng
    O-->>C: 201 và thông tin đơn
```

Hai nguyên tắc áp dụng cho mọi service:

- **Không gọi dịch vụ ngoài khi đang giữ khóa sản phẩm hoặc đơn hàng**, vì dịch vụ chậm sẽ làm người khác phải chờ.
- **Chỉ gửi sự kiện tức thời sau khi transaction đã xong**, để không báo về một đơn cuối cùng không được lưu.

## Các service chính của đơn hàng

| Class | Nhiệm vụ |
|---|---|
| `OrderService` | Xem trước giá, đặt hàng, hủy, đổi trạng thái, xác nhận hoàn tiền |
| `PricingService` | Nơi duy nhất quyết định giá bán |
| `StockService` | Khóa sản phẩm, trừ và trả lại kho |
| `CouponService`, `FlashSaleService` | Kiểm tra, trừ và trả lại lượt voucher, suất flash sale |
| `OrderWorkflow` | Đổi trạng thái đơn, luôn ghi lịch sử |
| `PaymentService` | Tạo địa chỉ thanh toán VNPay, nhận kết quả |
| `ReturnService` | Yêu cầu trả hàng, duyệt, nhận lại hàng |

### Trạng thái đơn

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> PAID: VNPay thành công
    PENDING --> CONFIRMED: COD
    PAID --> CONFIRMED
    CONFIRMED --> SHIPPING
    SHIPPING --> DELIVERED
    PENDING --> CANCELLED
    PAID --> CANCELLED
    CONFIRMED --> CANCELLED
    SHIPPING --> CANCELLED: giao không thành công
    DELIVERED --> RETURNED: đã nhận lại hàng
```

Tiền có trạng thái riêng (`PaymentStatus`): `UNPAID` → `PAID` → `REFUND_PENDING` → `REFUNDED`. Tách riêng vì đơn đã hủy vẫn có thể còn nợ khách tiền hoàn.

### Chống lỗi khi nhiều người thao tác cùng lúc

| Tình huống | Cách xử lý |
|---|---|
| Hai khách mua món cuối cùng | Khóa dòng sản phẩm trước khi kiểm tra và trừ kho |
| Bấm đặt hàng hai lần | `idempotencyKey` duy nhất theo từng khách |
| VNPay gửi kết quả nhiều lần | `txn_ref` là duy nhất trong `payment_transactions` |
| Khách hủy đúng lúc nhân viên xác nhận | Khóa dòng đơn hàng trước khi đổi trạng thái |
| Giá tăng trong lúc khách đang xem | So với `expectedTotal`, tăng thì yêu cầu khách xem lại |

## Bảo mật

- Đăng nhập trả về JWT ký HS256, hạn 24 giờ. Server không lưu phiên.
- Mỗi request, `JwtAuthFilter` đọc trạng thái và quyền từ database. Khóa tài khoản hoặc đổi quyền có hiệu lực ở request kế tiếp.
- Quyền theo đường dẫn khai báo tập trung trong `config/SecurityConfig.java`. Việc kiểm tra dữ liệu có thuộc về người gọi hay không nằm trong service.
- Socket.IO xác thực bằng cùng loại token lúc kết nối. Khóa tài khoản thì server ngắt luôn kết nối.
- Mật khẩu băm bằng BCrypt. Đăng ký không cần xác minh email. Vì ai cũng có thể đăng ký trước bằng email của người khác, khi chủ thật đăng nhập Google lần đầu, mật khẩu cũ của tài khoản bị xoá.
- Kết quả VNPay chỉ được tin khi đúng chữ ký HMAC-SHA512 và đúng số tiền.

## Tức thời (Socket.IO)

`RealtimeGateway` xếp mỗi kết nối vào phòng `user_<id>`; admin và nhân viên có thêm phòng `managers`.

| Sự kiện | Người nhận | Khi nào |
|---|---|---|
| `receiveNotification` | Một người dùng | Có thông báo mới |
| `adminNotification` | Admin, nhân viên | Đơn hàng có thay đổi cần xử lý |
| `receiveMessage`, `messageRecalled`, `seenEvent` | Khách và cửa hàng | Chat |
| `onlineUsers` | Mọi người đã đăng nhập | Có người vào hoặc ra |
| `forceLogout` | Một người dùng | Tài khoản bị khóa |

Danh sách kết nối nằm trong bộ nhớ, nên hiện chỉ chạy được **một bản** backend. Muốn chạy nhiều bản cần thêm kênh chung, ví dụ Redis.

## Tìm kiếm

- **Từ khóa:** mỗi từ khách gõ phải xuất hiện trong ít nhất một trường của sản phẩm.
- **AI:** Gemini đổi sản phẩm và câu hỏi thành vector. Backend so độ giống nhau trong bộ nhớ, chỉ lấy kết quả từ 0,65. Có dưới 3 kết quả thì bổ sung bằng tìm từ khóa.
- Vector được tạo lại ở chế độ nền mỗi khi thêm hoặc sửa sản phẩm.

## Cơ sở dữ liệu

Flyway tạo và nâng cấp bảng khi khởi động, từ `backend/src/main/resources/db/migration/`. Hibernate chỉ kiểm tra bảng khớp với entity, không tự sửa bảng. Giờ lưu theo UTC.

```mermaid
erDiagram
    users ||--o{ orders : ""
    users ||--o{ cart_items : ""
    users ||--o{ reviews : ""
    users ||--o{ messages : ""
    users ||--o{ notifications : ""
    categories ||--o{ products : ""
    products ||--o{ product_images : ""
    products ||--o{ cart_items : ""
    products ||--o{ order_items : ""
    products ||--o{ reviews : ""
    products ||--o{ flash_sale_items : ""
    orders ||--|{ order_items : ""
    orders ||--o{ order_status_history : ""
    orders ||--o{ payment_transactions : ""
    orders ||--o| return_requests : ""
    orders ||--o{ coupon_usages : ""
    coupons ||--o{ coupon_usages : ""
    flash_sales ||--o{ flash_sale_items : ""
    flash_sale_items |o--o{ order_items : ""
    reviews ||--o{ review_likes : ""
```

Màu, size và tồn kho của từng phân loại lưu dạng JSON trong cột `products.variations`, do class `Variations` đọc và ghi.

**Không sửa file migration đã chạy**, kể cả comment: Flyway so mã kiểm tra của file và sẽ không cho ứng dụng khởi động. Luôn thêm file mới.

## Xử lý lỗi

Service ném `ApiException(mã HTTP, thông báo)`. `ApiExceptionHandler` trả về:

```json
{ "error": "Mã giảm giá đã hết hạn", "message": "Mã giảm giá đã hết hạn" }
```

Lỗi ngoài dự kiến được ghi log đầy đủ, còn khách chỉ thấy thông báo chung.

## Kiểm thử

`./mvnw verify` chạy test trên một PostgreSQL thật được mở riêng, không cần Docker. Phần lớn test gọi API như trình duyệt, gồm cả trường hợp nhiều request cùng lúc.

## Thêm một chức năng mới

1. Cần bảng hoặc cột mới: thêm file `V<số>__ten.sql`, rồi sửa `entity`.
2. Viết truy vấn trong `repository`, nghiệp vụ trong `service`.
3. Thêm API trong `controller` và quyền trong `SecurityConfig`. Đường dẫn chưa khai báo thì mặc định yêu cầu đăng nhập.
4. Thêm trường trả về trong `Views`.
5. Viết test kế thừa `ApiTest`.

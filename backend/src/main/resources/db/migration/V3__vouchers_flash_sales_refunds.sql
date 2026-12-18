-- ===== Ma giam gia =====
-- per_user_limit NULL = khong gioi han, giu nguyen cach hoat dong cua cac ma da tao truoc day.
ALTER TABLE coupons
    ADD COLUMN name VARCHAR(255),
    ADD COLUMN type VARCHAR(20) NOT NULL DEFAULT 'PERCENT',
    ADD COLUMN discount_amount DOUBLE PRECISION,
    ADD COLUMN max_discount DOUBLE PRECISION,
    ADD COLUMN min_order_amount DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN start_at TIMESTAMP(3),
    ADD COLUMN per_user_limit INTEGER;

CREATE TABLE coupon_usages (
    id SERIAL PRIMARY KEY,
    coupon_id INTEGER NOT NULL REFERENCES coupons(id) ON DELETE CASCADE,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    order_id INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    created_at TIMESTAMP(3) NOT NULL,
    UNIQUE (coupon_id, order_id)
);
CREATE INDEX coupon_usages_user_idx ON coupon_usages(coupon_id, user_id);

INSERT INTO coupon_usages (coupon_id, user_id, order_id, created_at)
SELECT coupon_id, user_id, id, created_at FROM orders WHERE coupon_id IS NOT NULL AND status <> 'CANCELLED';

-- ===== Flash sale =====
CREATE TABLE flash_sales (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    start_at TIMESTAMP(3) NOT NULL,
    end_at TIMESTAMP(3) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP(3) NOT NULL,
    CHECK (end_at > start_at)
);

CREATE TABLE flash_sale_items (
    id SERIAL PRIMARY KEY,
    flash_sale_id INTEGER NOT NULL REFERENCES flash_sales(id) ON DELETE CASCADE,
    product_id INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    sale_price DOUBLE PRECISION NOT NULL CHECK (sale_price > 0),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    sold INTEGER NOT NULL DEFAULT 0,
    per_user_limit INTEGER CHECK (per_user_limit > 0),
    UNIQUE (flash_sale_id, product_id),
    CHECK (sold >= 0 AND sold <= quantity)
);
CREATE INDEX flash_sale_items_product_idx ON flash_sale_items(product_id);

-- ===== Don hang =====
ALTER TYPE "OrderStatus" ADD VALUE IF NOT EXISTS 'RETURNED';

ALTER TABLE orders
    ADD COLUMN subtotal DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN discount DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN shipping_discount DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN coupon_code VARCHAR(50),
    ADD COLUMN shipping_coupon_id INTEGER REFERENCES coupons(id) ON DELETE SET NULL,
    ADD COLUMN shipping_coupon_code VARCHAR(50),
    ADD COLUMN idempotency_key VARCHAR(64),
    ADD COLUMN payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    ADD COLUMN paid_at TIMESTAMP(3),
    ADD COLUMN delivered_at TIMESTAMP(3),
    ADD COLUMN cancel_reason VARCHAR(500),
    ADD COLUMN refund_amount DOUBLE PRECISION,
    ADD COLUMN refunded_at TIMESTAMP(3),
    ADD COLUMN refund_note VARCHAR(500);
CREATE UNIQUE INDEX orders_idempotency_idx ON orders(user_id, idempotency_key);
CREATE INDEX orders_user_idx ON orders(user_id, created_at);
CREATE INDEX orders_status_idx ON orders(status);

ALTER TABLE order_items ADD COLUMN flash_sale_item_id INTEGER REFERENCES flash_sale_items(id) ON DELETE SET NULL;
CREATE INDEX order_items_order_idx ON order_items(order_id);
CREATE INDEX order_items_product_idx ON order_items(product_id);

-- Don cu: tinh lai tien hang va phan da giam tu tong tien da luu
UPDATE orders o SET subtotal = s.amount, discount = GREATEST(0, s.amount + o.shipping_fee - o.total)
FROM (SELECT order_id, SUM(quantity * price) AS amount FROM order_items GROUP BY order_id) s WHERE s.order_id = o.id;
UPDATE orders o SET coupon_code = c.code FROM coupons c WHERE c.id = o.coupon_id;
UPDATE orders SET payment_status = 'PAID'
WHERE status IN ('PAID', 'DELIVERED') OR (payment_method = 'VNPAY' AND status IN ('CONFIRMED', 'SHIPPING'));

CREATE TABLE order_status_history (
    id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL,
    note VARCHAR(500),
    actor_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP(3) NOT NULL
);
CREATE INDEX order_status_history_order_idx ON order_status_history(order_id);
INSERT INTO order_status_history (order_id, status, note, created_at)
SELECT id, 'PENDING', 'Đặt hàng', created_at FROM orders;

-- Moi ket qua VNPay tra ve, dung de bo qua khi VNPay gui lap
CREATE TABLE payment_transactions (
    id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    txn_ref VARCHAR(100) NOT NULL UNIQUE,
    transaction_no VARCHAR(50),
    amount DOUBLE PRECISION NOT NULL,
    created_at TIMESTAMP(3) NOT NULL
);

CREATE TABLE return_requests (
    id SERIAL PRIMARY KEY,
    order_id INTEGER NOT NULL UNIQUE REFERENCES orders(id) ON DELETE CASCADE,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason VARCHAR(1000) NOT NULL,
    images TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    refund_amount DOUBLE PRECISION NOT NULL,
    admin_note VARCHAR(500),
    created_at TIMESTAMP(3) NOT NULL,
    updated_at TIMESTAMP(3) NOT NULL
);

-- ===== Danh gia, tai khoan =====
CREATE TABLE review_likes (
    review_id INTEGER NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (review_id, user_id)
);
ALTER TABLE users ADD COLUMN otp_attempts INTEGER NOT NULL DEFAULT 0, ADD COLUMN otp_sent_at TIMESTAMP(3);

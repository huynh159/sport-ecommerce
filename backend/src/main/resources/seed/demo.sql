-- Du lieu gia de trinh dien: khach, voucher, flash sale, don hang, danh gia, chat, thong bao, gio hang.
-- Chay boi DemoDataSeeder khi database chua co don hang nao. Ton kho san pham duoc coi la so con lai sau cac don nay.
-- Tai khoan demo dung duoi example.com va khong co mat khau nen khong ai dang nhap duoc.

INSERT INTO users (email, password, role, address, phone, staff_code, position, department, created_at)
VALUES ('nhanvien.demo@example.com', '', 'STAFF', 'Số 54, Nguyễn Lương Bằng, Đà Nẵng', '0900000000', 'DEMO01', 'Tư vấn viên', 'Chăm sóc khách hàng',
        (now() AT TIME ZONE 'utc') - interval '400 days')
ON CONFLICT DO NOTHING;

INSERT INTO users (email, password, address, phone, created_at)
SELECT name || '.demo@example.com', '', address, '09000001' || lpad(n::text, 2, '0'),
       (now() AT TIME ZONE 'utc') - interval '390 days' + n * interval '3 days'
FROM (VALUES
    (1, 'minhanh', '12 Lê Lợi, Hải Châu, Đà Nẵng'), (2, 'quocbao', '45 Nguyễn Huệ, Quận 1, Hồ Chí Minh'),
    (3, 'thuha', '33 Hùng Vương, Ba Đình, Hà Nội'), (4, 'ducthinh', '78 Hai Bà Trưng, Hoàn Kiếm, Hà Nội'),
    (5, 'ngoclinh', '15 Lê Duẩn, Phú Hội, Huế'), (6, 'hoangnam', '67 Võ Nguyên Giáp, Sơn Trà, Đà Nẵng'),
    (7, 'phuongthao', '101 Lý Tự Trọng, Quận 1, Hồ Chí Minh'), (8, 'giahuy', '19 Ngô Quyền, Hồng Bàng, Hải Phòng'),
    (9, 'khanhvy', '28 Pasteur, Quận 3, Hồ Chí Minh'), (10, 'tuankiet', '42 Quang Trung, Hải Châu, Đà Nẵng'),
    (11, 'baochau', '8 Trần Hưng Đạo, Ninh Kiều, Cần Thơ'), (12, 'anhtuan', '120 Điện Biên Phủ, Thanh Khê, Đà Nẵng'),
    (13, 'myduyen', '5 Trần Phú, Nha Trang, Khánh Hòa'), (14, 'vanphuc', '90 Cầu Giấy, Cầu Giấy, Hà Nội'),
    (15, 'haiyen', '63 Nguyễn Trãi, Quận 5, Hồ Chí Minh'), (16, 'trunghieu', '77 Lê Hồng Phong, Vinh, Nghệ An')
) AS t(n, name, address)
ON CONFLICT DO NOTHING;

INSERT INTO coupons (code, name, type, discount_percent, discount_amount, max_discount, min_order_amount, start_at,
                     expiry_date, quantity, per_user_limit)
VALUES
    ('CHAOBAN50', 'Quà chào bạn mới, giảm 50.000đ', 'FIXED', 0, 50000, NULL, 300000, NULL, current_date + 365, 438, 1),
    ('SMART10', 'Giảm 10%, tối đa 150.000đ', 'PERCENT', 10, NULL, 150000, 500000, NULL, current_date + 365, 265, 5),
    ('GIAM200K', 'Giảm 200.000đ cho đơn từ 3 triệu', 'FIXED', 0, 200000, NULL, 3000000, NULL, current_date + 365, 172, 5),
    ('FREESHIP', 'Miễn phí vận chuyển tối đa 30.000đ', 'FREE_SHIPPING', 0, NULL, 30000, 200000, NULL, current_date + 365, 821, NULL),
    ('SAPTOI15', 'Giảm 15%, tối đa 300.000đ, mở vào tháng sau', 'PERCENT', 15, NULL, 300000, 1000000,
     (now() AT TIME ZONE 'utc') + interval '30 days', current_date + 90, 200, 1)
ON CONFLICT (code) DO NOTHING;

INSERT INTO flash_sales (name, start_at, end_at, created_at)
SELECT name, t + from_day * interval '1 day', t + to_day * interval '1 day', t - interval '2 days'
FROM (SELECT now() AT TIME ZONE 'utc' AS t) clock,
     (VALUES ('Flash Sale Giá Sốc', -1, 30), ('Flash Sale Đồ Tập', 31, 34)) AS s(name, from_day, to_day);

INSERT INTO flash_sale_items (flash_sale_id, product_id, sale_price, quantity, sold, per_user_limit)
SELECT f.id, p.id, round((coalesce(p.sale_price, p.price) * 0.85 / 10000)::numeric) * 10000, 50,
       CASE WHEN f.start_at < now() AT TIME ZONE 'utc' THEN 9 + (p.id * 7) % 33 ELSE 0 END, 2
FROM flash_sales f
JOIN (SELECT p.*, row_number() OVER (PARTITION BY c.name ORDER BY p.id) AS n, c.name AS category
      FROM products p JOIN categories c ON c.id = p.category_id WHERE p.status = 'ACTIVE' AND NOT p.is_pinned) p
  ON p.n = 1 AND ((f.name = 'Flash Sale Giá Sốc' AND p.category IN ('Giày Chạy Bộ', 'Giày Sneaker', 'Giày Cầu Lông',
        'Giày Bóng Rổ & Tập Luyện', 'Áo Polo', 'Áo Khoác', 'Balo & Túi', 'Vợt Thể Thao'))
    OR (f.name = 'Flash Sale Đồ Tập' AND p.category IN ('Áo Thun Thể Thao', 'Quần Short', 'Quần Dài', 'Đồ Tập Nữ')));

DO $$
DECLARE
    t timestamp := date_trunc('milliseconds', now() AT TIME ZONE 'utc');
    staff integer := (SELECT id FROM users WHERE email = 'nhanvien.demo@example.com');
    -- customer@gmail.com chi co tren may dev; khach nay co du moi trang thai don de thu
    customers integer[] := ARRAY(SELECT id FROM users WHERE email = 'customer@gmail.com')
        || ARRAY(SELECT id FROM users WHERE email LIKE '%.demo@example.com' AND role = 'CUSTOMER' ORDER BY id);
    addresses text[] := ARRAY(SELECT address FROM users WHERE email LIKE '%.demo@example.com' AND role = 'CUSTOMER' ORDER BY id);
    goods integer[] := ARRAY(SELECT id FROM products WHERE status = 'ACTIVE' ORDER BY is_pinned DESC, md5(sku));
    good products; pick jsonb; code coupons; ship coupons;
    i integer; k integer; who integer; oid integer; item integer; qty integer; used integer[];
    age double precision; made timestamp; paid timestamp; done timestamp; dice double precision;
    state text; pay text; method text; unit double precision; amount double precision; cut double precision; cutship double precision;
    reason text; stars integer; category text; kind text; said text;
BEGIN
    PERFORM setseed(0.42);
    FOR i IN REVERSE 240..1 LOOP
        -- don cang gan day cang nhieu; 8 don moi nhat rai deu cac trang thai
        age := CASE WHEN i <= 8 THEN (ARRAY[0.04, 0.12, 0.8, 1.6, 2.5, 5, 6, 9])[i] ELSE 1 + 330 * power((i - 8) / 232.0, 1.5) + random() END;
        who := CASE WHEN i <= 8 THEN customers[1] ELSE customers[1 + floor(random() * array_length(customers, 1))::int] END;
        made := t - age * interval '1 day';
        method := CASE WHEN random() < 0.45 THEN 'VNPAY' ELSE 'COD' END;
        dice := random();
        state := CASE
            WHEN i = 1 THEN 'PENDING' WHEN i = 2 THEN 'PAID' WHEN i = 3 THEN 'CONFIRMED' WHEN i = 4 THEN 'SHIPPING'
            WHEN i = 5 THEN 'CANCELLED' WHEN i <= 8 THEN 'DELIVERED'
            WHEN age < 1.8 THEN CASE WHEN dice < 0.5 THEN CASE method WHEN 'COD' THEN 'PENDING' ELSE 'PAID' END ELSE 'CONFIRMED' END
            WHEN age < 4 THEN 'SHIPPING'
            WHEN dice < 0.07 THEN 'CANCELLED' WHEN dice < 0.12 AND age > 10 THEN 'RETURNED' ELSE 'DELIVERED' END;
        IF i <= 2 THEN method := CASE i WHEN 1 THEN 'COD' ELSE 'VNPAY' END; END IF;

        INSERT INTO orders (user_id, total, address, phone, note, payment_method, status, created_at, shipping_fee)
        SELECT who, 0, CASE WHEN u.email LIKE '%@example.com' THEN u.address ELSE addresses[1] END,
               coalesce(u.phone, '0900000100'),
               CASE WHEN random() < 0.3 THEN (ARRAY['Giao giờ hành chính', 'Gọi trước khi giao giúp mình', 'Để ở quầy lễ tân'])[1 + floor(random() * 3)::int] END,
               method, state::"OrderStatus", made, 30000
        FROM users u WHERE u.id = who RETURNING id INTO oid;

        amount := 0; used := '{}';
        FOR k IN 1..(ARRAY[1, 1, 1, 2, 2, 3])[1 + floor(random() * 6)::int] LOOP
            item := goods[1 + floor(power(random(), 1.6) * array_length(goods, 1))::int]; -- tinh truoc vi random() trong WHERE chay lai moi dong
            SELECT * INTO good FROM products WHERE id = item;
            CONTINUE WHEN good.id = ANY(used);
            used := used || good.id;
            pick := good.variations::jsonb -> floor(random() * jsonb_array_length(good.variations::jsonb))::int;
            unit := coalesce(good.sale_price, good.price);
            qty := CASE WHEN unit < 1000000 AND random() < 0.35 THEN 2 ELSE 1 END;
            INSERT INTO order_items (order_id, product_id, quantity, color, size, price)
            VALUES (oid, good.id, qty, pick ->> 'color', pick ->> 'size', unit);
            amount := amount + unit * qty;
        END LOOP;

        -- voucher: mot ma giam gia va mot ma freeship, dung dieu kien don toi thieu va luot moi khach
        code := NULL; ship := NULL; cut := 0; cutship := 0;
        IF random() < 0.45 THEN
            SELECT c.* INTO code FROM coupons c
            WHERE c.code IN ('CHAOBAN50', 'SMART10', 'GIAM200K') AND c.min_order_amount <= amount
              AND (SELECT count(*) FROM coupon_usages x WHERE x.coupon_id = c.id AND x.user_id = who) < c.per_user_limit
            ORDER BY random() LIMIT 1;
            IF code.id IS NOT NULL THEN
                cut := CASE code.type WHEN 'PERCENT' THEN least(round((amount * code.discount_percent / 100)::numeric), code.max_discount) ELSE code.discount_amount END;
            END IF;
        END IF;
        IF random() < 0.5 AND amount >= 200000 THEN
            SELECT * INTO ship FROM coupons c WHERE c.code = 'FREESHIP'; cutship := 30000;
        END IF;
        IF state <> 'CANCELLED' THEN
            INSERT INTO coupon_usages (coupon_id, user_id, order_id, created_at)
            SELECT x, who, oid, made FROM unnest(ARRAY[code.id, ship.id]) x WHERE x IS NOT NULL;
        END IF;

        reason := CASE state
            WHEN 'CANCELLED' THEN (ARRAY['Khách đổi ý, muốn chọn mẫu khác', 'Khách đặt nhầm size', 'Không liên lạc được với khách'])[1 + floor(random() * 3)::int]
            WHEN 'RETURNED' THEN (ARRAY['Giày hơi chật, mình muốn trả lại', 'Màu thực tế không hợp với mình', 'Sản phẩm bị lỗi đường may'])[1 + floor(random() * 3)::int] END;
        paid := CASE WHEN method = 'VNPAY' THEN made + interval '4 minutes' WHEN state IN ('DELIVERED', 'RETURNED') THEN made + interval '3 days' END;
        done := CASE WHEN state IN ('DELIVERED', 'RETURNED') THEN made + interval '3 days' END;
        pay := CASE WHEN paid IS NULL THEN 'UNPAID' WHEN state IN ('CANCELLED', 'RETURNED') THEN 'REFUNDED' ELSE 'PAID' END;
        UPDATE orders SET subtotal = amount, discount = cut, shipping_discount = cutship, total = amount - cut + 30000 - cutship,
            coupon_id = code.id, coupon_code = code.code, shipping_coupon_id = ship.id, shipping_coupon_code = ship.code,
            payment_status = pay, paid_at = paid, delivered_at = done,
            cancel_reason = CASE WHEN state = 'CANCELLED' THEN reason END,
            refund_amount = CASE WHEN pay = 'REFUNDED' THEN amount - cut + 30000 - cutship END,
            refunded_at = CASE WHEN pay = 'REFUNDED' THEN coalesce(done + interval '4 days', made + interval '1 day') END,
            refund_note = CASE WHEN pay = 'REFUNDED' THEN 'Đã chuyển khoản hoàn tiền' END
        WHERE id = oid;
        IF method = 'VNPAY' THEN
            INSERT INTO payment_transactions (order_id, txn_ref, transaction_no, amount, created_at)
            VALUES (oid, 'DEMO-' || oid, 'DEMO' || lpad(oid::text, 8, '0'), amount - cut + 30000 - cutship, paid);
        END IF;

        INSERT INTO order_status_history (order_id, status, note, actor_id, created_at)
        SELECT oid, h.status, h.note, h.actor, h.at FROM (VALUES
            (1, 'PENDING', 'Đặt hàng', who, made, true),
            (2, 'PAID', 'Thanh toán VNPay', NULL, paid, method = 'VNPAY'),
            (3, 'CANCELLED', reason, who, made + interval '6 hours', state = 'CANCELLED'),
            (4, 'CONFIRMED', NULL, staff, made + interval '12 hours', state IN ('CONFIRMED', 'SHIPPING', 'DELIVERED', 'RETURNED')),
            (5, 'SHIPPING', NULL, staff, made + interval '1 day', state IN ('SHIPPING', 'DELIVERED', 'RETURNED')),
            (6, 'DELIVERED', NULL, staff, done, state IN ('DELIVERED', 'RETURNED')),
            (7, 'RETURN_REQUESTED', reason, who, done + interval '1 day', state = 'RETURNED'),
            (8, 'RETURN_APPROVED', NULL, staff, done + interval '2 days', state = 'RETURNED'),
            (9, 'RETURNED', 'Đã nhận lại hàng', staff, done + interval '3 days', state = 'RETURNED'),
            (10, 'REFUNDED', 'Đã chuyển khoản hoàn tiền', staff, coalesce(done + interval '4 days', made + interval '1 day'), pay = 'REFUNDED')
        ) AS h(n, status, note, actor, at, ok) WHERE h.ok ORDER BY h.n;

        IF state = 'RETURNED' THEN
            INSERT INTO return_requests (order_id, user_id, reason, status, refund_amount, admin_note, created_at, updated_at)
            SELECT oid, who, reason, 'RECEIVED', o.total, 'Đã nhận lại hàng', done + interval '1 day', done + interval '3 days' FROM orders o WHERE o.id = oid;
        ELSIF i = 8 THEN -- don vua giao, dang cho cua hang duyet tra
            INSERT INTO return_requests (order_id, user_id, reason, status, refund_amount, created_at, updated_at)
            SELECT oid, who, 'Mình đặt nhầm size, muốn trả lại', 'PENDING', o.total, t - interval '2 hours', t - interval '2 hours' FROM orders o WHERE o.id = oid;
            INSERT INTO order_status_history (order_id, status, note, actor_id, created_at)
            VALUES (oid, 'RETURN_REQUESTED', 'Mình đặt nhầm size, muốn trả lại', who, t - interval '2 hours');
        END IF;

        -- Danh gia: chi don da giao; chua danh gia don 6 va 8 de con thu chuc nang
        IF state = 'DELIVERED' AND i NOT IN (6, 8) THEN
            FOR item, category, said IN
                SELECT oi.id, c.name, concat_ws(', ', oi.color, oi.size) FROM order_items oi
                JOIN products p ON p.id = oi.product_id JOIN categories c ON c.id = p.category_id WHERE oi.order_id = oid
            LOOP
                CONTINUE WHEN random() > 0.8;
                dice := random();
                stars := CASE WHEN dice < 0.62 THEN 5 WHEN dice < 0.88 THEN 4 WHEN dice < 0.96 THEN 3 ELSE 2 END;
                kind := CASE WHEN category LIKE 'Giày%' OR category LIKE 'Dép%' THEN 'giay'
                             WHEN category LIKE 'Áo%' OR category LIKE 'Quần%' OR category = 'Đồ Tập Nữ' THEN 'ao'
                             WHEN category = 'Vợt Thể Thao' THEN 'vot' ELSE 'khac' END;
                INSERT INTO reviews (user_id, product_id, rating, comment, variation, order_item_id, created_at)
                SELECT who, oi.product_id, stars, (CASE
                    WHEN stars <= 2 THEN ARRAY['Hàng ổn nhưng giao chậm hơn dự kiến.', 'Không hợp với mình lắm, màu hơi khác so với ảnh.']
                    WHEN stars = 3 THEN ARRAY['Tạm ổn trong tầm giá, đóng gói bình thường.', 'Dùng được, size hơi lệch so với mình hay mặc.']
                    WHEN kind = 'giay' THEN ARRAY['Đi êm chân, đúng size, mang cả ngày không đau.', 'Form ôm vừa, đế bám tốt. Rất đáng tiền.', 'Đẹp hơn trong ảnh, phối đồ kiểu nào cũng hợp.', 'Mang đi tập một tuần rồi, nhẹ và thoáng. Sẽ ủng hộ tiếp.', 'Giao nhanh, hộp nguyên vẹn. Bạn nào chân bè nên tăng nửa size.', 'Mua tặng chồng, anh ấy khen êm suốt.']
                    WHEN kind = 'ao' THEN ARRAY['Vải mát, co giãn tốt, giặt không bị nhăn.', 'Mặc lên dáng đẹp, đường may chắc chắn.', 'Thoáng, nhanh khô, đi tập rất thích.', 'Đúng size theo tư vấn, màu chuẩn như ảnh.', 'Chất vải xịn hơn mong đợi, sẽ mua thêm màu khác.']
                    WHEN kind = 'vot' THEN ARRAY['Vợt cân bằng tốt, đánh đằm tay.', 'Cầm chắc, lực ra tốt, hợp với người chơi phong trào.', 'Đóng gói kỹ, vợt đẹp, đánh thử rất ưng.']
                    ELSE ARRAY['Chắc chắn, nhiều ngăn tiện dùng.', 'Hàng đẹp, đúng mô tả, giao nhanh.', 'Dùng hằng ngày rất ổn, giá hợp lý.', 'Nhỏ gọn, chất liệu tốt, sẽ mua thêm.'] END)
                        [1 + floor(random() * CASE WHEN stars <= 3 THEN 2 WHEN kind = 'giay' THEN 6 WHEN kind = 'ao' THEN 5 WHEN kind = 'vot' THEN 3 ELSE 4 END)::int],
                    said, item, least(done + (0.3 + random() * 4) * interval '1 day', t - interval '1 hour')
                FROM order_items oi WHERE oi.id = item;
            END LOOP;
        END IF;

        -- Thong bao cho khach va quan ly
        INSERT INTO notifications (user_id, content, link, is_read, created_at)
        VALUES (who, 'Đơn hàng #' || oid || CASE state
            WHEN 'PENDING' THEN ' đã được đặt thành công! Cảm ơn bạn.' WHEN 'PAID' THEN ' đã thanh toán thành công.'
            WHEN 'CONFIRMED' THEN ' của bạn đã được xác nhận và đang chuẩn bị.' WHEN 'SHIPPING' THEN ' của bạn đang được giao.'
            WHEN 'DELIVERED' THEN ' của bạn đã giao thành công.' WHEN 'CANCELLED' THEN ' của bạn đã bị hủy. Lý do: ' || reason || '.'
            ELSE ' đã được hoàn tiền.' END, '/orders', age > 3, least(coalesce(done, made + interval '10 minutes'), t));
        IF age < 4 THEN
            INSERT INTO notifications (user_id, content, link, is_read, created_at)
            SELECT u.id, 'Đơn hàng mới #' || oid || ' vừa được đặt!', '/admin/orders', state NOT IN ('PENDING', 'PAID'), made
            FROM users u WHERE u.role IN ('ADMIN', 'STAFF') AND u.status = 'ACTIVE';
        END IF;
    END LOOP;

    INSERT INTO review_likes (review_id, user_id)
    SELECT r.id, u.id FROM reviews r JOIN users u ON u.id = ANY(customers) AND u.id <> r.user_id
    WHERE r.rating >= 3 AND random() < 0.15;
    UPDATE reviews r SET likes = (SELECT count(*) FROM review_likes l WHERE l.review_id = r.id);

    INSERT INTO cart_items (user_id, product_id, quantity, color, size, price)
    SELECT customers[c], p.id, 1, p.variations::jsonb -> 0 ->> 'color', p.variations::jsonb -> 0 ->> 'size', coalesce(p.sale_price, p.price)
    FROM generate_series(1, 5) c, generate_series(1, 3) n JOIN LATERAL (SELECT * FROM products WHERE id = goods[c * 3 + n]) p ON true;

    -- Chat: khach nhan cho cua hang, nhan vien demo tra loi
    INSERT INTO messages (sender_id, receiver_id, customer_id, content, status, created_at)
    SELECT CASE WHEN m.shop THEN staff ELSE customers[m.c] END,
           CASE WHEN m.shop THEN customers[m.c] ELSE coalesce((SELECT min(id) FROM users WHERE role = 'ADMIN'), staff) END,
           customers[m.c], m.content, CASE WHEN m.seen THEN 'SEEN' ELSE 'SENT' END,
           t - m.c * interval '5 hours' + m.n * interval '3 minutes' - interval '20 minutes'
    FROM (VALUES
        (1, 1, false, 'Shop ơi, giày Supernova Rise 3 còn size UK 8 không ạ?', true),
        (1, 2, true, 'Dạ còn bạn nhé. Bạn thường mang size EU bao nhiêu để mình tư vấn chuẩn hơn ạ?', true),
        (1, 3, false, 'Mình hay mang 42.', true),
        (1, 4, true, 'Vậy UK 8 là vừa với bạn ạ. Mẫu này đang giảm 30%, bạn đặt trên web được luôn nhé.', false),
        (2, 1, false, 'Mình muốn đổi size cho đơn vừa nhận thì làm sao ạ?', true),
        (2, 2, true, 'Bạn vào Đơn mua, chọn đơn rồi bấm Yêu cầu trả hàng trong vòng 7 ngày giúp mình nhé.', true),
        (2, 3, false, 'Mình gửi yêu cầu rồi, cảm ơn shop!', true),
        (3, 1, false, 'Áo polo Adidas Climacool có co giãn không shop?', true),
        (3, 2, true, 'Dạ áo nhẹ, thoáng và co giãn nhẹ, mặc chơi tennis rất thoải mái ạ.', true),
        (4, 1, false, 'Vợt Axforce 80 JR có căng dây sẵn không ạ?', false),
        (4, 2, false, 'Nếu chưa thì shop có nhận căng dây không?', false),
        (5, 1, false, 'Ship về Cần Thơ mất mấy ngày vậy shop?', true),
        (5, 2, true, 'Dạ khoảng 3 đến 5 ngày bạn nhé.', true),
        (6, 1, false, 'Mã FREESHIP dùng chung với SMART10 được không ạ?', false)
    ) AS m(c, n, shop, content, seen) ORDER BY m.c DESC, m.n;
END $$;

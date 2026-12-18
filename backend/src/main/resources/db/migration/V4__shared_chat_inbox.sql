-- Moi tin nhan thuoc hoi thoai cua mot khach voi cua hang; admin va nhan vien dung chung hop thu.
ALTER TABLE messages ADD COLUMN customer_id INTEGER REFERENCES users(id) ON DELETE CASCADE;

UPDATE messages m SET customer_id = CASE WHEN s.role = 'CUSTOMER' THEN s.id ELSE r.id END
FROM users s, users r
WHERE s.id = m.sender_id AND r.id = m.receiver_id AND (s.role = 'CUSTOMER') <> (r.role = 'CUSTOMER');

CREATE INDEX messages_customer_idx ON messages(customer_id, created_at);

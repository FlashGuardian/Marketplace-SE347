-- ------------------------------------------------------------
-- Migration 002: purchases và orders.purchase_id
-- Mục đích: UC10 gom các phần đơn (orders) theo người bán vào một giao dịch mua chung (purchases),
--           và chống đặt trùng bằng idempotency key theo người mua.
-- Phạm vi: bảng purchases mới; cột orders.purchase_id (NOT NULL, FK); dữ liệu đơn cũ được gán
--          vào một purchase riêng cho mỗi đơn để vẫn xem được ở tab mua.
-- ------------------------------------------------------------

CREATE TABLE purchases (
  id              BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  purchase_code   VARCHAR(20)     NOT NULL,                 -- mã giao dịch hiển thị cho người dùng
  buyer_id        BIGINT UNSIGNED NOT NULL,
  total_amount    DECIMAL(12,0)   NOT NULL,                 -- tổng các phần đơn
  idempotency_key VARCHAR(64)     NOT NULL,                 -- header Idempotency-Key do client gửi
  request_hash    CHAR(64)        NOT NULL,                 -- SHA-256 nội dung yêu cầu
  created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_purchases_code  UNIQUE (purchase_code),
  CONSTRAINT uq_purchases_idem  UNIQUE (buyer_id, idempotency_key),
  CONSTRAINT fk_purchases_buyer FOREIGN KEY (buyer_id) REFERENCES users(id),
  CONSTRAINT ck_purchases_total CHECK (total_amount >= 0),
  INDEX idx_purchases_buyer (buyer_id, created_at)        -- tab "Đơn mua"
) ENGINE=InnoDB;

ALTER TABLE orders ADD COLUMN purchase_id BIGINT UNSIGNED NULL AFTER id;

-- Backfill: mỗi đơn cũ thành một purchase riêng (cùng người mua, tổng tiền, thời điểm tạo)
INSERT INTO purchases (purchase_code, buyer_id, total_amount, idempotency_key, request_hash, created_at)
SELECT o.order_code, o.buyer_id, o.total_amount, CONCAT('legacy-', o.id), REPEAT('0', 64), o.created_at
FROM orders o
ORDER BY o.id;

UPDATE orders o
JOIN purchases p ON p.purchase_code = o.order_code
SET o.purchase_id = p.id;

ALTER TABLE orders
  MODIFY purchase_id BIGINT UNSIGNED NOT NULL,
  ADD INDEX idx_orders_purchase (purchase_id),
  ADD CONSTRAINT fk_orders_purchase FOREIGN KEY (purchase_id) REFERENCES purchases(id);

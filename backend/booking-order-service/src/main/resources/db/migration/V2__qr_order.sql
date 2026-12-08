-- ============================================================
-- V2: QR ordering, bỏ đặt bàn
--   * Bàn có mã QR riêng để khách quét và gọi món trực tiếp.
--   * Xoá bảng bookings và tham chiếu booking trong orders.
-- ============================================================

-- 1) Thêm mã QR cho bàn + ảnh QR (data URL base64)
ALTER TABLE tables ADD COLUMN qr_code UUID;
ALTER TABLE tables ADD COLUMN qr_code_image_url TEXT;

-- Sinh QR cho các bàn đã tồn tại
UPDATE tables SET qr_code = gen_random_uuid() WHERE qr_code IS NULL;

ALTER TABLE tables ALTER COLUMN qr_code SET NOT NULL;
ALTER TABLE tables ADD CONSTRAINT uq_tables_qr_code UNIQUE (qr_code);

-- 2) Bỏ tham chiếu booking trong đơn
DROP INDEX IF EXISTS idx_orders_booking;
ALTER TABLE orders DROP COLUMN IF EXISTS booking_id;

-- 3) Xoá bảng bookings (không còn dùng)
DROP TABLE IF EXISTS bookings CASCADE;

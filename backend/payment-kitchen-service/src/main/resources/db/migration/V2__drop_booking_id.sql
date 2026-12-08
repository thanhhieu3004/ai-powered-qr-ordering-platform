-- ============================================================
-- V2: bỏ tham chiếu đặt bàn (booking) khỏi giao dịch thanh toán.
-- ============================================================

ALTER TABLE transactions DROP COLUMN IF EXISTS booking_id;

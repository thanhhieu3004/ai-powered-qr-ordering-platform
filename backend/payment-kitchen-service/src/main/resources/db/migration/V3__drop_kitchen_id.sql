-- ============================================================
-- V3: bỏ kitchen_id khỏi đơn bếp (chỉ còn một bếp duy nhất).
-- ============================================================

DROP INDEX IF EXISTS idx_kitchen_orders_kitchen_status;
ALTER TABLE kitchen_orders DROP COLUMN IF EXISTS kitchen_id;
CREATE INDEX idx_kitchen_orders_status ON kitchen_orders (status);

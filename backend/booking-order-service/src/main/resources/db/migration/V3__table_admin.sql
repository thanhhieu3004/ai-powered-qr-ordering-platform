-- ============================================================
-- V3: Quản trị bàn ăn
--   * Bỏ khái niệm tầng (floor) - không còn dùng.
--   * Thêm created_at/updated_at/deleted_at phục vụ CRUD + xoá mềm.
--   * Ràng buộc số bàn duy nhất chỉ áp dụng cho bàn còn hoạt động.
-- ============================================================

-- 1) Bỏ cột tầng (nullable, không còn logic sử dụng)
ALTER TABLE tables DROP COLUMN IF EXISTS floor_id;

-- 2) Mốc thời gian tạo/sửa + xoá mềm
ALTER TABLE tables ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE tables ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE tables ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;

-- 3) Số bàn duy nhất trong phạm vi bàn còn hoạt động
CREATE UNIQUE INDEX IF NOT EXISTS uq_tables_number_active
    ON tables (number)
    WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_tables_deleted_at ON tables (deleted_at)
    WHERE deleted_at IS NOT NULL;
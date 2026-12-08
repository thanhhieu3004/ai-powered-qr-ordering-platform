-- ============================================================
-- Menu-Review Service schema (V2): bỏ phần đánh giá món ăn.
-- Thêm migration mới thay vì sửa V1 để không phá checksum Flyway
-- trên các database đã tồn tại.
-- ============================================================

DROP INDEX IF EXISTS idx_reviews_dish;
DROP INDEX IF EXISTS idx_reviews_sentiment;
DROP TABLE IF EXISTS dish_reviews;
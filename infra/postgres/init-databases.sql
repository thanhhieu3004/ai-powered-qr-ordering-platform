-- ============================================================
-- Tạo database cho từng microservice (single PostgreSQL instance
-- để tiết kiệm RAM trên máy cá nhân).
-- Được chạy tự động bởi image postgres qua /docker-entrypoint-initdb.d.
-- ============================================================

CREATE DATABASE booking_order_db;
CREATE DATABASE menu_review_db;
CREATE DATABASE payment_kitchen_db;

-- pgvector: extension được bật trong từng DB cần dùng (menu_review_db).
-- (postgres image mặc định chưa có pgvector -> dùng image pgvector/pgvector)
\connect menu_review_db
CREATE EXTENSION IF NOT EXISTS vector;

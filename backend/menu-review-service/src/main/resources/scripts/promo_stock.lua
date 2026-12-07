-- ============================================================
-- Trừ suất khuyến mãi ATOMIC (Redis + Lua)
--
-- KEYS[1] : promo:stock:{dishId}
-- ARGV[1] : số lượng cần trừ
--
-- Trả về:
--   >= 0 : số suất còn lại sau khi trừ
--   -1   : không đủ suất
--   -2   : key chưa được khởi tạo
-- ============================================================

local key = KEYS[1]
local requested = tonumber(ARGV[1])
local current = tonumber(redis.call('GET', key))

if current == nil then
    return -2
end

if current >= requested then
    return redis.call('DECRBY', key, requested)
end

return -1

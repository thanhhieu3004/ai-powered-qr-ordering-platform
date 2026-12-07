-- ============================================================
-- Token Bucket rate limiter (atomic, chạy trong Redis)
--
-- KEYS[1] : khoá bucket, ví dụ "ratelimit:bookings:user:abc"
-- ARGV[1] : capacity        - sức chứa tối đa của bucket (burst)
-- ARGV[2] : refillRate      - số token nạp thêm mỗi giây
-- ARGV[3] : now             - thời điểm hiện tại (epoch millis)
-- ARGV[4] : requestedTokens - số token xin cho request này (thường = 1)
-- ARGV[5] : ttlSeconds      - TTL của key (tự dọn bucket không hoạt động)
--
-- Trả về: { allowed, remainingTokens }
--   allowed        : 1 nếu cho phép, 0 nếu vượt hạn mức
--   remainingTokens: số token còn lại sau khi trừ (làm tròn xuống)
-- ============================================================

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local refillRate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])
local ttl = tonumber(ARGV[5])

local data = redis.call('HMGET', key, 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])

if tokens == nil then
    -- Bucket mới: đầy token
    tokens = capacity
    ts = now
end

-- Nạp token theo thời gian trôi qua (giới hạn ở capacity)
local deltaSeconds = math.max(0, now - ts) / 1000.0
tokens = math.min(capacity, tokens + deltaSeconds * refillRate)

local allowed = 0
if tokens >= requested then
    allowed = 1
    tokens = tokens - requested
end

redis.call('HSET', key, 'tokens', tokens, 'ts', now)
redis.call('EXPIRE', key, ttl)

return { allowed, math.floor(tokens) }

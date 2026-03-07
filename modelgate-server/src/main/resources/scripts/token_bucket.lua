--[[
  令牌桶限流 Lua 脚本（原子操作）

  KEYS[1] = 桶的 Redis Key (e.g. rate:tenant:1:rpm)
  ARGV[1] = capacity     桶容量（最大令牌数）
  ARGV[2] = refill_rate  每秒填充速率（RPM 场景传 capacity/60）
  ARGV[3] = now          当前时间戳（秒，由调用方传入保证一致性）
  ARGV[4] = requested    本次请求消耗的令牌数（通常为 1）
  ARGV[5] = ttl          Key 过期时间（秒）

  返回值（数组）:
    [1] = 1 放行 / 0 拒绝
    [2] = 剩余令牌数
    [3] = 下次可用等待秒数（被拒绝时有意义）
--]]

local key         = KEYS[1]
local capacity    = tonumber(ARGV[1])
local refill_rate = tonumber(ARGV[2])
local now         = tonumber(ARGV[3])
local requested   = tonumber(ARGV[4])
local ttl         = tonumber(ARGV[5])

-- 读取桶当前状态
local bucket      = redis.call('hmget', key, 'tokens', 'last_refill')
local tokens      = tonumber(bucket[1])
local last_refill = tonumber(bucket[2])

-- 首次访问：初始化为满桶
if tokens == nil then
    tokens      = capacity
    last_refill = now
end

-- 计算自上次填充以来应补充的令牌数
local elapsed = math.max(0, now - last_refill)
tokens = math.min(capacity, tokens + elapsed * refill_rate)

-- 更新填充时间为当前
last_refill = now

local allowed   = 0
local remaining = tokens
local wait_secs = 0

if tokens >= requested then
    -- 放行：扣减令牌
    tokens    = tokens - requested
    remaining = tokens
    allowed   = 1
else
    -- 拒绝：计算需要等待多少秒才能攒够令牌
    remaining = tokens
    local deficit = requested - tokens
    if refill_rate > 0 then
        wait_secs = math.ceil(deficit / refill_rate)
    else
        wait_secs = 60
    end
end

-- 写回桶状态并设置 TTL 防止僵尸 Key
redis.call('hmset', key, 'tokens', tostring(tokens), 'last_refill', tostring(last_refill))
redis.call('expire', key, ttl)

return { allowed, math.floor(remaining), wait_secs }

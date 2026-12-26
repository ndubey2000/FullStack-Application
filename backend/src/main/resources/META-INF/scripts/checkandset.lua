-- KEYS[1] = rate-limit key
-- ARGV[1] = max allowed requests in window
-- ARGV[2] = window duration in milliseconds

local max_requests = tonumber(ARGV[1])
local window_ms = tonumber(ARGV[2])

local current = redis.call("INCR", KEYS[1])
if current == 1 then
  redis.call("PEXPIRE", KEYS[1], window_ms)
end

local ttl = redis.call("PTTL", KEYS[1])
if ttl < 0 then
  ttl = window_ms
end

if current > max_requests then
  return {0, current, ttl}
end

return {1, current, ttl}
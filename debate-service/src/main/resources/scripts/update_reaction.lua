if redis.call('EXISTS', KEYS[3]) == 1 then return -1 end
local value = redis.call('HGET', KEYS[1], ARGV[1] .. ':' .. ARGV[3])
if value == false then return 0 end
local sep = string.find(value, '|', 1, true)
if not sep then return 0 end
local oldType = string.sub(value, 1, sep - 1)
local oldTs = string.sub(value, sep + 1)
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. oldType, -1)
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. ARGV[2], 1)
redis.call('HSET', KEYS[1], ARGV[1] .. ':' .. ARGV[3], ARGV[2] .. '|' .. oldTs)
redis.call('EXPIRE', KEYS[1], tonumber(ARGV[4]))
redis.call('EXPIRE', KEYS[2], tonumber(ARGV[4]))
return 1
if redis.call('EXISTS', KEYS[3]) == 1 then return -1 end
if redis.call('HEXISTS', KEYS[1], ARGV[1] .. ':' .. ARGV[3]) == 1 then return 0 end
if redis.call('HEXISTS', KEYS[2], ARGV[1] .. ':' .. ARGV[2]) == 0
    and redis.call('HLEN', KEYS[2]) >= tonumber(ARGV[6]) then return 3 end
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. ARGV[2], 1)
redis.call('HSET', KEYS[1], ARGV[1] .. ':' .. ARGV[3], ARGV[2] .. '|' .. ARGV[4])
redis.call('EXPIRE', KEYS[1], tonumber(ARGV[5]))
redis.call('EXPIRE', KEYS[2], tonumber(ARGV[5]))
return 1
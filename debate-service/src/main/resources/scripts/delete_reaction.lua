local currentType = redis.call('HGET', KEYS[1], ARGV[1])
if currentType == false then return 0 end
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. currentType, -1)
redis.call('HDEL', KEYS[1], ARGV[1])
if redis.call('HLEN', KEYS[1]) == 0 then
    redis.call('DEL', KEYS[1])
    redis.call('SREM', KEYS[3], ARGV[2])
end
return 1

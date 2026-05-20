local currentType = redis.call('HGET', KEYS[1], ARGV[1])
if currentType == false then return 0 end
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. currentType, -1)
redis.call('HINCRBY', KEYS[2], ARGV[1] .. ':' .. ARGV[2], 1)
redis.call('HSET', KEYS[1], ARGV[1], ARGV[2])
return 1

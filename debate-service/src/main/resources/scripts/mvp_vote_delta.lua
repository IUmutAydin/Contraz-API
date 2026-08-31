local value = redis.call('HINCRBY', KEYS[1], ARGV[1], tonumber(ARGV[2]))
if value <= 0 then
    redis.call('HDEL', KEYS[1], ARGV[1])
end
redis.call('EXPIRE', KEYS[1], tonumber(ARGV[3]))
return value

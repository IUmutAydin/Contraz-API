package com.founder.debateapp.service.redis;

import java.util.HashMap;
import java.util.Map;

public final class RedisHelper {

    private RedisHelper() {}

    public static Map<String, String> toStringMap(Map<Object, Object> raw) {
        Map<String, String> result = new HashMap<>(raw.size());
        raw.forEach((k, v) -> result.put(k.toString(), v != null ? v.toString() : ""));
        return result;
    }

    public static long toLong(Object val) {
        if (val == null) return 0;
        String s = val.toString();
        if (s.isBlank()) return 0;
        return Long.parseLong(s);
    }

    public static String safeGet(Map<Object, Object> raw, String field) {
        Object val = raw.get(field);
        return val != null ? val.toString() : null;
    }
}

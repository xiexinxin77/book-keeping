package com.sugarjar.module.system;

import com.sugarjar.common.ApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "系统")
@RestController
@RequiredArgsConstructor
public class PingController {

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redis;
    private final Environment env;

    @Operation(summary = "健康检查：后端、MySQL、Redis 是否都正常（不需要登录）")
    @GetMapping("/api/ping")
    public ApiResult<Map<String, Object>> ping() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("app", "SugarJar");
        data.put("profiles", Arrays.asList(env.getActiveProfiles()));
        data.put("serverTime", LocalDateTime.now());
        data.put("mysql", check(() -> {
            String v = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
            Integer tables = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
            return "ok（MySQL " + v + "，" + tables + " 张表）";
        }));
        data.put("redis", check(() -> {
            RedisConnection conn = redis.getRequiredConnectionFactory().getConnection();
            try {
                return "ok（" + conn.ping() + "）";
            } finally {
                conn.close();
            }
        }));
        return ApiResult.ok(data);
    }

    private static String check(CheckedSupplier s) {
        try {
            return s.get();
        } catch (Exception e) {
            return "error: " + e.getClass().getSimpleName() + " " + e.getMessage();
        }
    }

    @FunctionalInterface
    private interface CheckedSupplier {
        String get() throws Exception;
    }
}

package com.sugarjar.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * application-*.yml 中 sugarjar.* 下的业务配置。字段上的初始值就是默认值。
 */
@Data
@ConfigurationProperties(prefix = "sugarjar")
public class SugarJarProperties {

    private Jwt jwt = new Jwt();
    private Sms sms = new Sms();
    private Cors cors = new Cors();
    /** 这些手机号登录后自动成为管理员，可访问 /admin/** 和管理后台 */
    private List<String> adminPhones = new ArrayList<>();

    @Data
    public static class Jwt {
        /** HS256 密钥，至少 32 个字符；生产环境必须通过环境变量 JWT_SECRET 设置 */
        private String secret;
        private Duration accessTtl = Duration.ofHours(2);
        private Duration refreshTtl = Duration.ofDays(30);
    }

    @Data
    public static class Sms {
        /** log = 只把验证码打印到日志（本机开发）；部署时换成真实短信服务商 */
        private String provider = "log";
        private Duration codeTtl = Duration.ofMinutes(5);
        private Duration sendInterval = Duration.ofSeconds(60);
        private int dailyLimit = 10;
        private int maxVerifyAttempts = 5;
    }

    @Data
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }
}

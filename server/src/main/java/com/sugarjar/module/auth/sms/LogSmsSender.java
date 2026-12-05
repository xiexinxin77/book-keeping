package com.sugarjar.module.auth.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 本机开发：不真正发短信，验证码直接打印在后端日志里。 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "sugarjar.sms", name = "provider", havingValue = "log", matchIfMissing = true)
public class LogSmsSender implements SmsSender {

    @Override
    public void sendLoginCode(String phone, String code, long ttlMinutes) {
        log.info("\n========================================\n"
                + "  [开发模式短信] 手机号 {} 的登录验证码：{}\n"
                + "  {} 分钟内有效\n"
                + "========================================", phone, code, ttlMinutes);
    }
}

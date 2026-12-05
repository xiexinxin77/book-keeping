package com.sugarjar.module.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.config.SugarJarProperties;
import com.sugarjar.module.auth.dto.SmsCodeResponse;
import com.sugarjar.module.auth.dto.TokenResponse;
import com.sugarjar.module.auth.sms.SmsSender;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.module.user.dto.UserProfile;
import com.sugarjar.module.user.entity.AppUser;
import com.sugarjar.module.user.mapper.AppUserMapper;
import com.sugarjar.security.JwtService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 手机号 + 验证码登录（没注册过的手机号自动注册）。
 *
 * <p>Redis 键：
 * <ul>
 *   <li>sms:code:{phone}      验证码，默认 5 分钟</li>
 *   <li>sms:interval:{phone}  发送间隔锁，默认 60 秒</li>
 *   <li>sms:daily:{date}:{phone}  当天已发送次数</li>
 *   <li>sms:attempt:{phone}   验证码输错次数，超过上限作废验证码</li>
 *   <li>auth:refresh:{jti}    有效的 refreshToken → userId</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

    private final StringRedisTemplate redis;
    private final SugarJarProperties props;
    private final SmsSender smsSender;
    private final AppUserMapper userMapper;
    private final LedgerService ledgerService;
    private final JwtService jwtService;

    public SmsCodeResponse sendLoginCode(String phone) {
        SugarJarProperties.Sms cfg = props.getSms();
        Boolean locked = redis.opsForValue().setIfAbsent("sms:interval:" + phone, "1", cfg.getSendInterval());
        if (!Boolean.TRUE.equals(locked)) {
            throw new BizException(ErrorCode.SMS_TOO_FREQUENT);
        }
        String dailyKey = "sms:daily:" + LocalDate.now().format(DAY) + ":" + phone;
        Long count = redis.opsForValue().increment(dailyKey);
        if (count != null && count == 1L) {
            redis.expire(dailyKey, Duration.ofDays(1));
        }
        if (count != null && count > cfg.getDailyLimit()) {
            throw new BizException(ErrorCode.SMS_DAILY_LIMIT);
        }

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        redis.opsForValue().set("sms:code:" + phone, code, cfg.getCodeTtl());
        redis.delete("sms:attempt:" + phone);
        smsSender.sendLoginCode(phone, code, cfg.getCodeTtl().toMinutes());
        return new SmsCodeResponse(cfg.getSendInterval().getSeconds());
    }

    @Transactional
    public TokenResponse login(String phone, String code) {
        verifyCode(phone, code);

        AppUser user = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        boolean newUser = user == null;
        if (newUser) {
            user = register(phone);
        }
        if (user.getStatus() != null && user.getStatus() != AppUser.STATUS_ACTIVE) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }

        AppUser patch = new AppUser();
        patch.setId(user.getId());
        patch.setLastLoginAt(LocalDateTime.now());
        // 配置里的管理员手机号自动升级为 ADMIN
        if (props.getAdminPhones().contains(phone) && !AppUser.ROLE_ADMIN.equals(user.getRole())) {
            patch.setRole(AppUser.ROLE_ADMIN);
            user.setRole(AppUser.ROLE_ADMIN);
            log.info("手机号 {} 在 sugarjar.admin-phones 中，已设为管理员", phone);
        }
        userMapper.updateById(patch);
        return issueTokens(user, newUser);
    }

    public TokenResponse refresh(String refreshToken) {
        Claims claims = jwtService.parse(refreshToken, JwtService.TYPE_REFRESH)
                .orElseThrow(() -> new BizException(ErrorCode.TOKEN_INVALID));
        // 一次性使用：删掉旧的再签新的（refreshToken 轮换）
        Boolean existed = redis.delete("auth:refresh:" + claims.getId());
        if (!Boolean.TRUE.equals(existed)) {
            throw new BizException(ErrorCode.TOKEN_INVALID);
        }
        AppUser user = userMapper.selectById(Long.valueOf(claims.getSubject()));
        if (user == null || user.getStatus() != AppUser.STATUS_ACTIVE) {
            throw new BizException(ErrorCode.TOKEN_INVALID);
        }
        return issueTokens(user, false);
    }

    public void logout(String refreshToken) {
        jwtService.parse(refreshToken, JwtService.TYPE_REFRESH)
                .ifPresent(c -> redis.delete("auth:refresh:" + c.getId()));
    }

    private void verifyCode(String phone, String code) {
        String codeKey = "sms:code:" + phone;
        String expected = redis.opsForValue().get(codeKey);
        if (expected == null) {
            throw new BizException(ErrorCode.CODE_EXPIRED);
        }
        if (!expected.equals(code)) {
            String attemptKey = "sms:attempt:" + phone;
            Long attempts = redis.opsForValue().increment(attemptKey);
            redis.expire(attemptKey, props.getSms().getCodeTtl());
            if (attempts != null && attempts >= props.getSms().getMaxVerifyAttempts()) {
                redis.delete(codeKey);
                throw new BizException(ErrorCode.CODE_EXPIRED, "验证码输错次数太多，请重新获取");
            }
            throw new BizException(ErrorCode.CODE_INVALID);
        }
        redis.delete(codeKey);
        redis.delete("sms:attempt:" + phone);
    }

    private AppUser register(String phone) {
        AppUser u = new AppUser();
        u.setPhone(phone);
        u.setNickname("糖罐" + phone.substring(phone.length() - 4));
        u.setRole(AppUser.ROLE_USER);
        u.setLanguage("zh-CN");
        u.setTheme("grape");
        u.setColorMode("system");
        u.setStatus(AppUser.STATUS_ACTIVE);
        userMapper.insert(u);
        ledgerService.createPersonalLedger(u.getId(), "我的账本");
        log.info("新用户注册：id={}，手机号={}", u.getId(), phone);
        return u;
    }

    private TokenResponse issueTokens(AppUser user, boolean newUser) {
        String jti = UUID.randomUUID().toString();
        redis.opsForValue().set("auth:refresh:" + jti, String.valueOf(user.getId()), jwtService.refreshTtl());
        String access = jwtService.createAccessToken(user.getId(), user.getRole());
        String refresh = jwtService.createRefreshToken(user.getId(), jti);
        return new TokenResponse(access, refresh, jwtService.accessTtl().getSeconds(), newUser, UserProfile.of(user));
    }
}

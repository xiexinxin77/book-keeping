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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 手机号认证：支持「手机号 + 密码」注册/登录，以及「手机号 + 验证码」登录。
 *
 * <p>Redis 键：
 * <ul>
 *   <li>sms:code:{phone}      验证码，默认 5 分钟</li>
 *   <li>sms:interval:{phone}  发送间隔锁，默认 60 秒</li>
 *   <li>sms:daily:{date}:{phone}  当天已发送次数</li>
 *   <li>sms:attempt:{phone}   验证码输错次数，超过上限作废验证码</li>
 *   <li>auth:pwd-fail:{phone} 密码连续输错次数，达上限锁定 15 分钟</li>
 *   <li>auth:refresh:{jti}    有效的 refreshToken → userId</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;
    static final int MAX_PASSWORD_FAILURES = 5;
    static final Duration PASSWORD_LOCK_TTL = Duration.ofMinutes(15);

    private final StringRedisTemplate redis;
    private final SugarJarProperties props;
    private final SmsSender smsSender;
    private final AppUserMapper userMapper;
    private final LedgerService ledgerService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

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
            user = register(phone, null);
        }
        return completeLogin(user, newUser);
    }

    @Transactional
    public TokenResponse registerWithPassword(String phone, String password) {
        AppUser existing = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (existing != null) {
            throw new BizException(ErrorCode.PHONE_ALREADY_REGISTERED);
        }
        AppUser user;
        try {
            user = register(phone, passwordEncoder.encode(password));
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.PHONE_ALREADY_REGISTERED);
        }
        return completeLogin(user, true);
    }

    @Transactional
    public TokenResponse loginWithPassword(String phone, String password) {
        String failKey = "auth:pwd-fail:" + phone;
        String failStr = redis.opsForValue().get(failKey);
        if (failStr != null && Long.parseLong(failStr) >= MAX_PASSWORD_FAILURES) {
            throw new BizException(ErrorCode.PASSWORD_LOCKED);
        }

        AppUser user = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getPhone, phone));
        if (user == null || !StringUtils.hasText(user.getPasswordHash())
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            Long attempts = redis.opsForValue().increment(failKey);
            redis.expire(failKey, PASSWORD_LOCK_TTL);
            if (attempts != null && attempts >= MAX_PASSWORD_FAILURES) {
                throw new BizException(ErrorCode.PASSWORD_LOCKED);
            }
            throw new BizException(ErrorCode.PASSWORD_INVALID);
        }

        redis.delete(failKey);
        return completeLogin(user, false);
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

    private TokenResponse completeLogin(AppUser user, boolean newUser) {
        if (user.getStatus() != null && user.getStatus() != AppUser.STATUS_ACTIVE) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }

        AppUser patch = new AppUser();
        patch.setId(user.getId());
        patch.setLastLoginAt(LocalDateTime.now());
        // 配置里的管理员手机号自动升级为 ADMIN
        if (props.getAdminPhones().contains(user.getPhone()) && !AppUser.ROLE_ADMIN.equals(user.getRole())) {
            patch.setRole(AppUser.ROLE_ADMIN);
            user.setRole(AppUser.ROLE_ADMIN);
            log.info("手机号 {} 在 sugarjar.admin-phones 中，已设为管理员", user.getPhone());
        }
        userMapper.updateById(patch);
        return issueTokens(user, newUser);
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

    private AppUser register(String phone, String passwordHash) {
        AppUser u = new AppUser();
        u.setPhone(phone);
        u.setPasswordHash(passwordHash);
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

package com.sugarjar.module.auth;

import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.config.SugarJarProperties;
import com.sugarjar.module.auth.dto.SmsCodeResponse;
import com.sugarjar.module.auth.dto.TokenResponse;
import com.sugarjar.module.auth.sms.SmsSender;
import com.sugarjar.module.ledger.LedgerService;
import com.sugarjar.module.user.entity.AppUser;
import com.sugarjar.module.user.mapper.AppUserMapper;
import com.sugarjar.security.JwtService;
import com.sugarjar.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 账号模块（排期 A1）：验证码过期、错误次数上限、发送间隔、每日上限、刷新令牌轮换与登出失效。 */
class AuthServiceTest {

    private static final String PHONE = "13900001111";
    private static final int MAX_ATTEMPTS = 5;
    private static final int DAILY_LIMIT = 10;

    private StringRedisTemplate redis;
    private ValueOperations<String, String> ops;
    private SmsSender smsSender;
    private AppUserMapper userMapper;
    private LedgerService ledgerService;
    private JwtService jwtService;
    private PasswordEncoder passwordEncoder;
    private AuthService auth;

    @BeforeAll
    static void initMybatis() {
        MybatisPlusTestSupport.initEntities(AppUser.class);
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        smsSender = mock(SmsSender.class);
        userMapper = mock(AppUserMapper.class);
        ledgerService = mock(LedgerService.class);
        SugarJarProperties props = new SugarJarProperties();
        props.getJwt().setSecret("test-secret-test-secret-test-secret-123");
        props.getSms().setDailyLimit(DAILY_LIMIT);
        props.getSms().setMaxVerifyAttempts(MAX_ATTEMPTS);
        jwtService = new JwtService(props);
        passwordEncoder = new BCryptPasswordEncoder(4);
        auth = new AuthService(redis, props, smsSender, userMapper, ledgerService, jwtService, passwordEncoder);
    }

    private static void assertBiz(ErrorCode expected, Executable call) {
        BizException e = assertThrows(BizException.class, call);
        assertThat(e.getErrorCode()).isEqualTo(expected);
    }

    private static AppUser activeUser(long id) {
        AppUser u = new AppUser();
        u.setId(id);
        u.setPhone(PHONE);
        u.setNickname("糖罐1111");
        u.setRole(AppUser.ROLE_USER);
        u.setStatus(AppUser.STATUS_ACTIVE);
        return u;
    }

    // ---------- 发送验证码 ----------

    @Test
    void sendCodeStoresCodeAndResetsAttempts() {
        when(ops.setIfAbsent(eq("sms:interval:" + PHONE), eq("1"), any(Duration.class))).thenReturn(true);
        when(ops.increment(startsWith("sms:daily:"))).thenReturn(1L);

        SmsCodeResponse res = auth.sendLoginCode(PHONE);

        assertThat(res.getResendAfter()).isEqualTo(60);
        verify(ops).set(eq("sms:code:" + PHONE), anyString(), eq(Duration.ofMinutes(5)));
        verify(redis).delete("sms:attempt:" + PHONE);
        verify(smsSender).sendLoginCode(eq(PHONE), anyString(), eq(5L));
    }

    @Test
    void sendCodeWithinIntervalIsRejected() {
        when(ops.setIfAbsent(eq("sms:interval:" + PHONE), eq("1"), any(Duration.class))).thenReturn(false);
        assertBiz(ErrorCode.SMS_TOO_FREQUENT, () -> auth.sendLoginCode(PHONE));
        verify(smsSender, never()).sendLoginCode(anyString(), anyString(), anyLong());
    }

    @Test
    void sendCodeOverDailyLimitIsRejected() {
        when(ops.setIfAbsent(eq("sms:interval:" + PHONE), eq("1"), any(Duration.class))).thenReturn(true);
        when(ops.increment(startsWith("sms:daily:"))).thenReturn((long) DAILY_LIMIT + 1);
        assertBiz(ErrorCode.SMS_DAILY_LIMIT, () -> auth.sendLoginCode(PHONE));
        verify(smsSender, never()).sendLoginCode(anyString(), anyString(), anyLong());
    }

    // ---------- 校验验证码 ----------

    @Test
    void expiredCodeIsRejected() {
        when(ops.get("sms:code:" + PHONE)).thenReturn(null);
        assertBiz(ErrorCode.CODE_EXPIRED, () -> auth.login(PHONE, "123456"));
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    void wrongCodeBelowLimitKeepsCode() {
        when(ops.get("sms:code:" + PHONE)).thenReturn("123456");
        when(ops.increment("sms:attempt:" + PHONE)).thenReturn((long) MAX_ATTEMPTS - 1);

        assertBiz(ErrorCode.CODE_INVALID, () -> auth.login(PHONE, "000000"));
        verify(redis, never()).delete("sms:code:" + PHONE);
    }

    @Test
    void wrongCodeReachingLimitInvalidatesCode() {
        when(ops.get("sms:code:" + PHONE)).thenReturn("123456");
        when(ops.increment("sms:attempt:" + PHONE)).thenReturn((long) MAX_ATTEMPTS);

        assertBiz(ErrorCode.CODE_EXPIRED, () -> auth.login(PHONE, "000000"));
        verify(redis).delete("sms:code:" + PHONE);
    }

    @Test
    void correctCodeLogsInExistingUserAndConsumesCode() {
        when(ops.get("sms:code:" + PHONE)).thenReturn("123456");
        when(userMapper.selectOne(any())).thenReturn(activeUser(7L));

        TokenResponse res = auth.login(PHONE, "123456");

        assertThat(res.isNewUser()).isFalse();
        assertThat(res.getUser().getPhone()).isEqualTo("139****1111");
        assertThat(jwtService.parse(res.getAccessToken(), JwtService.TYPE_ACCESS)).isPresent();
        verify(redis).delete("sms:code:" + PHONE);
        verify(ops).set(startsWith("auth:refresh:"), eq("7"), any(Duration.class));
        verify(ledgerService, never()).createPersonalLedger(anyLong(), anyString());
    }

    @Test
    void disabledAccountCannotLogIn() {
        when(ops.get("sms:code:" + PHONE)).thenReturn("123456");
        AppUser u = activeUser(7L);
        u.setStatus(0);
        when(userMapper.selectOne(any())).thenReturn(u);
        assertBiz(ErrorCode.ACCOUNT_DISABLED, () -> auth.login(PHONE, "123456"));
    }

    // ---------- 刷新令牌轮换、登出 ----------

    @Test
    void refreshRotatesTokenAndOldOneCannotBeReused() {
        String oldRefresh = jwtService.createRefreshToken(7L, "jti-old");
        when(redis.delete("auth:refresh:jti-old")).thenReturn(true, false);
        when(userMapper.selectById(7L)).thenReturn(activeUser(7L));

        TokenResponse res = auth.refresh(oldRefresh);

        assertThat(res.getRefreshToken()).isNotEqualTo(oldRefresh);
        String newJti = jwtService.parse(res.getRefreshToken(), JwtService.TYPE_REFRESH).orElseThrow(IllegalStateException::new).getId();
        assertThat(newJti).isNotEqualTo("jti-old");
        verify(ops).set(eq("auth:refresh:" + newJti), eq("7"), any(Duration.class));

        // 同一个旧 refreshToken 再用一次：Redis 里已经没有了
        assertBiz(ErrorCode.TOKEN_INVALID, () -> auth.refresh(oldRefresh));
    }

    @Test
    void accessTokenCannotBeUsedToRefresh() {
        String access = jwtService.createAccessToken(7L, "USER");
        assertBiz(ErrorCode.TOKEN_INVALID, () -> auth.refresh(access));
        verify(redis, never()).delete(anyString());
    }

    @Test
    void refreshForDisabledUserIsRejected() {
        String refresh = jwtService.createRefreshToken(7L, "jti-1");
        when(redis.delete("auth:refresh:jti-1")).thenReturn(true);
        AppUser u = activeUser(7L);
        u.setStatus(0);
        when(userMapper.selectById(7L)).thenReturn(u);
        assertBiz(ErrorCode.TOKEN_INVALID, () -> auth.refresh(refresh));
    }

    @Test
    void logoutRevokesRefreshToken() {
        String refresh = jwtService.createRefreshToken(7L, "jti-logout");
        auth.logout(refresh);
        verify(redis).delete("auth:refresh:jti-logout");

        // 登出后再拿这个 refreshToken 刷新会失败
        when(redis.delete("auth:refresh:jti-logout")).thenReturn(false);
        assertBiz(ErrorCode.TOKEN_INVALID, () -> auth.refresh(refresh));
    }

    // ---------- 手机号 + 密码注册与登录 ----------

    @Test
    void registerWithPasswordCreatesUserAndLedger() {
        when(userMapper.selectOne(any())).thenReturn(null);
        when(userMapper.insert(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId(9L);
            return 1;
        });

        TokenResponse res = auth.registerWithPassword(PHONE, "secret123");

        assertThat(res.isNewUser()).isTrue();
        assertThat(res.getUser().getId()).isEqualTo(9L);
        verify(ledgerService).createPersonalLedger(9L, "我的账本");
        verify(ops).set(startsWith("auth:refresh:"), eq("9"), any(Duration.class));
    }

    @Test
    void registerWithExistingPhoneIsRejected() {
        when(userMapper.selectOne(any())).thenReturn(activeUser(7L));
        assertBiz(ErrorCode.PHONE_ALREADY_REGISTERED, () -> auth.registerWithPassword(PHONE, "secret123"));
        verify(userMapper, never()).insert(any(AppUser.class));
    }

    @Test
    void loginWithPasswordSucceedsAndClearsFailCounter() {
        AppUser u = activeUser(7L);
        u.setPasswordHash(passwordEncoder.encode("secret123"));
        when(ops.get("auth:pwd-fail:" + PHONE)).thenReturn(null);
        when(userMapper.selectOne(any())).thenReturn(u);

        TokenResponse res = auth.loginWithPassword(PHONE, "secret123");

        assertThat(res.isNewUser()).isFalse();
        assertThat(jwtService.parse(res.getAccessToken(), JwtService.TYPE_ACCESS)).isPresent();
        verify(redis).delete("auth:pwd-fail:" + PHONE);
    }

    @Test
    void loginWithWrongPasswordIncrementsCounterAndRejects() {
        AppUser u = activeUser(7L);
        u.setPasswordHash(passwordEncoder.encode("secret123"));
        when(ops.get("auth:pwd-fail:" + PHONE)).thenReturn(null);
        when(userMapper.selectOne(any())).thenReturn(u);
        when(ops.increment("auth:pwd-fail:" + PHONE)).thenReturn(1L);

        assertBiz(ErrorCode.PASSWORD_INVALID, () -> auth.loginWithPassword(PHONE, "wrong999"));
        verify(redis).expire("auth:pwd-fail:" + PHONE, AuthService.PASSWORD_LOCK_TTL);
    }

    @Test
    void loginWithPasswordLocksAtMaxFailures() {
        when(ops.get("auth:pwd-fail:" + PHONE)).thenReturn(String.valueOf(AuthService.MAX_PASSWORD_FAILURES));

        assertBiz(ErrorCode.PASSWORD_LOCKED, () -> auth.loginWithPassword(PHONE, "secret123"));
        verify(userMapper, never()).selectOne(any());
    }

    @Test
    void loginWithPasswordRejectsDisabledAccount() {
        AppUser u = activeUser(7L);
        u.setStatus(0);
        u.setPasswordHash(passwordEncoder.encode("secret123"));
        when(ops.get("auth:pwd-fail:" + PHONE)).thenReturn(null);
        when(userMapper.selectOne(any())).thenReturn(u);

        assertBiz(ErrorCode.ACCOUNT_DISABLED, () -> auth.loginWithPassword(PHONE, "secret123"));
    }
}

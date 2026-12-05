package com.sugarjar.module.auth;

import com.sugarjar.common.ApiResult;
import com.sugarjar.module.auth.dto.LoginRequest;
import com.sugarjar.module.auth.dto.PasswordAuthRequest;
import com.sugarjar.module.auth.dto.RefreshRequest;
import com.sugarjar.module.auth.dto.SmsCodeRequest;
import com.sugarjar.module.auth.dto.SmsCodeResponse;
import com.sugarjar.module.auth.dto.TokenResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "登录")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "获取登录验证码", description = "本机开发时验证码打印在后端日志里")
    @PostMapping("/sms-code")
    public ApiResult<SmsCodeResponse> smsCode(@Valid @RequestBody SmsCodeRequest req) {
        return ApiResult.ok(authService.sendLoginCode(req.getPhone()));
    }

    @Operation(summary = "手机号 + 验证码登录", description = "没注册过的手机号自动注册，并创建个人账本")
    @PostMapping("/login")
    public ApiResult<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResult.ok(authService.login(req.getPhone(), req.getCode()));
    }

    @Operation(summary = "手机号 + 密码注册", description = "创建新账号并自动创建个人账本，返回登录令牌")
    @PostMapping("/register")
    public ApiResult<TokenResponse> register(@Valid @RequestBody PasswordAuthRequest req) {
        return ApiResult.ok(authService.registerWithPassword(req.getPhone(), req.getPassword()));
    }

    @Operation(summary = "手机号 + 密码登录")
    @PostMapping("/login-password")
    public ApiResult<TokenResponse> loginWithPassword(@Valid @RequestBody PasswordAuthRequest req) {
        return ApiResult.ok(authService.loginWithPassword(req.getPhone(), req.getPassword()));
    }

    @Operation(summary = "用 refreshToken 换新的令牌")
    @PostMapping("/refresh")
    public ApiResult<TokenResponse> refresh(@Valid @RequestBody RefreshRequest req) {
        return ApiResult.ok(authService.refresh(req.getRefreshToken()));
    }

    @Operation(summary = "退出登录（作废 refreshToken）")
    @PostMapping("/logout")
    public ApiResult<Void> logout(@Valid @RequestBody RefreshRequest req) {
        authService.logout(req.getRefreshToken());
        return ApiResult.ok();
    }
}

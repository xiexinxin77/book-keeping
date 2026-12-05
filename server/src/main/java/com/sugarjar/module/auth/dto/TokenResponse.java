package com.sugarjar.module.auth.dto;

import com.sugarjar.module.user.dto.UserProfile;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class TokenResponse {

    private String accessToken;
    private String refreshToken;
    /** accessToken 剩余有效秒数 */
    private long expiresIn;
    /** 是否本次登录新注册（前端可据此引导设置昵称） */
    private boolean newUser;
    private UserProfile user;
}

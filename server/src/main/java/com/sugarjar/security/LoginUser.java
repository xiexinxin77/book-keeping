package com.sugarjar.security;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 当前登录用户（从 accessToken 解析出来，不查库）。 */
@Getter
@AllArgsConstructor
public class LoginUser {

    private final Long userId;
    private final String role;

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}

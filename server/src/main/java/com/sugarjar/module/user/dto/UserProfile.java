package com.sugarjar.module.user.dto;

import com.sugarjar.module.user.entity.AppUser;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserProfile {

    private Long id;
    /** 脱敏后的手机号，如 138****8000 */
    private String phone;
    private String nickname;
    private String avatarUrl;
    private String role;
    private String language;
    private String theme;
    private String colorMode;

    public static UserProfile of(AppUser u) {
        return new UserProfile(u.getId(), maskPhone(u.getPhone()), u.getNickname(), u.getAvatarUrl(),
                u.getRole(), u.getLanguage(), u.getTheme(), u.getColorMode());
    }

    /** 138****8000 */
    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}

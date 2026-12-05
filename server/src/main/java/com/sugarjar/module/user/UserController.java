package com.sugarjar.module.user;

import com.sugarjar.common.ApiResult;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.user.dto.UpdateProfileRequest;
import com.sugarjar.module.user.dto.UserProfile;
import com.sugarjar.module.user.entity.AppUser;
import com.sugarjar.module.user.mapper.AppUserMapper;
import com.sugarjar.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final AppUserMapper userMapper;

    @Operation(summary = "我的资料")
    @GetMapping("/me")
    public ApiResult<UserProfile> me() {
        return ApiResult.ok(UserProfile.of(load()));
    }

    @Operation(summary = "修改昵称、语言、主题、深浅色偏好")
    @PutMapping("/me")
    public ApiResult<UserProfile> update(@Valid @RequestBody UpdateProfileRequest req) {
        AppUser user = load();
        AppUser patch = new AppUser();
        patch.setId(user.getId());
        patch.setNickname(req.getNickname());
        patch.setLanguage(req.getLanguage());
        patch.setTheme(req.getTheme());
        patch.setColorMode(req.getColorMode());
        userMapper.updateById(patch);
        return ApiResult.ok(UserProfile.of(load()));
    }

    private AppUser load() {
        AppUser user = userMapper.selectById(SecurityUtils.currentUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }
}

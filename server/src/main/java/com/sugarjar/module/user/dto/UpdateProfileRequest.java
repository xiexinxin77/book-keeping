package com.sugarjar.module.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** 只更新非空字段 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {

    @Size(min = 1, max = 20, message = "昵称 1-20 个字")
    private String nickname;

    @Pattern(regexp = "zh-CN|en-US", message = "语言只支持 zh-CN、en-US")
    private String language;

    @Pattern(regexp = "[a-z][a-z0-9-]{1,29}", message = "主题名格式不对")
    private String theme;

    @Pattern(regexp = "light|dark|system", message = "颜色模式只支持 light、dark、system")
    private String colorMode;
}

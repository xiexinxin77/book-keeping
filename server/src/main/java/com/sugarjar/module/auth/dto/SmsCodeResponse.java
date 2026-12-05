package com.sugarjar.module.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SmsCodeResponse {

    /** 多少秒后可以再次获取 */
    private long resendAfter;
}

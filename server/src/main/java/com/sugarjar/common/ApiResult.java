package com.sugarjar.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一返回体：code = 0 表示成功，其余见 {@link ErrorCode}。
 */
@Getter
@AllArgsConstructor
public class ApiResult<T> {

    private final int code;
    private final String message;
    private final T data;

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    public static ApiResult<Void> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> fail(ErrorCode errorCode) {
        return new ApiResult<>(errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> ApiResult<T> fail(ErrorCode errorCode, String message) {
        return new ApiResult<>(errorCode.getCode(), message, null);
    }
}

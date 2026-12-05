package com.sugarjar.common;

import lombok.Getter;

/** 业务异常：抛出后由 {@link GlobalExceptionHandler} 转成统一返回体。 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}

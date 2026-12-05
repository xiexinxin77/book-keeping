package com.sugarjar.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 错误码。前端按 code 显示多语言提示，message 只作兜底和日志用。
 * 通用错误沿用 HTTP 状态码；业务错误从 1000 开始，按模块分段：
 * 1000-1099 账号，1100-1199 账本，1200-1299 记账，1300-1399 截图识别。
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, "ok", HttpStatus.OK),

    BAD_REQUEST(400, "请求参数有误", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(401, "请先登录", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(403, "没有权限", HttpStatus.FORBIDDEN),
    NOT_FOUND(404, "资源不存在", HttpStatus.NOT_FOUND),
    METHOD_NOT_ALLOWED(405, "请求方式不支持", HttpStatus.METHOD_NOT_ALLOWED),
    INTERNAL_ERROR(500, "服务器开小差了，请稍后再试", HttpStatus.INTERNAL_SERVER_ERROR),

    SMS_TOO_FREQUENT(1001, "验证码发送太频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS),
    SMS_DAILY_LIMIT(1002, "今天获取验证码次数太多了，明天再试吧", HttpStatus.TOO_MANY_REQUESTS),
    CODE_INVALID(1003, "验证码不正确", HttpStatus.BAD_REQUEST),
    CODE_EXPIRED(1004, "验证码已过期，请重新获取", HttpStatus.BAD_REQUEST),
    TOKEN_INVALID(1005, "登录已过期，请重新登录", HttpStatus.UNAUTHORIZED),
    ACCOUNT_DISABLED(1006, "账号已停用", HttpStatus.FORBIDDEN),
    PHONE_ALREADY_REGISTERED(1007, "这个手机号已经注册过了，请直接登录", HttpStatus.CONFLICT),
    PASSWORD_INVALID(1008, "手机号或密码不正确", HttpStatus.BAD_REQUEST),
    PASSWORD_LOCKED(1009, "密码输错次数太多，请 15 分钟后再试", HttpStatus.TOO_MANY_REQUESTS),

    LEDGER_NOT_FOUND(1101, "账本不存在", HttpStatus.NOT_FOUND),
    NOT_LEDGER_MEMBER(1102, "你不是这个账本的成员", HttpStatus.FORBIDDEN),
    LEDGER_READONLY(1103, "这个账本已归档，只能查看", HttpStatus.FORBIDDEN),

    CATEGORY_NOT_FOUND(1201, "分类不存在", HttpStatus.NOT_FOUND),
    CATEGORY_NAME_DUPLICATE(1202, "已经有同名分类了", HttpStatus.CONFLICT),
    CATEGORY_LEVEL_EXCEEDED(1203, "分类最多两级", HttpStatus.BAD_REQUEST),
    CATEGORY_SYSTEM_READONLY(1204, "默认分类不能改名或删除，可以隐藏", HttpStatus.BAD_REQUEST),
    CATEGORY_IN_USE(1205, "这个分类下已经有账目，只能隐藏", HttpStatus.CONFLICT),
    CATEGORY_HAS_CHILDREN(1206, "请先删除这个分类下的子分类", HttpStatus.CONFLICT),
    CATEGORY_SORT_MISMATCH(1207, "排序列表和当前分类对不上，请刷新后再试", HttpStatus.CONFLICT),

    TXN_NOT_FOUND(1221, "这笔账不存在或已删除", HttpStatus.NOT_FOUND),
    TXN_CATEGORY_INVALID(1222, "分类不可用，请重新选择", HttpStatus.BAD_REQUEST),
    TXN_CLIENT_ID_USED(1223, "这笔账已经提交过了，请刷新", HttpStatus.CONFLICT),
    TXN_CONCURRENT_MODIFIED(1224, "这笔账刚被修改过，请刷新后再试", HttpStatus.CONFLICT);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}

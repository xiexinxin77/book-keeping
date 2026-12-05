package com.sugarjar.module.auth.sms;

/**
 * 短信发送接口。本机开发用 {@link LogSmsSender}（验证码打印到日志）；
 * 部署时（排期 4.2）新增一个实现接入真实短信服务商，并把 sugarjar.sms.provider 改成对应名称。
 */
public interface SmsSender {

    void sendLoginCode(String phone, String code, long ttlMinutes);
}

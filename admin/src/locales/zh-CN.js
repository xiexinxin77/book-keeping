// 管理后台的文案（先只做中文）。用户端的文案在 web/src/locales/，两边各管各的
export default {
  common: { logout: '退出登录' },
  login: {
    phone: '手机号',
    phonePlaceholder: '请输入 11 位手机号',
    code: '验证码',
    codePlaceholder: '6 位验证码',
    getCode: '获取验证码',
    resendIn: '{s} 秒后重发',
    submit: '登录',
    devHint: '本机开发模式：验证码打印在后端控制台日志里',
    phoneInvalid: '手机号格式不正确',
    codeSent: '验证码已发送',
  },
  errors: { network: '网络连接失败，请检查后端是否已启动' },
  admin: {
    title: '糖罐记账 · 管理后台',
    overview: '概览',
    modelConfig: '模型配置',
    userCount: '用户数',
    ledgerCount: '账本数',
    primaryModel: '主识别模型',
    fallbackModel: '备用识别模型',
    notAdmin: '这个账号不是管理员。请把你的手机号加到 server/src/main/resources/application-dev.yml 的 sugarjar.admin-phones 里，重启后端后重新登录。',
    modelConfigTodo: '模型配置的增改、测试连接、主备切换在 V1.0（排期 4.4）实现，现在先在 application-dev.yml 里配置。',
  },
}

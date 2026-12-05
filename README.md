# 糖罐记账 SugarJar

情侣共同记账：两个人一起记、谁付的怎么分、谁欠谁一键结清；截图导入账单；中英文与换肤。

- 需求文档（PRD）：https://claude.ai/artifact/NcuNn7E1ZVa7HacsXhVUDy
- 原型（葡萄汽水风格）：https://claude.ai/artifact/QEB35jsArrSrhTTtZk6B7g
- 开发排期：[docs/开发排期.md](docs/开发排期.md)
- **第一次运行请看：[docs/本地开发指南.md](docs/本地开发指南.md)**

## 目录结构

```
book-keeping/
├── server/            后端：Java 8 + Spring Boot 2.7 + MyBatis-Plus + MySQL + Redis + Spring Security/JWT
├── web/               用户端 Web：Vue 3 + Vite + JavaScript + Naive UI + Pinia + vue-i18n + ECharts + Less
│   └── src/           api/（接口定义 client.js、JSDoc 类型 types.js）、locales/（中英文文案）、
│                      theme/（皮肤登记、Naive UI 主题 naive.js）、styles/tokens.less（设计变量）、utils/（金额换算、记账键盘算式）
├── admin/             管理后台：Vue 3 + Element Plus（JavaScript），只有自己用到的几个接口和中文文案
├── deploy/sql/        初始化脚本：01 建库建账号、02 建表、03 初始数据、04 起为升级脚本（手动执行）
└── docs/              排期、数据库设计、设计变量、本地开发指南
```

## 本机端口

| 服务 | 地址 |
|---|---|
| 后端接口 | http://localhost:8080 |
| 接口文档 | http://localhost:8080/swagger-ui.html |
| 用户端 Web | http://localhost:5173 |
| 管理后台 | http://localhost:5174 |
| MySQL（自行安装） | localhost:3306（库 `sugarjar`，用户 / 密码 `sugarjar` / `sugarjar`） |
| Redis（自行安装） | localhost:6379 |

## 常用命令

```bash
cat deploy/sql/0*.sql | mysql -uroot                # 第一次：建库、建表、初始数据
cd server && ./mvnw spring-boot:run                 # 启动后端（验证码打印在这个窗口）
npm run install:all                                 # 安装根目录、web、admin 的依赖（在根目录）
npm run dev:web                                     # 用户端
npm run dev:admin                                   # 管理后台
npm run test:web                                    # 前端单元测试（记账键盘算式）
```

## 约定

- 金额一律以「分」为单位的整数存储和传输，显示时再转成元。
- 数据库由 `deploy/sql/` 下的脚本手动初始化，后端启动时不会自动建表或改表。以后改表时新增按顺序编号的脚本（如 `04-xxx.sql`），同时更新 `02-schema.sql` 保持它是最新的完整建表语句。表名小写下划线、单数，按模块加前缀：`sys_` 系统与后台、`bk_` 账本与记账、`cp_` 情侣专属、`ai_` AI 相关（见 [数据库设计](docs/数据库设计.md)）。
- 组件里的颜色、圆角、字号只用 `--sj-*` CSS 变量（定义在 `web/src/styles/tokens.less`），不写死。用户端通用组件用 Naive UI（按需引入），主题由 `web/src/theme/naive.js` 从这些变量生成，用法见 [设计变量](docs/设计变量.md)。
- 用户端文案放进 `web/src/locales/`，中英文两份同时加；管理后台的文案在 `admin/src/locales/zh-CN.js`。
- web 和 admin 是两个独立的 npm 项目（各有 `package.json` 和 `package-lock.json`），不再共用代码；根目录只放便捷脚本和 prettier。
- 接口统一返回 `{ code, message, data }`，`code = 0` 为成功；错误码见 `server/.../common/ErrorCode.java`。
- 前端只用 JavaScript（不用 TypeScript）；需要提示时用 JSDoc 注释。
- 密钥（JWT、大模型 API Key、短信）不进代码仓库，用环境变量传入。

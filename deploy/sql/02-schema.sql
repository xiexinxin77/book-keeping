-- 第 2 步：建表（12 张表）
-- 用法：mysql -uroot sugarjar < deploy/sql/02-schema.sql
-- 注意：表已存在时会报错，不会覆盖数据。要重建请先 DROP DATABASE sugarjar 再从第 1 步开始。

USE sugarjar;
SET NAMES utf8mb4;

-- SugarJar 首批建表（排期 0.4，依据 PRD 6.6）
-- 约定：
--   * 金额一律用 BIGINT 存「分」，避免浮点误差（分摊、结算必须精确）
--   * 时间用 DATETIME，按 Asia/Shanghai 存
--   * 枚举用 VARCHAR 存英文大写常量，Java 里有对应常量
--   * 需要「删除后还能找回 / 留痕」的表带 deleted 逻辑删除字段
--   * 个人 / 情侣 / 家庭账本共用同一套表，以 ledger_id 隔离数据
--   * 表名按模块加前缀（2026-12-05 起，旧库执行 05-rename-tables.sql 改名）：
--       sys_ 系统与后台    sys_user / sys_change_log / sys_ai_model_config
--       bk_  账本与记账    bk_ledger / bk_ledger_member / bk_invitation / bk_category / bk_transaction / bk_transaction_share / bk_budget
--       cp_  情侣专属      cp_settlement（以后的 cp_anniversary / cp_saving_goal / cp_saving_deposit）
--       ai_  AI 相关       ai_import_record
--   * 纪念日、存钱目标（cp_anniversary / cp_saving_goal / cp_saving_deposit）留到 V1.1 再建

-- 1. 用户
CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    phone         VARCHAR(20)  NOT NULL COMMENT '手机号（登录账号）',
    password_hash VARCHAR(100) NULL COMMENT 'BCrypt 密码哈希（06 脚本新增）',
    apple_sub     VARCHAR(100) NULL COMMENT 'Sign in with Apple 标识（预留）',
    nickname      VARCHAR(50)  NOT NULL,
    avatar_url    VARCHAR(500) NULL,
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    language      VARCHAR(10)  NOT NULL DEFAULT 'zh-CN' COMMENT 'zh-CN / en-US',
    theme         VARCHAR(30)  NOT NULL DEFAULT 'grape' COMMENT '皮肤：grape 葡萄汽水 …',
    color_mode    VARCHAR(10)  NOT NULL DEFAULT 'system' COMMENT 'light / dark / system',
    current_ledger_id BIGINT   NULL COMMENT '上次使用的账本（04 脚本新增）',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用',
    last_login_at DATETIME     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted       TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_phone (phone),
    UNIQUE KEY uk_user_apple (apple_sub)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户';

-- 2. 账本
CREATE TABLE bk_ledger (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    name               VARCHAR(50)  NOT NULL,
    type               VARCHAR(10)  NOT NULL COMMENT 'PERSONAL 个人 / COUPLE 情侣 / FAMILY 家庭（V2）',
    owner_id           BIGINT       NOT NULL COMMENT '创建人',
    avatar_url         VARCHAR(500) NULL,
    currency           CHAR(3)      NOT NULL DEFAULT 'CNY',
    settlement_enabled BOOLEAN      NOT NULL DEFAULT 0 COMMENT '是否计算谁欠谁（情侣账本默认开）',
    default_split_mode VARCHAR(10)  NULL COMMENT '默认分摊方式：TREAT / AA / RATIO',
    status             VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED（解绑后只读保留）',
    archived_at        DATETIME     NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted            TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_ledger_owner (owner_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '账本';

-- 3. 账本成员（情侣账本两人都是 ADMIN，权限对等；一人只能有一个 ACTIVE 的情侣账本，由业务层保证）
CREATE TABLE bk_ledger_member (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    ledger_id           BIGINT      NOT NULL,
    user_id             BIGINT      NOT NULL,
    role                VARCHAR(10) NOT NULL COMMENT 'OWNER / ADMIN / MEMBER / VIEWER',
    nickname            VARCHAR(50) NULL COMMENT '在这个账本里的称呼，如「宝」',
    default_share_ratio INT         NOT NULL DEFAULT 50 COMMENT '按比例分摊时的默认份额（%）',
    status              VARCHAR(10) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / LEFT',
    joined_at           DATETIME    NOT NULL,
    left_at             DATETIME    NULL,
    created_at          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_ledger_user (ledger_id, user_id),
    KEY idx_member_user (user_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '账本成员';

-- 4. 邀请（邀请码 / 链接 / 二维码都用同一个 code）
CREATE TABLE bk_invitation (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    ledger_id   BIGINT      NOT NULL,
    code        VARCHAR(16) NOT NULL,
    inviter_id  BIGINT      NOT NULL,
    expires_at  DATETIME    NOT NULL,
    max_uses    INT         NOT NULL DEFAULT 1,
    used_count  INT         NOT NULL DEFAULT 0,
    status      VARCHAR(10) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / USED / REVOKED / EXPIRED',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_invitation_code (code),
    KEY idx_invitation_ledger (ledger_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '账本邀请';

-- 5. 分类（ledger_id 为空 = 系统模板；新建账本时复制一份）
CREATE TABLE bk_category (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    ledger_id  BIGINT      NULL,
    parent_id  BIGINT      NULL COMMENT '为空表示一级分类',
    type       VARCHAR(10) NOT NULL COMMENT 'EXPENSE / INCOME',
    code       VARCHAR(40) NULL COMMENT '系统分类编码，用于多语言和皮肤换图标',
    name_zh    VARCHAR(30) NOT NULL,
    name_en    VARCHAR(40) NOT NULL,
    icon       VARCHAR(40) NOT NULL COMMENT '图标（MVP 用 emoji，皮肤包可按 code 替换）',
    color      VARCHAR(9)  NOT NULL COMMENT '#RRGGBB',
    sort_order INT         NOT NULL DEFAULT 0,
    hidden     BOOLEAN     NOT NULL DEFAULT 0,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted    TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_category_ledger (ledger_id, type, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '收支分类';

-- 6. 账目
CREATE TABLE bk_transaction (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    ledger_id        BIGINT       NOT NULL,
    client_id        VARCHAR(64)  NOT NULL COMMENT '客户端生成的唯一 ID，离线补传防重复',
    type             VARCHAR(10)  NOT NULL COMMENT 'EXPENSE / INCOME',
    amount           BIGINT       NOT NULL COMMENT '金额（分），恒为正数',
    category_id      BIGINT       NOT NULL,
    occurred_at      DATETIME     NOT NULL COMMENT '发生时间',
    note             VARCHAR(500) NULL,
    merchant         VARCHAR(100) NULL COMMENT '商户（截图导入、自动分类用）',
    recorder_id      BIGINT       NOT NULL COMMENT '记账人（用户 id）',
    payer_id         BIGINT       NOT NULL COMMENT '付款人（用户 id）；个人账本 = 记账人',
    split_mode       VARCHAR(10)  NOT NULL DEFAULT 'NONE' COMMENT 'NONE 不分摊 / TREAT 付款人请客 / AA / RATIO 按比例',
    account_id       BIGINT       NULL COMMENT '资金账户（V1.1 多账户）',
    source           VARCHAR(12)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL / SCREENSHOT / VOICE / AI / FILE',
    import_record_id BIGINT       NULL,
    version          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted          TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_txn_client (ledger_id, client_id),
    KEY idx_txn_ledger_time (ledger_id, occurred_at),
    KEY idx_txn_ledger_category (ledger_id, category_id),
    KEY idx_txn_payer (ledger_id, payer_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '收支账目';

-- 7. 分摊明细（「为谁花的、各担多少」；余额 = Σ 付款 − Σ 应担，实时汇总，不单独累加）
CREATE TABLE bk_transaction_share (
    id             BIGINT   NOT NULL AUTO_INCREMENT,
    transaction_id BIGINT   NOT NULL,
    ledger_id      BIGINT   NOT NULL,
    user_id        BIGINT   NOT NULL,
    share_amount   BIGINT   NOT NULL COMMENT '应担金额（分）；各成员之和 = 账目金额',
    share_ratio    INT      NULL COMMENT '按比例时的比例（万分比，5000 = 50%）',
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_share_txn_user (transaction_id, user_id),
    KEY idx_share_ledger_user (ledger_id, user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '账目分摊';

-- 8. 结算（一键结清）
CREATE TABLE cp_settlement (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    ledger_id    BIGINT       NOT NULL,
    from_user_id BIGINT       NOT NULL COMMENT '还钱的一方',
    to_user_id   BIGINT       NOT NULL COMMENT '收钱的一方',
    amount       BIGINT       NOT NULL COMMENT '分',
    status       VARCHAR(10)  NOT NULL DEFAULT 'SETTLED' COMMENT 'SETTLED / CANCELLED',
    period_start DATE         NULL COMMENT '按月合并结算时的区间（V1.1）',
    period_end   DATE         NULL,
    note         VARCHAR(200) NULL,
    created_by   BIGINT       NOT NULL,
    settled_at   DATETIME     NOT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_settlement_ledger (ledger_id, settled_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '结算记录';

-- 9. 预算（category_id 为空 = 总预算）
CREATE TABLE bk_budget (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    ledger_id   BIGINT      NOT NULL,
    category_id BIGINT      NULL,
    period_type VARCHAR(10) NOT NULL DEFAULT 'MONTH' COMMENT 'MONTH / YEAR',
    amount      BIGINT      NOT NULL COMMENT '分',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_budget_ledger (ledger_id, period_type)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '预算';

-- 10. 截图导入记录（截图识别后即删除，只保留识别结果）
CREATE TABLE ai_import_record (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    ledger_id    BIGINT       NOT NULL,
    user_id      BIGINT       NOT NULL,
    source_app   VARCHAR(10)  NULL COMMENT 'WECHAT / ALIPAY / BANK / OTHER',
    image_path   VARCHAR(500) NULL COMMENT '临时存储路径，识别完成后清空',
    provider     VARCHAR(30)  NULL,
    model        VARCHAR(60)  NULL,
    raw_result   JSON         NULL COMMENT '模型返回的结构化结果',
    item_count   INT          NOT NULL DEFAULT 0,
    status       VARCHAR(12)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / RECOGNIZED / CONFIRMED / FAILED',
    fail_reason  VARCHAR(500) NULL,
    cost_ms      INT          NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_import_ledger (ledger_id, created_at),
    KEY idx_import_user_day (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '截图导入记录';

-- 11. 修改记录（改 / 删对方记的账时留痕并通知对方）
CREATE TABLE sys_change_log (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    ledger_id      BIGINT      NOT NULL,
    entity_type    VARCHAR(20) NOT NULL COMMENT 'TRANSACTION / SETTLEMENT / BUDGET …',
    entity_id      BIGINT      NOT NULL,
    action         VARCHAR(10) NOT NULL COMMENT 'CREATE / UPDATE / DELETE',
    operator_id    BIGINT      NOT NULL,
    before_data    JSON        NULL,
    after_data     JSON        NULL,
    notify_user_id BIGINT      NULL COMMENT '需要通知的人（原记账人）',
    read_at        DATETIME    NULL,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_changelog_entity (entity_type, entity_id),
    KEY idx_changelog_notify (notify_user_id, read_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '修改记录 / 站内通知';

-- 12. 大模型配置（MVP 先用 yml，V1.0 管理后台迁到这张表并热更新）
CREATE TABLE sys_ai_model_config (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    name              VARCHAR(50)   NOT NULL COMMENT '显示名称',
    purpose           VARCHAR(20)   NOT NULL DEFAULT 'RECOGNITION' COMMENT 'RECOGNITION 截图识别 / CHAT 助手 …',
    provider          VARCHAR(30)   NOT NULL,
    base_url          VARCHAR(300)  NOT NULL,
    model             VARCHAR(100)  NOT NULL,
    api_key_encrypted VARCHAR(1000) NULL COMMENT '加密后的密钥，不下发前端',
    prompt            TEXT          NULL,
    timeout_ms        INT           NOT NULL DEFAULT 30000,
    priority          INT           NOT NULL DEFAULT 0 COMMENT '0 主模型，数字越大越靠后（备用）',
    enabled           BOOLEAN       NOT NULL DEFAULT 1,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_aimodel_purpose (purpose, enabled, priority)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '大模型配置';

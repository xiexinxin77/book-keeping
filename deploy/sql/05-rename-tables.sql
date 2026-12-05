-- 第 5 步（2026-12-05 新增）：表名按模块加前缀，数据保留
-- 用法：mysql -uroot sugarjar < deploy/sql/05-rename-tables.sql
-- 只改表名，不动数据、字段和索引。已经改过名的表会跳过，重复执行不会报错；
-- 新库按新版 02-schema.sql 建表时已经是新表名，执行它什么也不做。
--
--   sys_ 系统与后台    app_user → sys_user，change_log → sys_change_log，ai_model_config → sys_ai_model_config
--   bk_  账本与记账    ledger、ledger_member、invitation、category、transaction_share、budget 加 bk_，
--                      transaction_record → bk_transaction
--   cp_  情侣专属      settlement → cp_settlement
--   ai_  AI 相关       import_record → ai_import_record
--
-- 注意：先停掉后端再执行，执行完再用新版代码启动（旧代码找不到旧表名会报错）。

USE sugarjar;
SET NAMES utf8mb4;

-- 只挑出「旧表在、新表不在」的，拼成一条 RENAME TABLE（MySQL 8 里多表改名是原子操作，要么全改、要么全不改）
SET @pairs := (
    SELECT GROUP_CONCAT(CONCAT('`', m.old_name, '` TO `', m.new_name, '`') ORDER BY m.seq SEPARATOR ', ')
    FROM (
        SELECT  1 AS seq, 'app_user'           AS old_name, 'sys_user'             AS new_name UNION ALL
        SELECT  2, 'change_log',         'sys_change_log'       UNION ALL
        SELECT  3, 'ai_model_config',    'sys_ai_model_config'  UNION ALL
        SELECT  4, 'ledger',             'bk_ledger'            UNION ALL
        SELECT  5, 'ledger_member',      'bk_ledger_member'     UNION ALL
        SELECT  6, 'invitation',         'bk_invitation'        UNION ALL
        SELECT  7, 'category',           'bk_category'          UNION ALL
        SELECT  8, 'transaction_record', 'bk_transaction'       UNION ALL
        SELECT  9, 'transaction_share',  'bk_transaction_share' UNION ALL
        SELECT 10, 'budget',             'bk_budget'            UNION ALL
        SELECT 11, 'settlement',         'cp_settlement'        UNION ALL
        SELECT 12, 'import_record',      'ai_import_record'
    ) m
    WHERE EXISTS (SELECT 1 FROM information_schema.TABLES t
                  WHERE t.TABLE_SCHEMA = DATABASE() AND t.TABLE_NAME = m.old_name)
      AND NOT EXISTS (SELECT 1 FROM information_schema.TABLES t
                      WHERE t.TABLE_SCHEMA = DATABASE() AND t.TABLE_NAME = m.new_name)
);

SET @ddl := IF(@pairs IS NULL,
    'SELECT ''表名已经是新前缀，跳过'' AS info',
    CONCAT('RENAME TABLE ', @pairs));
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 执行完列出当前所有表，应该都是 sys_ / bk_ / cp_ / ai_ 开头
SELECT TABLE_NAME AS `当前表名` FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() ORDER BY TABLE_NAME;

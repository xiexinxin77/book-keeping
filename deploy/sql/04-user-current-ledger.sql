-- 第 4 步（2026-12-05 新增，排期 A2）：记住上次使用的账本
-- 用法：mysql -uroot sugarjar < deploy/sql/04-user-current-ledger.sql
-- 已有的库执行它来加字段；新库按新版 02-schema.sql 建表时已经有这个字段，再执行会自动跳过，不会报错。
-- 用户表执行 05 改名前叫 app_user，改名后叫 sys_user，两种情况都能处理。

USE sugarjar;
SET NAMES utf8mb4;

SET @user_tbl := (SELECT TABLE_NAME FROM information_schema.TABLES
                  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('sys_user', 'app_user')
                  ORDER BY TABLE_NAME = 'sys_user' DESC LIMIT 1);
SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = @user_tbl AND COLUMN_NAME = 'current_ledger_id');
SET @ddl := IF(@has_col = 0,
    CONCAT('ALTER TABLE `', @user_tbl, '` ADD COLUMN current_ledger_id BIGINT NULL COMMENT ''上次使用的账本（04 脚本新增）'' AFTER color_mode'),
    CONCAT('SELECT ''', @user_tbl, '.current_ledger_id 已存在，跳过'' AS info'));
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

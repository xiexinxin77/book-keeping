-- 第 6 步（2026-12-05 新增）：支持手机号 + 密码登录 / 注册
-- 用法：mysql -uroot sugarjar < deploy/sql/06-user-password.sql
-- 已有的库执行它来加字段；新库按新版 02-schema.sql 建表时已经有这个字段，再执行会自动跳过，不会报错。

USE sugarjar;
SET NAMES utf8mb4;

SET @has_col := (SELECT COUNT(*) FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'password_hash');
SET @ddl := IF(@has_col = 0,
    'ALTER TABLE `sys_user` ADD COLUMN password_hash VARCHAR(100) NULL COMMENT ''BCrypt 密码哈希（06 脚本新增）'' AFTER phone',
    'SELECT ''sys_user.password_hash 已存在，跳过'' AS info');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

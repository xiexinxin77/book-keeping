-- 第 1 步：创建数据库和账号（只需执行一次，可重复执行）
-- 用法：mysql -uroot < deploy/sql/01-create-database.sql
--   （root 有密码时：mysql -uroot -p < deploy/sql/01-create-database.sql）

CREATE DATABASE IF NOT EXISTS sugarjar
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'sugarjar'@'localhost' IDENTIFIED BY 'sugarjar';
CREATE USER IF NOT EXISTS 'sugarjar'@'127.0.0.1' IDENTIFIED BY 'sugarjar';
GRANT ALL PRIVILEGES ON sugarjar.* TO 'sugarjar'@'localhost';
GRANT ALL PRIVILEGES ON sugarjar.* TO 'sugarjar'@'127.0.0.1';
FLUSH PRIVILEGES;

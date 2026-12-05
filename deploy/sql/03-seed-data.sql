-- 第 3 步：初始数据（49 个系统分类）
-- 用法：mysql -uroot sugarjar < deploy/sql/03-seed-data.sql

USE sugarjar;
SET NAMES utf8mb4;

-- 系统分类模板（ledger_id 为空）。新建账本时 LedgerService 会复制一份到账本下。
-- 情侣记账特色：「约会」作为一级分类排在第二位。
INSERT INTO bk_category (id, ledger_id, parent_id, type, code, name_zh, name_en, icon, color, sort_order) VALUES
(1, NULL, NULL, 'EXPENSE', 'food', '餐饮', 'Food', '🍜', '#FF8A5B', 10),
(2, NULL, 1, 'EXPENSE', 'food.breakfast', '早餐', 'Breakfast', '🥐', '#FF8A5B', 10),
(3, NULL, 1, 'EXPENSE', 'food.lunch', '午餐', 'Lunch', '🍱', '#FF8A5B', 20),
(4, NULL, 1, 'EXPENSE', 'food.dinner', '晚餐', 'Dinner', '🍲', '#FF8A5B', 30),
(5, NULL, 1, 'EXPENSE', 'food.takeout', '外卖', 'Takeout', '🛵', '#FF8A5B', 40),
(6, NULL, 1, 'EXPENSE', 'food.snack', '零食饮料', 'Snacks & Drinks', '🧋', '#FF8A5B', 50),
(7, NULL, 1, 'EXPENSE', 'food.fruit', '水果', 'Fruit', '🍓', '#FF8A5B', 60),
(8, NULL, NULL, 'EXPENSE', 'date', '约会', 'Dates', '💜', '#5847E8', 20),
(9, NULL, 8, 'EXPENSE', 'date.meal', '约会吃饭', 'Date Meals', '🍝', '#5847E8', 10),
(10, NULL, 8, 'EXPENSE', 'date.movie', '电影演出', 'Movies & Shows', '🎬', '#5847E8', 20),
(11, NULL, 8, 'EXPENSE', 'date.gift', '礼物', 'Gifts', '🎁', '#5847E8', 30),
(12, NULL, 8, 'EXPENSE', 'date.trip', '出去玩', 'Outings', '🎡', '#5847E8', 40),
(13, NULL, NULL, 'EXPENSE', 'transport', '交通', 'Transport', '🚇', '#3BA4E8', 30),
(14, NULL, 13, 'EXPENSE', 'transport.metro', '公交地铁', 'Bus & Metro', '🚌', '#3BA4E8', 10),
(15, NULL, 13, 'EXPENSE', 'transport.taxi', '打车', 'Taxi', '🚕', '#3BA4E8', 20),
(16, NULL, 13, 'EXPENSE', 'transport.fuel', '加油', 'Fuel', '⛽', '#3BA4E8', 30),
(17, NULL, 13, 'EXPENSE', 'transport.parking', '停车', 'Parking', '🅿️', '#3BA4E8', 40),
(18, NULL, 13, 'EXPENSE', 'transport.train', '火车飞机', 'Train & Flight', '✈️', '#3BA4E8', 50),
(19, NULL, NULL, 'EXPENSE', 'shopping', '购物', 'Shopping', '🛍️', '#E85A9B', 40),
(20, NULL, 19, 'EXPENSE', 'shopping.daily', '日用品', 'Daily Goods', '🧻', '#E85A9B', 10),
(21, NULL, 19, 'EXPENSE', 'shopping.clothes', '服饰鞋包', 'Clothing', '👗', '#E85A9B', 20),
(22, NULL, 19, 'EXPENSE', 'shopping.digital', '数码', 'Electronics', '📱', '#E85A9B', 30),
(23, NULL, 19, 'EXPENSE', 'shopping.beauty', '美妆护肤', 'Beauty', '💄', '#E85A9B', 40),
(24, NULL, NULL, 'EXPENSE', 'housing', '居住', 'Housing', '🏠', '#8E7CC3', 50),
(25, NULL, 24, 'EXPENSE', 'housing.rent', '房租房贷', 'Rent & Mortgage', '🔑', '#8E7CC3', 10),
(26, NULL, 24, 'EXPENSE', 'housing.utility', '水电燃气', 'Utilities', '💡', '#8E7CC3', 20),
(27, NULL, 24, 'EXPENSE', 'housing.property', '物业', 'Property Fee', '🏢', '#8E7CC3', 30),
(28, NULL, 24, 'EXPENSE', 'housing.furniture', '家居', 'Furniture', '🛋️', '#8E7CC3', 40),
(29, NULL, NULL, 'EXPENSE', 'fun', '娱乐', 'Entertainment', '🎮', '#F2B705', 60),
(30, NULL, 29, 'EXPENSE', 'fun.game', '游戏', 'Games', '🕹️', '#F2B705', 10),
(31, NULL, 29, 'EXPENSE', 'fun.sport', '运动健身', 'Sports', '🏸', '#F2B705', 20),
(32, NULL, 29, 'EXPENSE', 'fun.travel', '旅行', 'Travel', '🧳', '#F2B705', 30),
(33, NULL, 29, 'EXPENSE', 'fun.subscription', '会员订阅', 'Subscriptions', '📺', '#F2B705', 40),
(34, NULL, NULL, 'EXPENSE', 'telecom', '通讯网络', 'Phone & Internet', '📶', '#4DB6AC', 70),
(35, NULL, NULL, 'EXPENSE', 'medical', '医疗', 'Medical', '💊', '#E5534B', 80),
(36, NULL, NULL, 'EXPENSE', 'education', '学习', 'Education', '📚', '#6C8EBF', 90),
(37, NULL, NULL, 'EXPENSE', 'social', '人情', 'Social', '🧧', '#D9534F', 100),
(38, NULL, 37, 'EXPENSE', 'social.redpacket', '红包', 'Red Packets', '🧧', '#D9534F', 10),
(39, NULL, 37, 'EXPENSE', 'social.wedding', '份子钱', 'Wedding Gifts', '💒', '#D9534F', 20),
(40, NULL, 37, 'EXPENSE', 'social.treat', '请客', 'Treats', '🍻', '#D9534F', 30),
(41, NULL, NULL, 'EXPENSE', 'pet', '宠物', 'Pets', '🐱', '#C49A6C', 110),
(42, NULL, NULL, 'EXPENSE', 'other_expense', '其他', 'Other', '📦', '#9E9BB0', 120),
(43, NULL, NULL, 'INCOME', 'salary', '工资', 'Salary', '💼', '#0B7A5E', 10),
(44, NULL, NULL, 'INCOME', 'bonus', '奖金', 'Bonus', '🏆', '#2E9E7A', 20),
(45, NULL, NULL, 'INCOME', 'parttime', '兼职', 'Side Job', '🧑‍💻', '#3FB58C', 30),
(46, NULL, NULL, 'INCOME', 'investment', '理财', 'Investment', '📈', '#57C49E', 40),
(47, NULL, NULL, 'INCOME', 'redpacket_in', '收红包', 'Red Packets', '🧧', '#D9534F', 50),
(48, NULL, NULL, 'INCOME', 'refund', '退款', 'Refunds', '↩️', '#6C8EBF', 60),
(49, NULL, NULL, 'INCOME', 'other_income', '其他', 'Other', '💰', '#9E9BB0', 70);

-- 之后新增的分类 id 从 1000 开始，给系统模板留出空间
ALTER TABLE bk_category AUTO_INCREMENT = 1000;

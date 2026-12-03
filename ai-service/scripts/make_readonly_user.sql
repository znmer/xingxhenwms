-- WMS 智能问数助手：只读账号
-- 设计要点：只授予业务表（wms_*）的 SELECT 权限，绝不授予 sys_* 权限。
-- 这样即使模型被诱导生成 `select * from sys_user`，数据库层会直接拒绝 —— 这是三道防线里最硬的一道。
-- 用通配符的好处：以后新增 wms_* 表自动覆盖，不用改授权。

CREATE USER IF NOT EXISTS 'ai_readonly'@'localhost' IDENTIFIED BY 'ai_readonly_2026';
CREATE USER IF NOT EXISTS 'ai_readonly'@'127.0.0.1' IDENTIFIED BY 'ai_readonly_2026';
CREATE USER IF NOT EXISTS 'ai_readonly'@'%' IDENTIFIED BY 'ai_readonly_2026';

GRANT SELECT ON `xingchenwms`.`wms\_%` TO 'ai_readonly'@'localhost';
GRANT SELECT ON `xingchenwms`.`wms\_%` TO 'ai_readonly'@'127.0.0.1';
GRANT SELECT ON `xingchenwms`.`wms\_%` TO 'ai_readonly'@'%';

FLUSH PRIVILEGES;

-- 验证（应成功）：SHOW GRANTS FOR 'ai_readonly'@'127.0.0.1';
-- 验证（应失败）：mysql -uai_readonly -pai_readonly_2026 xingchenwms -e "select * from sys_user"

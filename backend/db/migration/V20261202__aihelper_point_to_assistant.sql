-- ----------------------------------------------------------------------------
-- 把「AI大模型 > AI助手」菜单指向自研的 WMS 智能助手
--
-- 背景：
--   JeecgBoot 自带的 super/airag/aihelper/index 是一个写死内网地址的演示页
--   （http://192.168.101.65:88/chatbot/...），换环境必然白屏。
--   前端已把该组件改为跳转 /assistant，这里只把菜单文案和图标改成一致的，
--   避免用户点「AI助手」进去看到的是「WMS 智能助手」而对不上。
--
-- 为什么不新增一条 /assistant 菜单：
--   /assistant 已经在 frontend/src/router/routes/staticRouter.ts 里注册了路由。
--   如果菜单表再下发一条同样 path 的动态路由，Vue Router 会重复注册（告警/覆盖），
--   属于给自己制造隐患。复用现成的「AI助手」菜单最干净。
--
-- 影响面：只改 1 行菜单的名称/图标/描述，不动 url、不动路由、不动角色授权。
-- 执行：mysql -uroot -p xingchenwms < V20261202__aihelper_point_to_assistant.sql
-- 幂等：可重复执行。
-- ----------------------------------------------------------------------------

UPDATE `sys_permission`
SET `name`        = 'WMS智能助手',
    `icon`        = 'ant-design:robot-outlined',
    `description` = '问数 / SOP 问答 / 多步任务（自研 FastAPI 服务）',
    `update_by`   = 'admin',
    `update_time` = NOW()
WHERE `id` = '1988882974569504770'
  AND `del_flag` = 0;

-- 核对结果（应返回 1 行，name = WMS智能助手）
-- SELECT id, name, url, component FROM sys_permission WHERE id = '1988882974569504770';

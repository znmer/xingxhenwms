# 安全说明

## 不要提交的东西

| 文件 | 内容 | 已忽略 |
|---|---|---|
| `ai-service/.env` | 模型 API Key、MySQL 口令 | ✅ |
| `**/application-local.yml` | 本机数据源 | ✅ |
| `logs/` | 运行日志（可能带 SQL 与参数） | ✅ |
| `ai-service/data/` | trace 库（含完整问句与结果集） | ✅ |

提交前自查：

```bash
git diff --cached | grep -nE "sk-[A-Za-z0-9]{16,}|API_KEY=.*[A-Za-z0-9]{20,}"
```

## 这个项目的安全边界（重要）

系统会连生产库执行 SQL，所以设计上假设**模型可能被完全骗过**：

1. **数据库层**：AI 服务只使用 `ai_readonly` 账号，仅对 32 张业务表有 `SELECT`
   （建号脚本见 `ai-service/scripts/make_readonly_user.sql`），写操作在数据库层面就不可能。
2. **SQL 层**：所有语句过一遍 AST 校验，只允许单条 `SELECT`，拒绝多语句、DDL、系统库、`INTO OUTFILE`。
3. **行级权限**：在 AST 上注入 `EXISTS` 子查询限定数据范围，不依赖模型自己加 `WHERE`。
4. **写操作**：不直接执行，先干跑 + 发一次性 token，人工确认后才调 WMS 的 REST 接口。

已知未覆盖：没有按钮级权限（`@RequiresPermissions` 为 0），登录后即可调用后端接口；
多租户未启用。演示环境可以接受，接真实数据前必须补。

## 报告问题

这个仓库是个人项目，没有安全响应流程。发现越权、注入、密钥泄露这类问题，
请直接开 issue（不要贴可利用细节），或邮件联系仓库所有者。

## 部署前必须改的三处

```ini
JEECG_SIGNATURE_SECRET=<随机 32 位以上>
VITE_GLOB_SIGNATURE_SECRET=<与上面一致>
DB_PASSWORD=<不要用默认的 123456>
```

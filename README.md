# 星宸 WMS 仓储管理系统

面向第三方仓储（3PL / 多货主）的仓内作业系统，覆盖 **收货入库 → 上架 → 库存 → 波次拣货 → 打包发货** 全链路。

后端为 JeecgBoot 3.8.1 多模块架构（Spring Boot 3 + MyBatis-Plus），前端为 Vue3 + TypeScript + Vite 6 + Ant Design Vue。
业务部分（`jeecg-module-wms`）为独立实现：**32 张业务表、8 个领域包、295 个 REST 接口**，与既有 Vue3 前端按接口契约对齐，可打成单 jar 部署。

**文档索引**

| 文档 | 用途 |
|---|---|
| `docs/00-零基础环境扫盲.md` | 环境依赖、命令、端口，第一次跑项目先看这个 |
| `docs/01-项目学习指南.md` | 架构地图、四条业务链路、读代码顺序 |
| `docs/02-面试问题预测与解答.md` | 54 道高频追问 + 标准答案 + 已知问题清单（附录 B） |

---

## 1. 功能范围

| 领域包 | 覆盖业务 | 主要表 |
|---|---|---|
| `base` | 仓库 / 库区 / 储位 / 商品 / 品牌 / 类目 / 货主 / 承运商 / 包材 | `wms_warehouses`、`wms_storage_zones`、`wms_storage_locations`、`wms_products` … |
| `inorder` | 入库单、入库明细、收货任务、上架任务、收货记录 | `wms_stock_in_orders`、`wms_stock_in_order_items`、`wms_tasks`、`wms_tasks_records` |
| `inventory` | 库存三段量、库存流水、可用量查询 | `wms_inventory`、`wms_inventory_trans` |
| `outorder` | 出库单、出库明细、库存分配、拣货确认、取消释放 | `wms_out_orders`、`wms_out_orders_items`、`wms_out_orders_allocation` |
| `wave` | 波次策略、组波、SKU 汇总、拣货任务、缺货登记 | `wms_wave_master`、`wms_wave_strategy`、`wms_wave_sku_summary` |
| `shipment` | 包裹、打包、发货、运单 | `wms_shipment`、`wms_shipment_detail` |
| `wmstask` | 通用作业任务与作业记录 | `wms_tasks`、`wms_tasks_records` |
| `iot` | 设备 / 产品型号 / 监控配置 / 告警规则与日志 | `wms_iot_*`（6 张，仅 CRUD） |

---

## 2. 关键设计（也是面试会被追问的点）

### 2.1 状态机：字典驱动 + 动作前置校验

状态值全部取自 `sys_dict`（`asn_status` / `out_order_status` / `wave_status` / `task_status`），不另造枚举，前端 `_dictText` 直接出中文。

每个动作进入时先校验当前状态是否允许，非法流转直接抛业务异常，由 `@Transactional(rollbackFor = Exception.class)` 整体回滚，不会出现「库存加了但单头还停在收货中」。

```
入库主单：INITIAL → SUBMITTED → APPROVED → RECEIVING → RECEIVED → PUTAWAYING → PUTAWAYED
                          ↘ REJECTED
出库主单：CREATED → SUBMITTED → APPROVED → ALLOCATED → PICKING → PICKED → PACKED → SHIPPED
                            ↘ REJECTED                ↘ ALLOCATED_FAILED（可重试）
```

### 2.2 库存：三段量 + 四维定位 + 强制流水

- **三段量**：`stock_quantity`（在库）/ `allocated_quantity`（已分配）/ `available_quantity`（可用），不变式为 `在库 = 已分配 + 可用`。
- **四维定位**：商品 × 储位 × 批次 × 容器，四维全同才合并成一行，不产生碎片库存。
- **强制流水**：收货、上架、拣货扣减、移库四条写路径都写 `wms_inventory_trans`，任意时点可对账。

### 2.3 防超卖：带条件的原子 UPDATE

不用「先查再改」，而是把判断条件写进 `WHERE`，用影响行数判断成败：

```sql
UPDATE wms_inventory
   SET allocated_quantity = allocated_quantity + #{take},
       available_quantity = available_quantity - #{take}
 WHERE id = #{id} AND available_quantity >= #{take}
```

影响 0 行说明被并发抢走，跳过该库存行继续找下一批；收货与上架同理，用
`received_quantity + #{qty} <= expected_quantity` 拦住并发超收。

### 2.4 分配与扣减分离

分配只锁**可用量**，不动实物；拣货确认才扣 `stock_quantity`。好处是订单取消能释放分配量，不会「库存凭空消失」。

配套的三条不变式（这部分是踩过坑之后补的）：

1. 分配失败必须把本轮已占用量退回，否则可用量被永久蚕食；
2. 拣货确认只处理 `status=ALLOCATED` 的分配行，重复点击不会重复扣库存；
3. 取消 / 重分配一律先 `release` 再改状态，释放逻辑全系统只有 `releaseByOrderId` 一处实现。

### 2.5 FEFO 分配

按 **效期优先**（`expiry_date` 升序，无有效期排最后，同效期按入库时间兜底）逐批扣减，避免临期批次长期压库。

### 2.6 波次策略引擎

`wms_wave_strategy` 的阈值真正参与组波，不是摆设：

- 先按 **单订单 SKU 数**（`min/max_sku_per_order`）过滤；
- 再按 **货主 / 承运商** 分组，只取最大一组，保证一个波次不混货主；
- 然后增量装填，逐单校验 **订单数 / SKU 品项数 / SKU 件数 / 储区数** 上下限；
- 策略按 `priority` 升序尝试，第一条命中即用，命中结果写入 `wave_rule_id`；
- 全部不命中时退回默认规则（硬上限 200 单），波次备注写明「默认规则(未命中策略)」，不假装命中。

### 2.7 拣货路径排序

拣货任务按 **储区 → 巷道 → 排 → 列 → 层** 排序生成，任务号即行走顺序；缺主数据时退回储位编码字符串比较。把「按订单拣」降为「按 SKU 拣」，减少折返。

### 2.8 列表避免 N+1

前端列表要显示 `productName` / `warehouseName` / `ownerName` / `carrierName`，但业务表只存 id。
不无脑 `LEFT JOIN`（`QueryGenerator` 生成的是不带别名的裸列名，`wms_warehouses` 和 `wms_storage_zones` 都有 `status`，一联表就 `Column 'status' in WHERE is ambiguous`），而是「主表分页 + 当页 id 去重后批量查名」：固定 1 + 最多 4 条 SQL，与分页大小无关。

---

## 3. 快速开始

### 前置

| 依赖 | 版本 | 说明 |
|---|---|---|
| JDK | **17** | 21/23 编译会因 lombok 报错 |
| Node + pnpm | 18+ / 8+ | 前端构建 |
| MySQL | 8.0 | 库名 `xingchenwms` |
| Redis | 5+ | 登录 token、字典缓存 |

### 方式一：本地开发（推荐调试用）

```bash
# 1. 建库 + 导数据（dump 14MB，约 1~2 分钟）
mysql -uroot -p -e "CREATE DATABASE xingchenwms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -uroot -p xingchenwms < backend/db/xingchenwms-20251114.sql
mysql -uroot -p xingchenwms < backend/db/migration/V20261029__wms_default_values.sql
mysql -uroot -p xingchenwms < backend/db/migration/V20261104__wms_wave_strategy_mixed.sql

# 2. 起 Redis（示例）
redis-server --port 6379

# 3. 起后端
cd backend
JAVA_HOME=<你的JDK17> mvn -pl jeecg-module-system/jeecg-system-start -am -DskipTests package
java -jar jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.8.1.jar --server.port=8080

# 4. 起前端（另开终端）
cd frontend
pnpm install
pnpm dev          # http://localhost:3100，已配置代理到 8080
```

默认账号 `admin / 123456`（带图形验证码）。接口文档：`http://localhost:8080/jeecg-boot/doc.html`

### 方式二：单 jar（前端并入后端）

```bash
export JAVA_HOME=<你的JDK17>
backend/tools/build-all.sh
java -jar backend/jeecg-module-system/jeecg-system-start/target/jeecg-system-start-3.8.1.jar --server.port=8080
# 浏览器打开 http://localhost:8080/jeecg-boot/
```

脚本做的事：前端构建 → 产物拷进 `jeecg-system-start/src/main/resources/static/` → `mvn package` → 校验 jar 内确有 `index.html`，构建完自动清理 static 目录（不污染仓库）。

> 脚本会用 `.env.production.local` 临时覆盖 `VITE_PUBLIC_PATH` 与 `VITE_GLOB_API_URL`，
> 保证接口前缀与后端 `server.servlet.context-path`（`/jeecg-boot`）一致。
> `.env.production` 里的值已同步修正；脚本的覆盖是为了防止有人改回 `/jeecgboot` 导致全接口 404。

### 方式三：Docker Compose

```bash
export JAVA_HOME=<你的JDK17>
backend/tools/build-all.sh     # 镜像里只放 jar，所以要先打
cd backend && docker compose up -d --build
# http://localhost:8080/jeecg-boot/
```

MySQL 容器首次启动会自动建库、导入 dump 与迁移脚本；要重新初始化：`docker compose down -v`。

---

## 4. 配置与安全

所有敏感配置都支持环境变量覆盖，仓库里只保留**本地开发可用的默认值**，不包含任何真实凭据。

| 环境变量 | 默认值 | 说明 |
|---|---|---|
| `DB_HOST` / `DB_PORT` | `127.0.0.1` / `3306` | 数据库地址 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号，仅用于本地演示 |
| `JEECG_SIGNATURE_SECRET` | 仓库内随机值 | **生产必须替换**。JWT 签名与接口签名共用，泄露即可伪造 token |
| `MYSQL_ROOT_PASSWORD` | `123456` | Docker Compose 中 MySQL 的 root 密码 |
| `AIRAG_DB_*` / `AIRAG_REDIS_*` | 本地默认 | 仅 `jeecg-boot-module-airag` 使用，WMS 不依赖该模块 |

前端侧对应 `VITE_GLOB_SIGNATURE_SECRET`（需与后端 `JEECG_SIGNATURE_SECRET` 保持一致，否则登录后签名校验失败）。

**上线前检查清单**

1. `export JEECG_SIGNATURE_SECRET=$(openssl rand -hex 32)`，前后端同时替换；
2. 修改数据库 root 密码，并新建最小权限的业务账号；
3. 关掉 `doc.html`（Swagger）与 `druid` 监控页，或加 IP 白名单；
4. 默认管理员 `admin/123456` 立即改密；
5. 补 `@RequiresPermissions` 按钮级权限（当前登录即可调用全部接口）。

> 仓库内的 `backend/db/xingchenwms-20251114.sql` 是脱敏后的演示数据：手机号已掩码，无真实用户信息。如需导入自己的生产数据，请勿提交到公开仓库。

---

## 5. 目录结构

```
.
├── backend/                     Spring Boot 多模块（JeecgBoot 3.8.1）
│   ├── jeecg-module-wms/        ★ 业务模块：wms 全部代码
│   │   └── src/main/java/org/jeecg/modules/wms/
│   │       ├── base/            主数据
│   │       ├── inorder/         入库
│   │       ├── inventory/       库存（核心算法）
│   │       ├── outorder/        出库（分配 / 拣货 / 取消）
│   │       ├── wave/            波次（策略引擎 / 拣货路径）
│   │       ├── shipment/        发运
│   │       ├── iot/             IoT（仅 CRUD）
│   │       ├── wmstask/         通用作业任务
│   │       └── common/          常量、审计字段填充、名称回填
│   ├── db/                      DDL + 演示数据 + 迁移脚本 + MySQL 镜像
│   ├── tools/
│   │   ├── build-all.sh         一键单 jar
│   │   └── wms-codegen/         表驱动代码生成器 + E2E 冒烟脚本
│   └── docker-compose.yml
├── frontend/                    Vue3 + TS + Vite 6
│   └── src/views/
│       ├── warehouse/  goods/   本次补齐的 10 套主数据页面
│       ├── inorder/  outorder/  wave/  shipment/
└── docs/                        环境扫盲 + 学习指南 + 面试问答手册
```

---

## 6. 验证方式

两个脚本都**自动登录**（验证码直接从 Redis 读），不需要手动拿 token；仓库/货主/商品/储位也全部从接口发现，不写死演示数据 id。

```bash
cd backend/tools/wms-codegen

# 主链路：入库闭环 + 出库闭环 + 库存增减核对
python smoke_e2e.py

# 边界约束：超量收货 / 重复拣货 / 取消释放 / 分配失败释放
python smoke_guardrails.py
```

最后一次本地验证结果（2026-11-04）：

```
smoke_e2e       全部通过：入库闭环 + 出库闭环 + 库存增减核对
smoke_guardrails 全部通过：超量收货 / 重复拣货 / 取消释放 / 分配失败释放

波次策略命中：单 SKU → 策略 SISQ（priority 1）；多品项 → 策略 MIX（priority 900）
```

代码生成器（表驱动，生成 CRUD 五件套 + 前端三件套）：

```bash
python gen_crud.py --list
```

---

## 7. 已知限制 / Roadmap

诚实清单，不粉饰：

- **多货主隔离不彻底**。分配库存只按「商品 + 仓库」查，未按 `owner_id` 过滤，两个货主若有相同商品 id 会串货。
- **库存唯一索引与代码不一致**。代码按「商品 × 储位 × 批次 × 容器」四维定位，索引只建了三维（缺 `container_code`）；且 MySQL 唯一索引对 NULL 不生效，`batch_number` 为空时约束形同虚设。
- **没有单元测试**。只有两个 E2E 冒烟脚本（已自动登录，无需手传 token），无 JUnit、无并发用例、CI 尚未接入。
- **没有按钮级权限**。菜单已预置，但接口上 0 个 `@RequiresPermissions`，登录即可调用。
- **多租户未启用**。`tenant_id` 字段存在但新增数据为 NULL。
- **IoT 仅 CRUD**。设备控制 `ctrl`、历史数据 `history`、`queryFields/queryServices` 未实现。
- **运单未对接真实快递**。`waybill/send` 生成内部单号，接顺丰/京东需要商户资质。
- **取消出库单不级联作废拣货任务**。已进波次的单被取消后，任务需要人工清理。
- **库存流水只增不删**。无分区、无归档、无唯一约束防重，量级上去后查询会变慢。
- **不良品靠批次 + `is_sellable` 区分**，没有独立不良品储位。
- **报销/对账类报表**未做，库存流水只有明细查询。

> 完整的问题定位、根因与修复思路见 `docs/02-面试问题预测与解答.md` 附录 B。

---

## 8. 许可

基于 [JeecgBoot](https://github.com/jeecg-boot/jeecg-boot) 3.8.1 二次开发，遵循 Apache License 2.0，保留原项目版权声明。
`frontend/README.md` 与 `backend/README.md` 为上游原始文档，未改动。

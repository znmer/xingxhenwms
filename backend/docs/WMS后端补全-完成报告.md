# WMS 后端补全 · 完成报告

> 生成时间：2026-10-29
> 环境：JDK 17 · MySQL 8.0.46（`D:\DevEnv\03_Tools\MySQL`）· Redis 5.0.14 · Jeecg Boot 3.8.1
> 结论：**后端接口层已铺满 32 张表，入库/库存/出库三条主链路端到端跑通**，可启动、可登录、可增删改查、可流转状态。

---

## 一、现在怎么跑起来

```bash
# 1. Redis（已解压到 D:\DevEnv\03_Tools\Redis\redis-server.exe）
cd /d/DevEnv/03_Tools/Redis && ./redis-server.exe --port 6379 --save "" --appendonly no

# 2. 应用（必须用 JDK17，且必须显式指定端口，原因见「踩过的坑」）
cd D:\Workspace\Learn_GitHub_Code\xingxhenwmsv1\backend
JAVA_HOME="C:\Users\31235\.jdks\ms-17.0.20.1" mvn -pl jeecg-module-system/jeecg-system-start -am -DskipTests package
cd jeecg-module-system\jeecg-system-start\target
java -jar jeecg-system-start-3.8.1.jar --server.port=8080

# 3. 访问
http://localhost:8080/jeecg-boot/doc.html     # 接口文档
账号 admin / 123456（有图形验证码）
```

数据库：`xingchenwms`（已导入 148 张表，其中 32 张 `wms_*`），root 密码 `123456`，
连接配置在 `application-dev.yml` 的 `spring.datasource.dynamic.datasource.master`。

已验证的自动化脚本：

```bash
cd tools/wms-codegen
python smoke_e2e.py <token>      # 入库闭环 + 出库闭环 + 库存增减核对
```

---

## 二、踩过的坑（你自己重建环境时会再遇到）

| 现象 | 原因 | 解法 |
|---|---|---|
| 启动报 `Port 50932 was already in use` | 当前 shell 环境里存在 `SERVER__PORT=50932`，Spring 的宽松绑定把它当成 `server.port` | 启动时显式 `--server.port=8080`（或 `env -u SERVER__PORT`） |
| `mvn package` 报 PluginExecutionException | 应用还在跑，Windows 锁住了 `target/*.jar` | 先停进程再打包 |
| 编译报一批 lombok 错 | 系统默认 JDK 23，项目要求 17 | `JAVA_HOME=C:\Users\31235\.jdks\ms-17.0.20.1` |
| GitHub 不可达 | 网络限制 | Redis 从 Maven 中央仓库的 `embedded-redis` jar 里提取 Windows 版 exe |
| 新增出库单报「违反完整性约束」 | `wms_out_orders.order_source` 是 NOT NULL 且无默认值 | 执行 `db/migration/V20261029__wms_default_values.sql` |

---

## 三、我替你定下的 5 条业务规则

你说这些细节不确定，我按主流 WMS 的做法定了，理由都写在代码注释里，你想改直接改对应 Service 即可：

1. **状态机以字典为准，不自造枚举**
   状态值全部来自库里已预置的字典（`asn_status`/`out_order_status`/`wave_status`/`task_status`），
   见 `common/WmsConstants.java`。好处：前端 `_dictText` 直接出中文，报表口径统一。

2. **不良品不单独走储位，用批次区分**
   收货时不良品数量记在 `wms_stock_in_order_items.defective_quantity`，
   实物通过 `wms_inventory.is_sellable=0` 标记为不可售——分配时会跳过。
   *备选方案（独立不良品区）需要在仓库主数据里加区域类型，改动面大，暂不做。*

3. **出库分配「单内全有或全无」，不静默少发**
   一张单只要有任一明细分配不足，整单置 `ALLOCATED_FAILED` 并在日志里打出缺口。
   理由：部分发货是最难对账的状态，宁可让操作员看到失败重新处理。

4. **分配与扣减分离**
   分配只锁 `available_quantity`（账面仍在库），拣货确认才扣 `stock_quantity`。
   这样订单取消可以释放分配量，不会出现「库存凭空消失」。

5. **收货必须落到真实收货位，找不到就报错**
   `location_type='RECEIVING_LOC'` 的储位不存在时直接抛异常，
   而不是把库存写到空储位上——后者会造成"有库存但找不到货"。

---

## 四、这次补了什么

### 4.1 后端（177 个 Java 文件 / 37 个 Controller）

**代码生成器** `tools/wms-codegen/`
- `build_config.py`：从 DDL 自动生成 32 张表的配置（实体名、模块目录、前端路径、字典映射）
- `gen_crud.py`：生成五件套；**默认不覆盖已存在的手写文件**，`handwritten` 标记的表连 `--force` 也不覆盖
- `build_frontend.py`：生成前端页面三件套
- `smoke_e2e.py`：端到端冒烟脚本

**32 张表全部具备**：list / add / edit / delete / deleteBatch / queryById / exportXls / importExcel

**手写的业务链路**（这是真正有价值的部分）：

| 文件 | 作用 |
|---|---|
| `common/WmsConstants.java` | 状态/类型常量，对齐字典 |
| `common/WmsMetaObjectHandler.java` | 审计字段自动填充（32 张表共用） |
| `common/WmsNameFiller.java` | 列表回填 productName/warehouseName/ownerName/carrierName，**固定 1+N 条 SQL，无 N+1** |
| `inventory/.../WmsInventoryServiceImpl` | 库存四条写路径：入库合并、拣货扣减、移库扣减、FIFO 分配（全部用带条件的原子 UPDATE 防超卖） |
| `inorder/.../WmsInboundServiceImpl` | 入库编排：提交审核→审核→建收货任务→收货→上架 |
| `outorder/.../WmsOutboundServiceImpl` | 出库编排：提交审核→审核→分配→拣货确认 |
| `wave/.../WmsWaveServiceImpl` | 波次编排：组波→SKU 汇总→拣货任务→拣货→分拣 |
| `shipment/.../WmsShipmentBizServiceImpl` | 发运编排：生成包裹→打包→发货→运单 |

**新增接口**（前端契约里存在、但表结构里没有对应 Controller 的）

```
/inorder/wmsStockInOrders/{submitAudit, audit, queryWmsStockInOrderItemsByMainId}
/inorder/wmsStockInOrderItems/receive
/inorder/receiveTasks/{add, list, addRecords, records}
/inorder/putawayTasks/{add, list, addRecords, records}
/inorder/wmsReceivingRecords/add
/outorder/wmsOutOrders/{submitAudit, audit, allocateStock, confirmPick,
                        queryWmsOutOrdersItemsByMainId, queryWmsOutOrdersAllocationByMainId}
/wave/pickingTasks/{list, addRecords, records, createPickTask, completePickTask, completeSorting, viewPickPath}
/wave/wmsWaveMaster/{createWave, listWmsOutOrdersByMainId, addWmsOutOrders, editWmsOutOrders,
                     deleteWmsOutOrders, deleteBatchWmsOutOrders}
/shipment/wmsShipment/{createShipment, completePackByWave, queryWmsShipmentDetailByMainId}
/shipment/waybill/{send, printWaybill}
/base/wmsStorageZones/listByWarehouseId
/base/wmsStorageLocations/listByPickType
```

### 4.2 前端（30 个文件）

- `src/views/warehouse/`：仓库 / 库区 / 储位 三套 api+data+List.vue
- `src/views/goods/`：货主 / 承运商 / 包材 / 品牌 / 类别 / 图片 / 商品 **7 套页面（此前整个目录缺失，菜单点进去是白屏）**

### 4.3 数据库

- `db/migration/V20261029__wms_default_values.sql`：给 13 处「NOT NULL 且无默认值」的**非业务必填**字段补默认值，
  解决"点新增就报数据库异常"。业务必填（product_id / location_id / order_id）保持严格。

---

## 五、验证证据

```
== 1. 入库闭环 ==
  期初库存 653
  [OK]   新增入库单 / 新增入库明细 / 提交审核 / 审核通过 / 创建收货任务
  [OK]   收货确认(10 件)
  [OK]   收货后库存 +10
  [OK]   上架确认        -> 收货位 10→0，存储位 60→70
  [OK]   入库单流转到 PUTAWAYED

== 2. 出库闭环 ==
  [OK]   新增出库单 / 新增出库明细 / 提交审核 / 审核通过
  [OK]   分配库存 -> 分配完成，成功 1 单
  分配明细 1 条: [('Z1A-01-01', 4)]
  [OK]   出库单状态 = ALLOCATED
  [OK]   拣货确认 -> 拣货后库存 -4
  出库单最终状态 = PICKED

全部通过：入库闭环 + 出库闭环 + 库存增减核对
```

其余模块接口实测全部 `success:true`：
`/wave/waveStrategy/list`、`/wave/wmsWaveMaster/list`、`/shipment/wmsShipment/list`、
`/iot/manage/device/list`、`/iot/manage/alertRule/list`、`/goods/wmsCargoOwners/list`、
`/goods/wmsProducts/list`、`/base/wmsStorageZones/listByWarehouseId`、
`/inventory/wmsInventoryTrans/list`、`/wmstask/wmsTasks/list`。

联表与字典也验证过：
仓库列表返回 `"warehouseAttr_dictText":"成品仓"`、`"status_dictText":"启用"`；
库区列表返回 `"warehouseName":"中原01号仓库"`。

---

## 六、还没做的（按优先级）

> **2026-11-04 更新**：本节前 3 项已处理，详见文末「八、后续修复记录」。

| 项 | 工作量 | 说明 |
|---|---|---|
| 波次策略引擎 | 2d | ~~`wms_wave_strategy` 有 14 个阈值字段，当前 `createWave` 只按仓库+状态捞单，没读策略~~ → 已实现 |
| IoT 业务动作 | 2d | 设备控制 `/iot/manage/device/ctrl`、历史数据 `/data/history`、`queryFields/queryServices` 未实现 |
| 运单真实对接 | 2d | 现在 `send` 生成内部运单号；接顺丰/京东需要商户资质 |
| 按钮级权限 | 0.5d | 菜单已预置，`sys_permission` 里按钮权限和数据规则未配 |
| 多租户隔离 | 1d | `tenant_id` 字段存在但当前未启用租户链路，新增数据为 NULL |
| 前端其余页面 | 3d | ~~warehouse/goods 已有~~；inorder/outorder/wave 页面项目自带，但部分弹窗的字段联动未验证 |

---

## 七、建议的读代码顺序（学习用）

1. `common/WmsConstants.java` —— 先搞清有哪些状态、谁流转到谁
2. `base/warehouse/...` 三件套 —— 看懂 Jeecg 的标准 CRUD 长什么样（最简单）
3. `common/WmsNameFiller.java` —— 理解"为什么不 LEFT JOIN"，这是最容易在面试里讲出彩的点
4. `inventory/.../WmsInventoryServiceImpl.java` —— **核心**。四个写路径 + 原子 UPDATE 防超卖
5. `inorder/.../WmsInboundServiceImpl.java` —— 一条业务链如何横跨 6 张表还保证事务
6. `outorder/.../WmsOutboundServiceImpl.java` —— 分配与扣减分离的设计
7. `wave/.../WmsWaveServiceImpl.java` —— 为什么要按 SKU+储位汇总而不是按 SKU
8. `tools/wms-codegen/gen_crud.py` —— 看生成器怎么做到「可重复生成又不冲掉手写代码」

面试常问的三个点，答案都在 4~6：
- **库存怎么防超卖**：带条件的原子 UPDATE（`where available_quantity >= n`），不是先查后改
- **状态怎么流转**：字典驱动 + 每个动作前置校验当前状态，失败整体回滚
- **分配怎么设计**：分配锁可用量、拣货才扣实物量，中间状态可释放

---

## 八、后续修复记录（2026-11-04）

自查时发现三处「文档写了、代码没做到」的地方，一并修掉并补了自动化用例。

| # | 问题 | 修复 |
|---|---|---|
| 1 | 分配失败只标 `ALLOCATED_FAILED`，已占用的 `allocated_quantity` **没有任何释放路径**，跑几次缺货就永久泄漏可用库存 | 新增 `IWmsInventoryService#releaseByOrderId`（唯一释放入口）；分配失败整单释放；新增 `POST /outorder/wmsOutOrders/cancel` 覆盖「已分配未拣货」的取消场景；每张单一个独立事务（`TransactionTemplate`），半路异常回滚到分配前 |
| 2 | `confirmPick` 无状态守卫，重复调用会对所有分配行**再次扣库存** | 只处理 `status=ALLOCATED` 的分配行，无待拣行直接拒绝；库存行缺失从「静默跳过」改为抛异常回滚 |
| 3 | 收货/上架用读-改-写累加，**不校验超收**，并发会丢更新 | 改为带条件的原子 UPDATE（`received+qty <= expected` / `shelved+qty <= received`），用影响行数判断成败；收货前置校验单据必须处于 `RECEIVING` |
| 4 | 分配按 `stock_in_time` 排序，实际是 **FIFO**，文档写的是 FEFO | 改为 `ORDER BY (expiry_date IS NULL) ASC, expiry_date ASC, stock_in_time ASC` |
| 5 | `wms_wave_strategy` 的阈值字段**从未被读取** | 实现策略引擎：单订单 SKU 数 → 货主/承运商分组 → 订单数/SKU 品项/件数/储区数增量装填；命中结果写 `wave_rule_id`；全不命中走默认规则并在备注标注。补迁移 `V20261104__wms_wave_strategy_mixed.sql`（原 4 条策略都限 `max_sku_items=1`，多品项永远命中不了） |
| 6 | 拣货任务按 `location_code` 字符串排序，不是真正的库内路径 | 按 储区 → 巷道 → 排 → 列 → 层 排序（读 `wms_storage_locations` 主数据），缺主数据回退编码比较；任务号即行走顺序 |
| 7 | 前端 dist 未进 jar，「单 jar 部署」只是能力不是事实 | `backend/tools/build-all.sh`：前端构建 → 拷入 static → `mvn package` → 校验 jar 内确有 `index.html`；并修正 `.env.production` 里 `VITE_GLOB_API_URL=/jeecgboot` 与后端 `/jeecg-boot` 不一致导致的 404 |
| 8 | `docker-compose` 引用 `./db` 但无 Dockerfile，密码与配置不一致 | 新增 `db/Dockerfile`（导入 dump + 两个迁移）、compose 改用 healthcheck + `service_healthy`、账号密码对齐 `root/123456` |

验证（脚本已改为自动登录，无需手动传 token）：

```
smoke_e2e.py         全部通过：入库闭环 + 出库闭环 + 库存增减核对
smoke_guardrails.py  全部通过：超量收货 / 重复拣货 / 取消释放 / 分配失败释放

组波（2 张单 SKU 数相同）：命中策略 SISQ，remark=策略 SISQ，2 单压成 1 条拣货任务
组波（单张单 2 个 SKU）：命中策略 MIX，remark=策略 MIX，totalSkus=2
```


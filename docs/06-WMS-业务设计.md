# WMS 业务设计要点

根 README 讲的是 AI 助手，这份文档装的是底座 —— WMS 的业务设计细节，
给「要改业务代码」和「准备面试深挖」的人看。

读之前建议先看 [`docs/01`](01-项目学习指南.md)，那里有目录地图和一次请求的完整旅程。

---

## 1. 关键设计（也是面试会被追问的点）

### 1.1 状态机：字典驱动 + 动作前置校验

状态值全部取自 `sys_dict`（`asn_status` / `out_order_status` / `wave_status` / `task_status`），不另造枚举，前端 `_dictText` 直接出中文。

每个动作进入时先校验当前状态是否允许，非法流转直接抛业务异常，由 `@Transactional(rollbackFor = Exception.class)` 整体回滚，不会出现「库存加了但单头还停在收货中」。

```
入库主单：INITIAL → SUBMITTED → APPROVED → RECEIVING → RECEIVED → PUTAWAYING → PUTAWAYED
                          ↘ REJECTED
出库主单：CREATED → SUBMITTED → APPROVED → ALLOCATED → PICKING → PICKED → PACKED → SHIPPED
                            ↘ REJECTED                ↘ ALLOCATED_FAILED（可重试）
```

### 1.2 库存：三段量 + 四维定位 + 强制流水

- **三段量**：`stock_quantity`（在库）/ `allocated_quantity`（已分配）/ `available_quantity`（可用），不变式为 `在库 = 已分配 + 可用`。
- **四维定位**：商品 × 储位 × 批次 × 容器，四维全同才合并成一行，不产生碎片库存。
- **强制流水**：收货、上架、拣货扣减、移库四条写路径都写 `wms_inventory_trans`，任意时点可对账。

### 1.3 防超卖：带条件的原子 UPDATE

不用「先查再改」，而是把判断条件写进 `WHERE`，用影响行数判断成败：

```sql
UPDATE wms_inventory
   SET allocated_quantity = allocated_quantity + #{take},
       available_quantity = available_quantity - #{take}
 WHERE id = #{id} AND available_quantity >= #{take}
```

影响 0 行说明被并发抢走，跳过该库存行继续找下一批；收货与上架同理，用
`received_quantity + #{qty} <= expected_quantity` 拦住并发超收。

### 1.4 分配与扣减分离

分配只锁**可用量**，不动实物；拣货确认才扣 `stock_quantity`。好处是订单取消能释放分配量，不会「库存凭空消失」。

配套的三条不变式（这部分是踩过坑之后补的）：

1. 分配失败必须把本轮已占用量退回，否则可用量被永久蚕食；
2. 拣货确认只处理 `status=ALLOCATED` 的分配行，重复点击不会重复扣库存；
3. 取消 / 重分配一律先 `release` 再改状态，释放逻辑全系统只有 `releaseByOrderId` 一处实现。

### 1.5 FEFO 分配

按 **效期优先**（`expiry_date` 升序，无有效期排最后，同效期按入库时间兜底）逐批扣减，避免临期批次长期压库。

### 1.6 波次策略引擎

`wms_wave_strategy` 的阈值真正参与组波，不是摆设：

- 先按 **单订单 SKU 数**（`min/max_sku_per_order`）过滤；
- 再按 **货主 / 承运商** 分组，只取最大一组，保证一个波次不混货主；
- 然后增量装填，逐单校验 **订单数 / SKU 品项数 / SKU 件数 / 储区数** 上下限；
- 策略按 `priority` 升序尝试，第一条命中即用，命中结果写入 `wave_rule_id`；
- 全部不命中时退回默认规则（硬上限 200 单），波次备注写明「默认规则(未命中策略)」，不假装命中。

### 1.7 拣货路径排序

拣货任务按 **储区 → 巷道 → 排 → 列 → 层** 排序生成，任务号即行走顺序；缺主数据时退回储位编码字符串比较。把「按订单拣」降为「按 SKU 拣」，减少折返。

### 1.8 列表避免 N+1

前端列表要显示 `productName` / `warehouseName` / `ownerName` / `carrierName`，但业务表只存 id。
不无脑 `LEFT JOIN`（`QueryGenerator` 生成的是不带别名的裸列名，`wms_warehouses` 和 `wms_storage_zones` 都有 `status`，一联表就 `Column 'status' in WHERE is ambiguous`），而是「主表分页 + 当页 id 去重后批量查名」：固定 1 + 最多 4 条 SQL，与分页大小无关。

---

---

## 2. 已知限制 / Roadmap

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

> 完整的问题定位、根因与修复思路见 [`docs/02`](02-面试问题预测与解答.md) 附录 B。

---

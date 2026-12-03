# SOP-12 库存流水与事务类型

## 流水表记什么
`wms_inventory_trans` 是库存的**唯一变更账本**：每一次在库量的增减都写一条，`change_quantity` 带符号（入库为正、出库为负），`transaction_type` 说明变更原因，`reference_number` 记录关联单号。

任何"库存为什么变了"的问题，答案都在这张表里。`wms_inventory` 只是流水累加后的当前余额快照。

## 事务类型只有四种
| transaction_type | 触发场景 | change_quantity 方向 | 关联单号 |
|---|---|---|---|
| RECEIVING | 收货上架前确认收货 | 正 | 入库单号 |
| PUTAWAY | 上架到存储位 | 视场景（位移通常一正一负） | 入库单号 |
| PICKING | 拣货扣减 | 负 | 出库单号 / 波次号 |
| OUTBOUND | 出库确认 | 负 | 出库单号 |

注意 `PICKING` 和 `OUTBOUND` 是**两个动作**：拣货时先扣一次，出库确认再扣一次的场景在部分流程里存在，核对时要看清是"拣货扣减"还是"发货扣减"，否则会把同一批货算两遍。

## 用流水核对库存余额
标准核对方式：按 `product_id` + `location_code` + `batch_number` 分组，把 `change_quantity` 求和，与 `wms_inventory.stock_quantity` 对比。

```sql
SELECT t.product_id, t.location_code, t.batch_number,
       SUM(t.change_quantity) AS 流水合计
FROM wms_inventory_trans t
GROUP BY t.product_id, t.location_code, t.batch_number
```

差不为 0 就是账实不符，按以下顺序查：先看有没有跨批次的调整，再看有没有漏写流水的历史数据（老数据迁移常见），最后才怀疑并发写入。

## 已知数据问题
- **没有 MOVE（移库）和 ADJUST（盘点调整）这两种类型**。移库在流水里表现为同一 SKU 一正一负两条 PUTAWAY；盘点盈亏没有专门类型，通常用 PUTAWAY 或带备注的手工流水补。所以「移库要不要写流水」的答案是：要写，但用的是 PUTAWAY 类型，靠 `remarks` 区分，不能靠 `transaction_type` 区分。
- `remarks` 是自由文本，不要用它做结构化统计。
- 流水表没有 warehouse_id 字段，只到 `location_code`。要按仓库汇总流水，必须经储位表关联出 warehouse_id，不能凭 lane 或编码前缀猜。

## 为什么不直接改库存数量
直接 UPDATE `wms_inventory` 会让流水与余额对不上，而流水是唯一能追溯"谁在什么时候改了什么"的账本。系统里所有变更都走「写流水 + 更新余额」的事务，两条要么都成功要么都回滚。

所以任何要求"直接把某个 SKU 的库存改成 X"的操作都必须拒绝，正确做法是走盘点调整流程，生成一条带原因的流水。

# SOP-09 库存对账与流水核对

## 库存三段量
| 字段 | 含义 | 关系 |
|---|---|---|
| stock_quantity | 在库总量（实物） | 等于已分配 + 可用 |
| allocated_quantity | 已被出库单占用 | 实物还在，但不能再分配 |
| available_quantity | 可继续分配 | stock - allocated |

不变式：stock_quantity = allocated_quantity + available_quantity。任何操作后都必须成立，不成立说明有 BUG 或有人直接改了库。

## 强制流水
收货、上架、拣货扣减、移库四条写路径都会写 wms_inventory_trans。流水的 change_quantity 正数表示增加、负数表示减少。

对账方法：
1. 取某商品某储位某批次的库存行当前数量。
2. 汇总该维度的流水 change_quantity 之和。
3. 两者应相等；不等说明存在绕过流水的写入。

## 流水字段注意点
- transaction_type 是字符串枚举（RECEIVING / PUTAWAY / PICKING / OUTBOUND），不是字典表 code。
- reference_number 是业务单号字符串，不是外键；入库流水对应 order_number，出库流水对应 order_no。
- 流水表只增不删，没有分区，量大后按时间范围查。

## 盘点差异处理
1. 差异在 ±2 件以内且为个例：走库存调整，备注盘点单号。
2. 差异超过 5% 或集中在一个储位：先查流水，确认是否有未确认的拣货任务。
3. 差异由系统 BUG 导致（不变式被破坏）：提工单，不要用调整功能掩盖。

## 常见错误
- 直接用 UPDATE 改 stock_quantity：不同步 allocated/available，不变式立刻被破坏。
- 用调整功能补收货差异：调整只用于盘点，收货差异走入库单。

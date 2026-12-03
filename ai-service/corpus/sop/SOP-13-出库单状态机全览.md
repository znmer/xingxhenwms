# SOP-13 出库单状态机全览

## 字典有 12 个状态，实际只走 8 个
后端常量 `WmsConstants.Out` 定义了 12 个状态，对应字典 `out_order_status`：

CREATED、SUBMITTED、APPROVED、REJECTED、ALLOCATED、ALLOCATED_FAILED、PICKING、PICKED、PACKING、PACKED、SHIPPED、CANCELED。

但当前数据里**只出现过 8 个**：CREATED、ALLOCATED、ALLOCATED_FAILED、PICKING、PICKED、PACKED、SHIPPED、CANCELED。SUBMITTED、APPROVED、REJECTED、PACKING 这 4 个是代码预留、业务上未启用的。

这条对取数很关键：用户问"有多少单在审核中"时，正确回答是「系统没有审核环节，下单即进入 CREATED，下一步直接是分配」，而不是返回 0 行让用户以为查错了。

## 主干流程
```
CREATED ──分配成功──> ALLOCATED ──进波次──> PICKING ──拣完──> PICKED ──打包──> PACKED ──发货──> SHIPPED
   │                      │
   └──取消──> CANCELED     └──分配不足──> ALLOCATED_FAILED
```

`PACKED` 之后才写 `wms_shipment` 包裹记录，`SHIPPED` 时回填 `actual_ship_time`。所以「已发货」的判断要认 `status = 'SHIPPED'` 或 `actual_ship_time IS NOT NULL`，两者在正常数据里一致。

## 各状态能做什么、不能做什么
| 状态 | 可取消 | 占用库存 | 备注 |
|---|---|---|---|
| CREATED | 可以 | 否 | 未分配，直接置 CANCELED |
| ALLOCATED | 可以 | 是 | 需先释放占用 |
| ALLOCATED_FAILED | 可以 | 否 | 上一轮占用已整体退回 |
| PICKING | 需人工确认 | 是 | 已进波次，要同步作废拣货任务 |
| PICKED | 需人工确认 | 是 | 货已下架，要回库 |
| PACKED | 不建议 | 是 | 包裹已生成，取消要作废包裹 |
| SHIPPED | 不能 | 否 | 不可逆，只能走退货 |
| CANCELED | — | 否 | 终态 |

核心规则：**进入 SHIPPED 就是不可逆点**。已发货的单在系统里没有任何"撤销"路径，错误发货只能靠退货入库冲抵，这也是为什么发货前的 PACKED 状态要人工复核。

## 状态与库存的关系
- CREATED 不占库存。
- ALLOCATED 起占用 `allocated_quantity`，可用量相应减少。
- ALLOCATED_FAILED 会把本轮已占用的部分**全部退回**，不做部分占用——这是有意的：部分占用会让同一张单下轮更难分配，也会让可用量看起来"被吃掉了却发不出货"。
- CANCELED 归还占用；如果已经拣货，还要回写库存。

所以「可用量为什么少了但没发货」的排查路径是：先看有没有 ALLOCATED 的单卡住，再看有没有 PICKING 但长期未完成的单，最后看 ALLOCATED_FAILED 是否正确退回了占用。

## 已知数据问题
- `status` 是纯英文 code，没有中文列。要出中文报表必须注入 code→中文映射，不能靠模型猜（曾经把 `PENDING` 这种不存在的值编出来）。
- 历史数据里存在 `ALLOCATED_FAILED` 但 `allocated_quantity` 未清零的行，属于早期版本的遗留。按可用量统计时以 `wms_inventory.available_quantity` 为准，不要用"在库 − 已分配"现算。

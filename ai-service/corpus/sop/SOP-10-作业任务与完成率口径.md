# SOP-10 作业任务与完成率口径

## 任务表与执行记录表的分工
`wms_tasks` 是任务的**当前状态**，一条任务一行，`quantity` 是应完成量、`completed_quantity` 是已完成量。`wms_tasks_records` 是**执行流水**，一条任务可能有多条记录——分批拣货、分批上架都会产生多条。

所以两个表回答的是不同问题：
- 「现在还有多少任务没做完」→ 查 `wms_tasks`，看 `task_status != 'COMPLETED'`。
- 「今天拣了多少件、谁拣的」→ 查 `wms_tasks_records`，按 `exec_quantity` 累加。

用 `wms_tasks` 的 `completed_quantity` 去算"今日作业量"是错的：它记录的是任务维度的累计完成量，不区分哪天完成的。

## 任务类型与来源单据
| task_type | 含义 | 关联字段 | 说明 |
|---|---|---|---|
| RECEIVING_TASK | 收货任务 | stock_in_order_id / stock_in_order_item_id | 月台收货，写入库单明细 |
| PUTAWAY_TASK | 上架任务 | stock_in_order_id / source_location_code → target_location_code | 从收货位移到存储位 |
| PICKING_TASK | 拣货任务 | out_order_id（个别带 wave_sku_summary_id） | 从拣货位移到打包位 |

拣货任务占绝大多数。取数时如果只关心出库，直接过滤 `task_type = 'PICKING_TASK'`，不要按"有没有出库单号"筛——`out_order_id` 在拣货任务里基本都有，但在收货/上架任务里为空是正常的。

## 任务状态只有两个实际取值
库里实际只出现过 `CREATED` 和 `COMPLETED`。设计上没有"执行中"这个中间态：任务一旦被 PDA 领用就直接干到完成，中途失败会重新生成任务，而不是把原任务挂成"进行中"。

这条对统计很关键：**算"未完成任务"时不要找 PROCESSING / DOING 这类状态，它们不存在**。正确写法是 `task_status = 'CREATED'`，或 `task_status <> 'COMPLETED'`。

## 完成率的三套口径
"任务完成率"至少有三个算法，报数前必须先说清用哪个：

1. **按任务数**：`COUNT(COMPLETED) / COUNT(*)`。反映任务闭环能力，适合看作业准时率。
2. **按件数**：`SUM(completed_quantity) / SUM(quantity)`。反映工作量达成，适合看产能。
3. **按时间内完成**：只统计"当日创建且当日完成"的任务，再按任务数算。反映当日作业效率。

三个数经常差很多：一个 500 件的任务没做完，按任务数是"0% 完成"，按件数是"98% 完成"。

## 已知数据问题
- `wms_tasks.operator` 混着三种值：用户 ID、中文姓名、NULL。按执行人统计前必须先归一（建议关联用户表取姓名，取不到再用原值），否则同一个人会被拆成两三条。
- `wms_tasks.wave_sku_summary_id` 大量为空：上万条拣货任务里只有几十条填了这个字段。**要查"哪个波次拣了多少"，走 `wave_order_id` 或直接查 `wms_wave_sku_summary`，不要用 `wave_sku_summary_id` 做关联**，否则会漏掉 99% 的行。
- `wms_tasks` 里同时有 `wave_order_id`、`out_order_id`、`stock_in_order_id` 三个来源字段，一条任务只会填其中一个。写 JOIN 时必须按 `task_type` 选对应的那个，否则会三表全 LEFT JOIN 出重复行。

"""降级模板库。

什么时候用：生成 + 自修复两次仍失败、执行超时、或置信度过低。
降级不是"随便给个表"，而是"给一个口径确定、肯定跑得通的预置查询"，并在回答里
明确标注「已降级为模板查询」，让用户知道这不是针对问题的精确回答。

模板本身也走 AST 校验 + 权限注入，不搞例外。
"""

from __future__ import annotations

import re
from dataclasses import dataclass
from typing import Callable


@dataclass
class Template:
    key: str
    name: str
    keywords: list[str]
    builder: Callable[..., str]
    note: str = ""


def _days(q: str, default: int = 7) -> int:
    m = re.search(r"(近|最近|过去|前)\s*(\d+)\s*天", q)
    if m:
        return max(1, min(int(m.group(2)), 365))
    if "本周" in q or "这周" in q:
        return 7
    if "本月" in q or "这个月" in q:
        return 30
    return default


def _limit(q: str, default: int = 10) -> int:
    m = re.search(r"(?:top|前)\s*(\d+)", q, re.I)
    if m:
        return max(1, min(int(m.group(1)), 200))
    m = re.search(r"(\d+)\s*(?:个|条|名|款)", q)
    if m:
        return max(1, min(int(m.group(1)), 200))
    return default


TEMPLATES: list[Template] = [
    Template(
        key="inventory_summary",
        name="库存总量概览",
        keywords=["库存", "在库", "现货", "可用"],
        builder=lambda q: """
            SELECT COUNT(DISTINCT product_id) AS SKU数,
                   COUNT(*) AS 库存行数,
                   SUM(stock_quantity) AS 在库件数,
                   SUM(allocated_quantity) AS 已分配件数,
                   SUM(available_quantity) AS 可用件数
            FROM wms_inventory
        """,
        note="口径：可用件数已扣除已分配量",
    ),
    Template(
        key="inventory_by_owner",
        name="各货主库存分布",
        keywords=["货主", "客户", "商家"],
        builder=lambda q: """
            SELECT o.owner_name AS 货主,
                   COUNT(DISTINCT i.product_id) AS SKU数,
                   SUM(i.available_quantity) AS 可用件数
            FROM wms_inventory i
            JOIN wms_cargo_owners o ON o.id = i.owner_id
            GROUP BY o.owner_name
            ORDER BY 可用件数 DESC
        """,
        note="按货主汇总可用库存",
    ),
    Template(
        key="inventory_expiry",
        name="临期库存",
        keywords=["临期", "效期", "到期", "过期"],
        builder=lambda q: f"""
            SELECT p.product_name AS 商品, i.batch_number AS 批次, i.expiry_date AS 效期,
                   i.available_quantity AS 可用件数, i.location_code AS 储位
            FROM wms_inventory i
            JOIN wms_products p ON p.id = i.product_id
            WHERE i.expiry_date IS NOT NULL
              AND i.expiry_date <= DATE_ADD(CURDATE(), INTERVAL {_days(q, 30)} DAY)
            ORDER BY i.expiry_date
        """,
        note="只统计登记了效期的批次",
    ),
    Template(
        key="outbound_daily",
        name="近期每日发货",
        keywords=["发货", "出库", "单量", "件数"],
        builder=lambda q: f"""
            SELECT DATE(actual_ship_time) AS 日期,
                   COUNT(*) AS 发货单量,
                   SUM(total_quantity) AS 发货件数
            FROM wms_out_orders
            WHERE actual_ship_time >= DATE_SUB(CURDATE(), INTERVAL {_days(q)} DAY)
            GROUP BY DATE(actual_ship_time)
            ORDER BY 日期
        """,
        note="按实际发货时间统计，不含未发货单",
    ),
    Template(
        key="outbound_by_owner",
        name="各货主发货量",
        keywords=["货主", "发货", "出库", "排名"],
        builder=lambda q: f"""
            SELECT o.owner_name AS 货主,
                   COUNT(*) AS 发货单量,
                   SUM(t.total_quantity) AS 发货件数
            FROM wms_out_orders t
            JOIN wms_cargo_owners o ON o.id = t.owner_id
            WHERE t.actual_ship_time >= DATE_SUB(CURDATE(), INTERVAL {_days(q)} DAY)
            GROUP BY o.owner_name
            ORDER BY 发货件数 DESC
            LIMIT {_limit(q)}
        """,
        note="按货主汇总已发货单",
    ),
    Template(
        key="outbound_pending",
        name="超时未发货",
        keywords=["超时", "逾期", "未发货", "待发货", "卡住"],
        builder=lambda q: f"""
            SELECT t.order_no AS 出库单号, w.warehouse_name AS 仓库, o.owner_name AS 货主,
                   t.expected_ship_time AS 要求发货时间, t.status AS 状态,
                   TIMESTAMPDIFF(HOUR, t.expected_ship_time, NOW()) AS 超时小时数
            FROM wms_out_orders t
            JOIN wms_warehouses w ON w.id = t.warehouse_id
            JOIN wms_cargo_owners o ON o.id = t.owner_id
            WHERE t.actual_ship_time IS NULL
              AND t.expected_ship_time < NOW()
              AND t.status NOT IN ('CANCELED')
            ORDER BY 超时小时数 DESC
            LIMIT {_limit(q, 20)}
        """,
        note="已取消的单不计入超时",
    ),
    Template(
        key="inbound_progress",
        name="入库单进度",
        keywords=["入库", "收货", "到货", "asn", "上架"],
        builder=lambda q: f"""
            SELECT s.order_number AS 入库单号, w.warehouse_name AS 仓库,
                   s.total_expected_quantity AS 应收, s.total_received_quantity AS 实收,
                   s.total_shelved_quantity AS 已上架, s.status AS 状态
            FROM wms_stock_in_orders s
            JOIN wms_warehouses w ON w.id = s.warehouse_id
            WHERE s.status NOT IN ('CLOSED', 'CANCELED')
            ORDER BY s.create_time DESC
            LIMIT {_limit(q, 20)}
        """,
        note="只列未关闭的入库单",
    ),
    Template(
        key="wave_progress",
        name="波次拣货进度",
        keywords=["波次", "组波", "拣货", "拣选"],
        builder=lambda q: f"""
            SELECT w.wave_no AS 波次号, w.status AS 状态, w.total_orders AS 订单数,
                   SUM(s.allocated_quantity) AS 应拣件数,
                   SUM(s.picked_quantity) AS 已拣件数,
                   ROUND(SUM(s.picked_quantity) / NULLIF(SUM(s.allocated_quantity), 0), 4) AS 进度
            FROM wms_wave_master w
            JOIN wms_wave_sku_summary s ON s.wave_id = w.id
            WHERE w.status IN ('CREATED', 'PICKING')
            GROUP BY w.wave_no, w.status, w.total_orders
            ORDER BY 进度
            LIMIT {_limit(q, 20)}
        """,
        note="进度按明细汇总计算，不用主表冗余字段",
    ),
    Template(
        key="shortage_top",
        name="缺货统计",
        keywords=["缺货", "短拣", "少货", "缺件"],
        builder=lambda q: f"""
            SELECT p.product_name AS 商品, p.product_code AS SKU编码,
                   SUM(s.shortage_quantity) AS 缺货件数, COUNT(*) AS 缺货次数
            FROM wms_shortage_registration s
            JOIN wms_products p ON p.id = s.product_id
            WHERE s.create_time >= DATE_SUB(CURDATE(), INTERVAL {_days(q, 30)} DAY)
            GROUP BY p.product_name, p.product_code
            ORDER BY 缺货件数 DESC
            LIMIT {_limit(q)}
        """,
        note="缺货登记量，不等于最终缺货量",
    ),
    Template(
        key="task_today",
        name="今日作业任务",
        keywords=["任务", "作业", "作业员", "拣货任务", "完成"],
        builder=lambda q: f"""
            SELECT task_type AS 任务类型, task_status AS 状态,
                   COUNT(*) AS 任务数, SUM(quantity) AS 应作业量,
                   SUM(completed_quantity) AS 已完成量
            FROM wms_tasks
            WHERE DATE(operation_time) = CURDATE()
            GROUP BY task_type, task_status
            ORDER BY 任务数 DESC
        """,
        note="按任务类型与状态分组",
    ),
    Template(
        key="alert_open",
        name="未处理告警",
        keywords=["告警", "报警", "异常"],
        builder=lambda q: f"""
            SELECT alert_level AS 级别, device_name AS 设备, rule_name AS 规则,
                   alert_time AS 告警时间, process_status AS 处理状态
            FROM wms_iot_alert_log
            WHERE process_status IS NULL OR process_status NOT IN ('已处理', 'PROCESSED')
            ORDER BY alert_time DESC
            LIMIT {_limit(q, 20)}
        """,
        note="只列未处理告警",
    ),
]


def pick_template(question: str) -> Template | None:
    best, best_score = None, 0
    for t in TEMPLATES:
        score = sum(1 for k in t.keywords if k in question)
        if score > best_score:
            best, best_score = t, score
    return best if best_score > 0 else None


def build(question: str) -> tuple[str, Template] | None:
    tpl = pick_template(question)
    if not tpl:
        return None
    return tpl.builder(question).strip(), tpl

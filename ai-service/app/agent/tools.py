"""Agent 工具集：6 个读工具 + 2 个写工具。

设计取舍：
  工具内部用**参数化确定性 SQL**，而不是让模型自由写 SQL。
  原因：Agent 每一步都重新生成 SQL，错误会累积；工具的参数面窄（仓库/货主/SKU/天数），
  确定性 SQL 更稳、更快、更好测。自由问句仍然走 NL2SQL 通道（/ai/query）。

  所有 SQL 依然过 AST 校验 + 权限注入 —— 工具不是特权通道。
"""

from __future__ import annotations

import contextvars
import time
from dataclasses import dataclass, field
from typing import Any, Callable

from app import db
from app.config import settings
from app.nl2sql.scope import Principal, inject
from app.nl2sql.validator import validate


class ToolError(RuntimeError):
    pass


def _lit(v: Any, max_len: int = 60) -> str:
    s = str(v).strip()
    if len(s) > max_len:
        raise ToolError(f"参数过长：{s[:20]}…")
    if any(c in s for c in ("'", "\\", ";", "--", "/*")):
        raise ToolError(f"参数含非法字符：{s}")
    return f"'{s}'"


def _num(v: Any, default: int) -> int:
    try:
        return max(0, min(int(v), 100000))
    except Exception:
        return default


@dataclass
class ToolResult:
    ok: bool
    summary: str
    columns: list[str] = field(default_factory=list)
    rows: list[list] = field(default_factory=list)
    row_count: int = 0
    sql: str = ""
    ms: int = 0
    error: str = ""

    def observation(self, max_rows: int = 8) -> str:
        """给模型看的观察结果，必须短 —— 否则几步之后 prompt 就爆了。

        截断说明要写清楚"是截断不是没有"：曾经只写「仅显示前 N 行」，
        模型会理解成"数据只有 N 行、不够用"，然后拒答。这类误判排查了很久。
        """
        if not self.ok:
            return f"工具执行失败：{self.error}"
        head = " | ".join(self.columns)
        body = "\n".join(" | ".join(str(c) for c in r) for r in self.rows[:max_rows])
        more = (
            f"\n（结果共 {self.row_count} 行，此处只截取前 {min(max_rows, self.row_count)} 行展示；"
            f"不要因为看到 {min(max_rows, self.row_count)} 行就认为数据不全）"
            if self.row_count > max_rows
            else ""
        )
        return f"{self.summary}\n{head}\n{body}{more}" if self.columns else self.summary


def _run(sql: str, principal: Principal) -> tuple[Any, str]:
    v = validate(sql)
    if not v.ok:
        raise ToolError("SQL 校验未通过：" + "；".join(v.errors))
    sc = inject(v.sql, principal)
    if not sc.ok:
        raise ToolError("数据范围受限：" + sc.reason)
    res = db.execute_readonly(sc.sql)
    return res, sc.sql


# ------------------------------------------------------------------ 读工具
def query_inventory(
    owner: str = "", warehouse: str = "", product: str = "",
    expiry_days: int = 0, threshold: int = 0, limit: int = 30,
) -> ToolResult:
    where = []
    if owner:
        where.append(f"o.owner_name LIKE {_lit('%' + owner + '%')}")
    if warehouse:
        where.append(f"w.warehouse_name LIKE {_lit('%' + warehouse + '%')}")
    if product:
        where.append(
            f"(p.product_name LIKE {_lit('%' + product + '%')} OR p.product_code LIKE {_lit('%' + product + '%')})"
        )
    if expiry_days:
        where.append(f"i.expiry_date IS NOT NULL AND i.expiry_date <= DATE_ADD(CURDATE(), INTERVAL {_num(expiry_days, 30)} DAY)")
    sql = f"""
        SELECT p.product_code AS SKU, p.product_name AS 商品, w.warehouse_name AS 仓库,
               o.owner_name AS 货主, i.batch_number AS 批次, i.expiry_date AS 效期,
               SUM(i.stock_quantity) AS 在库, SUM(i.allocated_quantity) AS 已分配,
               SUM(i.available_quantity) AS 可用
        FROM wms_inventory i
        JOIN wms_products p ON p.id = i.product_id
        JOIN wms_warehouses w ON w.id = i.warehouse_id
        JOIN wms_cargo_owners o ON o.id = i.owner_id
        {"WHERE " + " AND ".join(where) if where else ""}
        GROUP BY p.product_code, p.product_name, w.warehouse_name, o.owner_name,
                 i.batch_number, i.expiry_date
        {"HAVING SUM(i.available_quantity) < " + str(_num(threshold, 10)) if threshold else ""}
        ORDER BY 可用
        LIMIT {_num(limit, 30) or 30}
    """
    started = time.perf_counter()
    try:
        res, final = _run(sql, _CURRENT_PRINCIPAL.get())
    except Exception as e:
        return ToolResult(ok=False, summary="", error=str(e))
    return ToolResult(
        ok=True,
        summary=f"查到 {res.row_count} 条库存汇总",
        columns=res.columns,
        rows=[[r.get(c) for c in res.columns] for r in res.rows],
        row_count=res.row_count,
        sql=final,
        ms=int((time.perf_counter() - started) * 1000),
    )


def query_orders(days: int = 7, status: str = "", owner: str = "", limit: int = 20) -> ToolResult:
    d = _num(days, 7)
    where = [f"o.create_time >= DATE_SUB(CURDATE(), INTERVAL {d} DAY)"]
    if status:
        where.append(f"o.status = {_lit(status)}")
    if owner:
        where.append(f"co.owner_name LIKE {_lit('%' + owner + '%')}")
    sql = f"""
        SELECT o.order_no AS 出库单号, co.owner_name AS 货主, w.warehouse_name AS 仓库,
               o.status AS 状态, o.total_quantity AS 件数,
               o.expected_ship_time AS 要求发货, o.actual_ship_time AS 实际发货
        FROM wms_out_orders o
        JOIN wms_cargo_owners co ON co.id = o.owner_id
        JOIN wms_warehouses w ON w.id = o.warehouse_id
        WHERE {' AND '.join(where)}
        ORDER BY o.create_time DESC
        LIMIT {_num(limit, 20) or 20}
    """
    return _simple(sql, f"近 {d} 天出库单")


def query_wave(status: str = "", days: int = 7, limit: int = 20) -> ToolResult:
    d = _num(days, 7)
    where = [f"w.create_time >= DATE_SUB(CURDATE(), INTERVAL {d} DAY)"]
    if status:
        where.append(f"w.status = {_lit(status)}")
    sql = f"""
        SELECT w.wave_no AS 波次号, w.status AS 状态, wh.warehouse_name AS 仓库,
               w.total_orders AS 订单数, SUM(s.allocated_quantity) AS 应拣,
               SUM(s.picked_quantity) AS 已拣,
               ROUND(SUM(s.picked_quantity) / NULLIF(SUM(s.allocated_quantity), 0), 3) AS 进度
        FROM wms_wave_master w
        JOIN wms_warehouses wh ON wh.id = w.warehouse_id
        LEFT JOIN wms_wave_sku_summary s ON s.wave_id = w.id
        WHERE {' AND '.join(where)}
        GROUP BY w.wave_no, w.status, wh.warehouse_name, w.total_orders
        ORDER BY 波次号 DESC
        LIMIT {_num(limit, 20) or 20}
    """
    return _simple(sql, f"近 {d} 天波次进度")


def query_replenishment(threshold: int = 10, limit: int = 20) -> ToolResult:
    t = _num(threshold, 10) or 10
    sql = f"""
        SELECT p.product_code AS SKU, p.product_name AS 商品, w.warehouse_name AS 仓库,
               o.owner_name AS 货主, SUM(i.available_quantity) AS 可用,
               GREATEST({t} - SUM(i.available_quantity), 0) AS 建议补货量
        FROM wms_inventory i
        JOIN wms_products p ON p.id = i.product_id
        JOIN wms_warehouses w ON w.id = i.warehouse_id
        JOIN wms_cargo_owners o ON o.id = i.owner_id
        GROUP BY p.product_code, p.product_name, w.warehouse_name, o.owner_name
        HAVING SUM(i.available_quantity) < {t}
        ORDER BY 可用
        LIMIT {_num(limit, 20) or 20}
    """
    return _simple(sql, f"可用量低于 {t} 的 SKU")


def query_alerts(days: int = 7, limit: int = 20) -> ToolResult:
    d = _num(days, 7)
    sql = f"""
        SELECT alert_level AS 级别, device_name AS 设备, rule_name AS 规则,
               alert_time AS 告警时间, process_status AS 处理状态
        FROM wms_iot_alert_log
        WHERE alert_time >= DATE_SUB(CURDATE(), INTERVAL {d} DAY)
        ORDER BY alert_time DESC
        LIMIT {_num(limit, 20) or 20}
    """
    return _simple(sql, f"近 {d} 天告警")


def gen_report(kind: str = "outbound", days: int = 7) -> ToolResult:
    d = _num(days, 7)
    if kind == "inventory":
        sql = """
            SELECT w.warehouse_name AS 仓库, COUNT(DISTINCT i.product_id) AS SKU数,
                   SUM(i.stock_quantity) AS 在库, SUM(i.allocated_quantity) AS 已分配,
                   SUM(i.available_quantity) AS 可用
            FROM wms_inventory i JOIN wms_warehouses w ON w.id = i.warehouse_id
            GROUP BY w.warehouse_name ORDER BY 可用 DESC
        """
        label = "库存分布报表"
    elif kind == "inbound":
        sql = f"""
            SELECT DATE(s.create_time) AS 日期, COUNT(*) AS 入库单量,
                   SUM(s.total_expected_quantity) AS 应收, SUM(s.total_received_quantity) AS 实收
            FROM wms_stock_in_orders s
            WHERE s.create_time >= DATE_SUB(CURDATE(), INTERVAL {d} DAY)
            GROUP BY DATE(s.create_time) ORDER BY 日期
        """
        label = f"近 {d} 天入库报表"
    else:
        sql = f"""
            SELECT DATE(o.actual_ship_time) AS 日期, COUNT(*) AS 发货单量,
                   SUM(o.total_quantity) AS 发货件数
            FROM wms_out_orders o
            WHERE o.actual_ship_time >= DATE_SUB(CURDATE(), INTERVAL {d} DAY)
            GROUP BY DATE(o.actual_ship_time) ORDER BY 日期
        """
        label = f"近 {d} 天出库报表"
    return _simple(sql, label)


def _simple(sql: str, label: str) -> ToolResult:
    started = time.perf_counter()
    try:
        res, final = _run(sql, _CURRENT_PRINCIPAL.get())
    except Exception as e:
        return ToolResult(ok=False, summary="", error=str(e))
    return ToolResult(
        ok=True,
        summary=f"{label}：{res.row_count} 行",
        columns=res.columns,
        rows=[[r.get(c) for c in res.columns] for r in res.rows],
        row_count=res.row_count,
        sql=final,
        ms=int((time.perf_counter() - started) * 1000),
    )


# ------------------------------------------------------------------ 写工具（干跑）
def create_replenishment_task(
    product_code: str, quantity: int, warehouse_code: str = "", reason: str = ""
) -> ToolResult:
    """生成补货任务。干跑返回将要写入的内容，确认后才真正调 WMS 接口。"""
    return ToolResult(
        ok=True,
        summary=f"将创建补货任务：{product_code} 补 {_num(quantity, 0)} 件" + (f"，仓库 {warehouse_code}" if warehouse_code else ""),
        columns=["动作", "SKU", "数量", "仓库", "说明"],
        rows=[["创建补货任务(wms_tasks)", product_code, _num(quantity, 0), warehouse_code or "默认", reason or "低库存补货"]],
        row_count=1,
    )


def register_shortage(
    product_code: str, quantity: int, location_code: str = "", wave_no: str = "", reason: str = ""
) -> ToolResult:
    return ToolResult(
        ok=True,
        summary=f"将登记缺货：{product_code} 缺 {_num(quantity, 0)} 件" + (f"，储位 {location_code}" if location_code else ""),
        columns=["动作", "SKU", "缺货数量", "储位", "波次", "说明"],
        rows=[["登记缺货(wms_shortage_registration)", product_code, _num(quantity, 0), location_code or "-", wave_no or "-", reason or "拣货发现不足"]],
        row_count=1,
    )


# 工具执行时需要的当前身份（由 pipeline 在调用前设置，避免每个工具都多一个参数）。
#
# 为什么用 ContextVar 而不是普通实例属性：Agent 现在会把一轮里的多个工具丢进线程池并发执行。
# 原来用 `self.value = p` 存的是进程级单例，两个请求并发时后到的身份会覆盖前一个——
# 等于 A 用户的查询可能按 B 用户的数据范围执行，这是越权。
# ContextVar 随 contextvars.copy_context() 复制进工作线程，天然按请求隔离。
_CTX_PRINCIPAL: contextvars.ContextVar[Principal | None] = contextvars.ContextVar(
    "agent_principal", default=None
)

_DEFAULT_PRINCIPAL = Principal(user_id="system", name="系统", role="admin")


class _CurrentPrincipal:
    def get(self) -> Principal:
        return _CTX_PRINCIPAL.get() or _DEFAULT_PRINCIPAL

    def set(self, p: Principal):
        return _CTX_PRINCIPAL.set(p)

    def reset(self, token) -> None:
        try:
            _CTX_PRINCIPAL.reset(token)
        except (ValueError, RuntimeError):
            # token 已失效（跨线程 reset）时忽略，context 会随任务结束丢弃
            pass


_CURRENT_PRINCIPAL = _CurrentPrincipal()


@dataclass
class ToolSpec:
    name: str
    cn: str
    kind: str  # read / write
    description: str
    params: dict[str, str]
    fn: Callable[..., ToolResult]


TOOLS: dict[str, ToolSpec] = {
    "query_inventory": ToolSpec(
        "query_inventory", "库存查询", "read",
        "按货主/仓库/SKU/效期查库存**明细**（按批次一行）。threshold>0 时只返回可用量低于该值的行。"
        "需要“各仓库对比/汇总”这类聚合结论时不要用它自己加总，改用 gen_report。",
        {"owner": "货主名称，可空", "warehouse": "仓库名称，可空", "product": "SKU 编码或名称，可空",
         "expiry_days": "只看 N 天内临期，0 表示不限", "threshold": "可用量低于此值才返回，0 表示不限",
         "limit": "返回行数，默认 30"},
        query_inventory,
    ),
    "query_orders": ToolSpec(
        "query_orders", "出库单查询", "read",
        "查近 N 天出库单及其状态、件数、发货时间。",
        {"days": "近 N 天，默认 7", "status": "状态 code，如 SHIPPED/ALLOCATED_FAILED，可空",
         "owner": "货主名称，可空", "limit": "行数，默认 20"},
        query_orders,
    ),
    "query_wave": ToolSpec(
        "query_wave", "波次查询", "read",
        "查近 N 天波次及拣货进度。",
        {"status": "波次状态 code，可空", "days": "近 N 天，默认 7", "limit": "行数，默认 20"},
        query_wave,
    ),
    "query_replenishment": ToolSpec(
        "query_replenishment", "补货需求查询", "read",
        "找可用量低于阈值的 SKU，并给出建议补货量。",
        {"threshold": "可用量阈值，默认 10", "limit": "行数，默认 20"},
        query_replenishment,
    ),
    "query_alerts": ToolSpec(
        "query_alerts", "告警查询", "read",
        "查近 N 天 IoT 告警记录。",
        {"days": "近 N 天，默认 7", "limit": "行数，默认 20"},
        query_alerts,
    ),
    "gen_report": ToolSpec(
        "gen_report", "报表生成", "read",
        "生成**按维度聚合**的汇总报表，一行一个仓库/一天。kind 取 inventory（各仓库库存对比）、"
        "inbound（近 N 天入库趋势）、outbound（近 N 天发货趋势）。"
        "用户要“各仓库对比”“汇总”“趋势”“报表”时优先用它，不要用明细工具自己加总。",
        {"kind": "报表类型 inventory/inbound/outbound", "days": "近 N 天，默认 7"},
        gen_report,
    ),
    "create_replenishment_task": ToolSpec(
        "create_replenishment_task", "创建补货任务", "write",
        "为低库存 SKU 创建补货任务（写操作，需人工确认）。",
        {"product_code": "SKU 编码", "quantity": "补货数量", "warehouse_code": "仓库编码，可空",
         "reason": "补货原因"},
        create_replenishment_task,
    ),
    "register_shortage": ToolSpec(
        "register_shortage", "登记缺货", "write",
        "登记拣货时发现的缺货（写操作，需人工确认）。",
        {"product_code": "SKU 编码", "quantity": "缺货数量", "location_code": "储位编码，可空",
         "wave_no": "波次号，可空", "reason": "说明"},
        register_shortage,
    ),
}


def tool_catalog(for_prompt: bool = True, allow_write: bool | None = None) -> str:
    """给模型看的工具清单。

    写工具即使被禁用也要列出来，只是标注「禁用」。理由：
    以前直接把写工具从 prompt 里删掉，用户说「帮我建补货任务」时模型会答
    「当前没有这个接口」—— 说错了原因，用户以为系统没这功能。
    真正的拦截在 planner 里（代码层），不靠 prompt 隐藏。
    """
    write_ok = settings.ai_allow_write if allow_write is None else allow_write
    lines = []
    for t in TOOLS.values():
        disabled = t.kind == "write" and not write_ok
        mark = "（当前已禁用：只能给出建议，不能执行，回答时要说明这一点）" if disabled else ""
        params = "；".join(f"{k}({v})" for k, v in t.params.items())
        lines.append(f"- {t.name}【{t.cn}】{t.description}{mark}\n  参数：{params}")
    return "\n".join(lines)

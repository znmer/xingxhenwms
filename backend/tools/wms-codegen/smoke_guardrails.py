#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
WMS 边界用例冒烟：验证四个「防呆」约束是否真的生效。

  1. 超量收货被拒        预期 5 件，收 10 件必须失败；收 5 件成功；再收 1 件必须失败
  2. 重复拣货被拒        第二次 confirmPick 必须报错，且库存只扣一次
  3. 取消出库单释放占用  取消后可用量回到分配前
  4. 分配失败自动释放    要 99 万件必然失败，失败后可用量不变（占用已退回）

不需要手动传 token：脚本自己取验证码 + 登录，验证码从 Redis 读取
（key 规则见 LoginController#randomImage：md5(checkKey + signatureSecret) + 验证码）。

用法：
    python smoke_guardrails.py [base_url]
    python smoke_guardrails.py http://localhost:8080/jeecg-boot

前置：后端已启动、Redis 可连、库里已有演示数据（至少一个商品有可用库存）。
"""
import hashlib
import json
import os
import socket
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("WMS_BASE", "http://localhost:8080/jeecg-boot")
REDIS_HOST = os.environ.get("WMS_REDIS_HOST", "127.0.0.1")
REDIS_PORT = int(os.environ.get("WMS_REDIS_PORT", "6379"))
# 必须与后端 jeecg.signatureSecret 一致；优先读环境变量，避免把真实密钥写进仓库
SIGNATURE_SECRET = os.environ.get(
    "JEECG_SIGNATURE_SECRET",
    "be178737e757db0f37e91e2736ac98ca733d165d65a13dfcd6b0a8196400f2bc",
)
TOKEN = None

failures = []


# --------------------------------------------------------------------- HTTP
def call(method, path, params=None, body=None):
    url = BASE + path
    if params:
        url += "?" + urllib.parse.urlencode(params, doseq=True)
    data = json.dumps(body).encode("utf-8") if body is not None else None
    request = urllib.request.Request(url, data=data, method=method)
    if TOKEN:
        request.add_header("X-Access-Token", TOKEN)
    if data:
        request.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return {"success": False, "message": "HTTP %s" % e.code}


def expect_ok(name, resp):
    ok = bool(resp.get("success"))
    print(("  [OK]   " if ok else "  [FAIL] ") + name + " -> " + str(resp.get("message")))
    if not ok:
        failures.append(name)
        print("         " + json.dumps(resp, ensure_ascii=False)[:400])
    return resp.get("result")


def expect_reject(name, resp, keyword=None):
    """期望失败：success=false，或 message 命中关键字"""
    msg = str(resp.get("message"))
    rejected = (not resp.get("success")) or (keyword and keyword in msg)
    print(("  [OK]   " if rejected else "  [FAIL] ") + name + " -> " + msg)
    if not rejected:
        failures.append(name)
    return rejected


# -------------------------------------------------------------------- Redis
def redis_command(*parts):
    payload = "*%d\r\n" % len(parts)
    for part in parts:
        raw = part if isinstance(part, bytes) else str(part).encode("utf-8")
        payload += "$%d\r\n" % len(raw)
        payload += raw.decode("latin-1") + "\r\n"
    with socket.create_connection((REDIS_HOST, REDIS_PORT), timeout=5) as sock:
        sock.sendall(payload.encode("latin-1"))
        return sock.recv(65536).decode("latin-1", "ignore")


def read_captcha(prefix):
    """从 Redis 里把 randomImage 刚生成的验证码捞出来（key = 前缀 + 验证码）"""
    raw = redis_command("KEYS", prefix + "*")
    for line in raw.split("\r\n"):
        if not line or line.startswith("*") or line.startswith("$"):
            continue
        if line.startswith(prefix):
            return line[len(prefix):]
    return None


# --------------------------------------------------------------------- 登录
def login(username="admin", password="123456"):
    global TOKEN
    check_key = str(int(time.time() * 1000))
    call("GET", "/sys/randomImage/" + check_key)
    prefix = hashlib.md5((check_key + SIGNATURE_SECRET).encode("utf-8")).hexdigest()
    captcha = read_captcha(prefix)
    if not captcha:
        print("!! 无法从 Redis 读取验证码，请确认 Redis 可连（%s:%d）" % (REDIS_HOST, REDIS_PORT))
        return False
    resp = call("POST", "/sys/login", body={
        "username": username, "password": password,
        "captcha": captcha, "checkKey": check_key,
    })
    result = resp.get("result") or {}
    TOKEN = result.get("token")
    if not TOKEN:
        print("!! 登录失败：%s" % resp.get("message"))
        return False
    print("  登录成功（%s），token 已获取" % username)
    return True


# ------------------------------------------------------------------- 数据查询
def first_record(path, params=None):
    query = {"pageNo": 1, "pageSize": 1}
    query.update(params or {})
    resp = call("GET", path, query)
    records = (resp.get("result") or {}).get("records") or []
    return records[0] if records else None


def available_of(product_id):
    """某商品的可用量合计 + 已分配量合计"""
    resp = call("GET", "/inventory/wmsInventory/list", {"pageNo": 1, "pageSize": 500})
    records = (resp.get("result") or {}).get("records") or []
    available = allocated = 0
    for row in records:
        if product_id and row.get("productId") != product_id:
            continue
        available += row.get("availableQuantity") or 0
        allocated += row.get("allocatedQuantity") or 0
    return available, allocated


def new_inbound_order(warehouse_id, owner_id, qty, tag):
    order = expect_ok("新增入库单(%s)" % tag, call("POST", "/inorder/wmsStockInOrders/add", body={
        "orderNumber": "ASN-GUARD-%s-%d" % (tag, int(time.time() * 1000) % 1000000),
        "orderType": "PURCHASE",
        "warehouseId": warehouse_id,
        "ownerId": owner_id,
        "status": "INITIAL",
        "remarks": "边界用例冒烟",
    }))
    item = expect_ok("新增入库明细(%s)" % tag, call("POST", "/inorder/wmsStockInOrderItems/add", body={
        "orderId": order["id"],
        "productId": PRODUCT_ID,
        "expectedQuantity": qty,
        "receivedQuantity": 0,
        "shelvedQuantity": 0,
        "status": "INITIAL",
    }))
    expect_ok("提交审核(%s)" % tag, call("POST", "/inorder/wmsStockInOrders/submitAudit", {"id": order["id"]}))
    expect_ok("审核通过(%s)" % tag, call("POST", "/inorder/wmsStockInOrders/audit",
                                         body={"id": order["id"], "status": "APPROVED"}))
    expect_ok("创建收货任务(%s)" % tag, call("POST", "/inorder/receiveTasks/add", {"orderIds": order["id"]}))
    # 列表接口没有 orderId 过滤参数，取一页后按 stockInOrderId 自己筛
    tasks = call("GET", "/inorder/receiveTasks/list", {"pageNo": 1, "pageSize": 100})
    task_id = None
    for task in (tasks.get("result") or {}).get("records") or []:
        if task.get("stockInOrderId") == order["id"]:
            task_id = task.get("id")
            break
    return order["id"], item["id"], task_id


def receive(order_id, item_id, task_id, qty):
    return call("POST", "/inorder/receiveTasks/addRecords", body={
        "taskId": task_id,
        "stockInOrderId": order_id,
        "stockInOrderItemId": item_id,
        "productId": PRODUCT_ID,
        "execQuantity": qty,
        "batchNumber": "GUARD-B001",
    })


def new_out_order(qty, tag):
    order = expect_ok("新增出库单(%s)" % tag, call("POST", "/outorder/wmsOutOrders/add", body={
        "orderNo": "OUT-GUARD-%s-%d" % (tag, int(time.time() * 1000) % 1000000),
        "orderType": "SALE",
        "warehouseId": WAREHOUSE_ID,
        "ownerId": OWNER_ID,
        "status": "CREATED",
        "consignee": "边界用例",
        "contact": "13800000000",
    }))
    expect_ok("新增出库明细(%s)" % tag, call("POST", "/outorder/wmsOutOrdersItems/add", body={
        "orderId": order["id"],
        "skuId": PRODUCT_ID,
        "expectedQuantity": qty,
        "allocatedQuantity": 0,
        "pickedQuantity": 0,
        "status": "CREATED",
    }))
    expect_ok("提交审核(%s)" % tag, call("POST", "/outorder/wmsOutOrders/submitAudit", {"id": order["id"]}))
    expect_ok("审核通过(%s)" % tag, call("POST", "/outorder/wmsOutOrders/audit",
                                         body={"id": order["id"], "status": "APPROVED"}))
    return order["id"]


def order_status(order_id):
    resp = call("GET", "/outorder/wmsOutOrders/queryById", {"id": order_id})
    return (resp.get("result") or {}).get("status")


# ---------------------------------------------------------------------- 用例
def case_over_receive():
    print("\n== 1. 超量收货必须被拒 ==")
    order_id, item_id, task_id = new_inbound_order(WAREHOUSE_ID, OWNER_ID, 5, "OVER")
    expect_reject("一次收 10 件（预期 5）应失败", receive(order_id, item_id, task_id, 10), "超出")
    expect_ok("先收 3 件", receive(order_id, item_id, task_id, 3))
    expect_reject("再收 3 件（累计 6 > 5）应失败", receive(order_id, item_id, task_id, 3), "超出")
    expect_ok("补收 2 件（累计刚好 5）", receive(order_id, item_id, task_id, 2))


def case_double_pick():
    print("\n== 2. 重复拣货确认必须被拒，且库存只扣一次 ==")
    before, _ = available_of(PRODUCT_ID)
    out_id = new_out_order(1, "PICK")
    expect_ok("分配库存", call("POST", "/outorder/wmsOutOrders/allocateStock", {"ids": out_id}))
    expect_ok("第一次拣货确认", call("POST", "/outorder/wmsOutOrders/confirmPick", {"id": out_id}))
    after_first, _ = available_of(PRODUCT_ID)
    expect_reject("第二次拣货确认应失败",
                  call("POST", "/outorder/wmsOutOrders/confirmPick", {"id": out_id}), "重复")
    after_second, _ = available_of(PRODUCT_ID)
    if after_first == after_second:
        print("  [OK]   重复调用没有再次扣库存（可用量保持 %d）" % after_second)
    else:
        print("  [FAIL] 重复调用把库存又扣了一次：%d -> %d" % (after_first, after_second))
        failures.append("重复拣货扣库存")
    print("  可用量变化：分配前 %d -> 拣货后 %d" % (before, after_first))


def case_cancel_release():
    print("\n== 3. 取消出库单必须释放占用 ==")
    before, before_alloc = available_of(PRODUCT_ID)
    out_id = new_out_order(2, "CANCEL")
    expect_ok("分配库存", call("POST", "/outorder/wmsOutOrders/allocateStock", {"ids": out_id}))
    allocated_now, alloc_sum = available_of(PRODUCT_ID)
    if allocated_now == before - 2 and alloc_sum == before_alloc + 2:
        print("  [OK]   分配后可用量 -2（%d -> %d），已分配 +2" % (before, allocated_now))
    else:
        print("  [FAIL] 分配占用量不对：可用 %d -> %d，已分配 %d -> %d"
              % (before, allocated_now, before_alloc, alloc_sum))
        failures.append("分配占用量")
    expect_ok("取消出库单", call("POST", "/outorder/wmsOutOrders/cancel", {"id": out_id}))
    after, alloc_after = available_of(PRODUCT_ID)
    if after == before and alloc_after == before_alloc:
        print("  [OK]   取消后可用量回到 %d，已分配回到 %d" % (after, alloc_after))
    else:
        print("  [FAIL] 取消后未释放：可用 %d（原 %d），已分配 %d（原 %d）"
              % (after, before, alloc_after, before_alloc))
        failures.append("取消释放")
    status = order_status(out_id)
    print("  出库单状态 = %s" % status)
    if status != "CANCELED":
        failures.append("取消状态")


def case_allocate_failed_release():
    print("\n== 4. 分配失败必须把占用退回去 ==")
    before, before_alloc = available_of(PRODUCT_ID)
    out_id = new_out_order(999999, "FAIL")
    resp = call("POST", "/outorder/wmsOutOrders/allocateStock", {"ids": out_id})
    expect_reject("要 999999 件必然分配失败", resp, "失败")
    after, alloc_after = available_of(PRODUCT_ID)
    if after == before and alloc_after == before_alloc:
        print("  [OK]   分配失败后可用量 %d、已分配 %d 均无变化（占用已退回）"
              % (after, alloc_after))
    else:
        print("  [FAIL] 分配失败后仍有占用残留：可用 %d（原 %d），已分配 %d（原 %d）"
              % (after, before, alloc_after, before_alloc))
        failures.append("分配失败释放")
    status = order_status(out_id)
    print("  出库单状态 = %s（应为 ALLOCATED_FAILED）" % status)
    if status != "ALLOCATED_FAILED":
        failures.append("失败状态")


def main():
    global BASE, PRODUCT_ID, WAREHOUSE_ID, OWNER_ID
    if len(sys.argv) > 1:
        BASE = sys.argv[1].rstrip("/")
    print("目标服务：%s" % BASE)
    if not login():
        return 1

    warehouse = first_record("/base/wmsWarehouses/list")
    owner = first_record("/goods/wmsCargoOwners/list")
    if not warehouse or not owner:
        print("!! 缺少仓库或货主主数据，先导入演示数据")
        return 1
    WAREHOUSE_ID = warehouse["id"]
    OWNER_ID = owner["id"]

    # 找一个有可用库存的商品，避免写死演示数据 id
    resp = call("GET", "/inventory/wmsInventory/list", {"pageNo": 1, "pageSize": 200})
    records = (resp.get("result") or {}).get("records") or []
    stock_rows = [r for r in records if (r.get("availableQuantity") or 0) >= 5]
    if not stock_rows:
        print("!! 没有可用量 >= 5 的库存行，先跑一遍 smoke_e2e.py 造数据")
        return 1
    stock_rows.sort(key=lambda r: r.get("availableQuantity") or 0, reverse=True)
    PRODUCT_ID = stock_rows[0]["productId"]
    print("使用商品 %s（可用 %s）" % (PRODUCT_ID, stock_rows[0].get("availableQuantity")))

    case_over_receive()
    case_double_pick()
    case_cancel_release()
    case_allocate_failed_release()

    print()
    if failures:
        print("!! 失败 %d 项：%s" % (len(failures), failures))
        return 1
    print("全部通过：超量收货 / 重复拣货 / 取消释放 / 分配失败释放")
    return 0


if __name__ == "__main__":
    sys.exit(main())

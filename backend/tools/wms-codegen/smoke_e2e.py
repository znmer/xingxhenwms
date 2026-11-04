#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
WMS 主链路端到端冒烟：入库闭环 + 出库闭环 + 库存增减核对。

相比早期版本，这里做了两件事：
  1. 自动登录（验证码从 Redis 读），不用再手动传 token；
  2. 仓库/货主/商品/储位全部从接口里发现，不再写死演示数据的 id，
     换个库也能直接跑。

用法：
    python smoke_e2e.py [base_url]

覆盖路径：
    入库单 新增 → 提交审核 → 审核通过 → 创建收货任务 → 收货 → 上架
    出库单 新增 → 提交审核 → 审核通过 → 分配库存 → 拣货确认
每一步都断言 success，并核对库存数量变化。
"""
import json
import sys
import time

import smoke_guardrails as api

IN_QTY = 10
OUT_QTY = 4

failures = []


def check(name, resp):
    ok = bool(resp.get("success"))
    print(("  [OK]   " if ok else "  [FAIL] ") + name + " -> " + str(resp.get("message")))
    if not ok:
        failures.append(name)
        print("         " + json.dumps(resp, ensure_ascii=False)[:400])
    return resp.get("result")


def stock_of(product_id, warehouse_id):
    """某商品在指定仓库的库存合计与分布"""
    resp = api.call("GET", "/inventory/wmsInventory/list", {"pageNo": 1, "pageSize": 500})
    records = (resp.get("result") or {}).get("records") or []
    total, available, detail = 0, 0, []
    for row in records:
        if row.get("productId") != product_id or row.get("warehouseId") != warehouse_id:
            continue
        total += row.get("stockQuantity") or 0
        available += row.get("availableQuantity") or 0
        detail.append((row.get("locationCode"), row.get("batchNumber"),
                       row.get("stockQuantity"), row.get("availableQuantity")))
    return total, available, detail


def pick_locations(warehouse_id):
    """找收货位与存储位；优先同仓库"""
    resp = api.call("GET", "/base/wmsStorageLocations/list", {"pageNo": 1, "pageSize": 200})
    records = (resp.get("result") or {}).get("records") or []
    same = [r for r in records if r.get("warehouseId") == warehouse_id]
    pool = same or records
    receiving = next((r for r in pool
                      if r.get("locationType") == "RECEIVING_LOC" and r.get("status") == "ACTIVE"), None)
    storage = next((r for r in pool
                    if r.get("locationType") == "STORAGE_LOC" and r.get("status") == "ACTIVE"), None)
    return receiving, storage


def main():
    if len(sys.argv) > 1:
        api.BASE = sys.argv[1].rstrip("/")
    print("目标服务：%s" % api.BASE)
    if not api.login():
        return 1

    warehouse = api.first_record("/base/wmsWarehouses/list")
    owner = api.first_record("/goods/wmsCargoOwners/list")
    if not warehouse or not owner:
        print("!! 缺少仓库或货主主数据，请先导入演示数据")
        return 1
    warehouse_id = warehouse["id"]
    owner_id = owner["id"]

    # 优先挑已有库存的商品，保证出库段能分配出去
    inv = api.call("GET", "/inventory/wmsInventory/list", {"pageNo": 1, "pageSize": 500})
    rows = (inv.get("result") or {}).get("records") or []
    rows = [r for r in rows if r.get("warehouseId") == warehouse_id]
    rows.sort(key=lambda r: (r.get("availableQuantity") or 0), reverse=True)
    if rows:
        product_id = rows[0]["productId"]
    else:
        product = api.first_record("/goods/wmsProducts/list")
        if not product:
            print("!! 没有商品主数据，无法冒烟")
            return 1
        product_id = product["id"]
    print("  使用仓库 %s / 货主 %s / 商品 %s" % (warehouse.get("warehouseName"), owner.get("ownerName"),
                                                product_id))

    receiving, storage = pick_locations(warehouse_id)
    if not receiving or not storage:
        print("!! 缺少 RECEIVING_LOC / STORAGE_LOC，无法走入库链路")
        return 1
    receiving_loc = receiving["locationCode"]
    storage_loc = storage["locationCode"]
    print("  收货位 %s / 存储位 %s" % (receiving_loc, storage_loc))

    batch = "SMOKE-B%d" % (int(time.time()) % 100000)

    print("\n== 1. 入库闭环 ==")
    before_total, before_available, before_detail = stock_of(product_id, warehouse_id)
    print("  期初库存 %d %s" % (before_total, before_detail))

    order = check("新增入库单", api.call("POST", "/inorder/wmsStockInOrders/add", body={
        "orderNumber": "ASN-SMOKE-%d" % int(time.time() * 1000 % 100000000),
        "orderType": "PURCHASE",
        "warehouseId": warehouse_id,
        "ownerId": owner_id,
        "status": "INITIAL",
        "remarks": "端到端冒烟",
    }))
    if not order:
        print("!! 建单失败，终止")
        return 1
    order_id = order["id"]

    item = check("新增入库明细", api.call("POST", "/inorder/wmsStockInOrderItems/add", body={
        "orderId": order_id,
        "productId": product_id,
        "expectedQuantity": IN_QTY,
        "receivedQuantity": 0,
        "shelvedQuantity": 0,
        "status": "INITIAL",
    }))
    item_id = item["id"]

    check("提交审核", api.call("POST", "/inorder/wmsStockInOrders/submitAudit", {"id": order_id}))
    check("审核通过", api.call("POST", "/inorder/wmsStockInOrders/audit",
                              body={"id": order_id, "status": "APPROVED"}))
    check("创建收货任务", api.call("POST", "/inorder/receiveTasks/add", {"orderIds": order_id}))

    tasks = api.call("GET", "/inorder/receiveTasks/list", {"pageNo": 1, "pageSize": 100})
    task_id = None
    for task in (tasks.get("result") or {}).get("records") or []:
        if task.get("stockInOrderId") == order_id:
            task_id = task.get("id")
            break
    print("  收货任务 id=%s" % task_id)

    check("收货确认(%d 件)" % IN_QTY, api.call("POST", "/inorder/receiveTasks/addRecords", body={
        "taskId": task_id,
        "stockInOrderId": order_id,
        "stockInOrderItemId": item_id,
        "productId": product_id,
        "execQuantity": IN_QTY,
        "batchNumber": batch,
        "targetLocationCode": receiving_loc,
    }))

    after_receive_total, _, after_receive_detail = stock_of(product_id, warehouse_id)
    print("  收货后库存 %d %s" % (after_receive_total, after_receive_detail))
    if after_receive_total != before_total + IN_QTY:
        print("  [FAIL] 收货后库存未按预期增加")
        failures.append("收货库存核对")
    else:
        print("  [OK]   收货后库存 +%d" % IN_QTY)

    check("上架确认", api.call("POST", "/inorder/putawayTasks/addRecords", body={
        "stockInOrderId": order_id,
        "stockInOrderItemId": item_id,
        "productId": product_id,
        "execQuantity": IN_QTY,
        "batchNumber": batch,
        "sourceLocationCode": receiving_loc,
        "targetLocationCode": storage_loc,
    }))

    order_now = check("查入库单", api.call("GET", "/inorder/wmsStockInOrders/queryById", {"id": order_id}))
    print("  入库单状态 = %s，已收 %s，已上架 %s"
          % (order_now.get("status"), order_now.get("totalReceivedQuantity"),
             order_now.get("totalShelvedQuantity")))
    if order_now.get("status") != "PUTAWAYED":
        print("  [FAIL] 入库单未流转到 PUTAWAYED")
        failures.append("入库单状态")
    else:
        print("  [OK]   入库单流转到 PUTAWAYED")

    print("\n== 2. 出库闭环 ==")
    total_before_out, _, detail_before_out = stock_of(product_id, warehouse_id)
    print("  出库前库存 %d %s" % (total_before_out, detail_before_out))

    out_order = check("新增出库单", api.call("POST", "/outorder/wmsOutOrders/add", body={
        "orderNo": "OUT-SMOKE-%d" % int(time.time() * 1000 % 100000000),
        "orderType": "SALE",
        "warehouseId": warehouse_id,
        "ownerId": owner_id,
        "status": "CREATED",
        "consignee": "冒烟测试",
        "contact": "13800000000",
    }))
    out_id = out_order["id"]

    check("新增出库明细", api.call("POST", "/outorder/wmsOutOrdersItems/add", body={
        "orderId": out_id,
        "skuId": product_id,
        "expectedQuantity": OUT_QTY,
        "allocatedQuantity": 0,
        "pickedQuantity": 0,
        "status": "CREATED",
    }))

    check("提交审核", api.call("POST", "/outorder/wmsOutOrders/submitAudit", {"id": out_id}))
    check("审核通过", api.call("POST", "/outorder/wmsOutOrders/audit",
                              body={"id": out_id, "status": "APPROVED"}))
    check("分配库存", api.call("POST", "/outorder/wmsOutOrders/allocateStock", {"ids": out_id}))

    allocations = api.call("GET", "/outorder/wmsOutOrders/queryWmsOutOrdersAllocationByMainId",
                           {"orderId": out_id})
    alloc_list = allocations.get("result") or []
    print("  分配明细 %d 条: %s" % (len(alloc_list),
                                   [(a.get("locationCode"), a.get("batchNumber"),
                                     a.get("allocatedQuantity")) for a in alloc_list]))
    if not alloc_list:
        failures.append("分配明细为空")

    order_out = check("查出库单", api.call("GET", "/outorder/wmsOutOrders/queryById", {"id": out_id}))
    print("  出库单状态 = %s" % order_out.get("status"))
    if order_out.get("status") != "ALLOCATED":
        failures.append("出库单未 ALLOCATED")

    check("拣货确认", api.call("POST", "/outorder/wmsOutOrders/confirmPick", {"id": out_id}))
    total_after_out, _, detail_after_out = stock_of(product_id, warehouse_id)
    print("  拣货后库存 %d %s" % (total_after_out, detail_after_out))
    if total_after_out != total_before_out - OUT_QTY:
        print("  [FAIL] 拣货后库存未按预期减少")
        failures.append("拣货库存核对")
    else:
        print("  [OK]   拣货后库存 -%d" % OUT_QTY)

    order_out2 = api.call("GET", "/outorder/wmsOutOrders/queryById", {"id": out_id})
    print("  出库单最终状态 = %s" % (order_out2.get("result") or {}).get("status"))

    print()
    if failures:
        print("!! 冒烟失败 %d 项: %s" % (len(failures), failures))
        return 1
    print("全部通过：入库闭环 + 出库闭环 + 库存增减核对")
    return 0


if __name__ == "__main__":
    sys.exit(main())

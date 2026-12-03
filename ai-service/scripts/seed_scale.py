"""造数：把现有演示库灌到"能看出趋势"的量级。

为什么必须造数：
    原始演示数据只有 7 个 SKU、34 行库存、52 张出库单。
    在这种数据上问「Top10 SKU」「周环比」得到的答案全是平凡解，
    评测集等于在测「能不能返回 7 行」，测不出任何真实能力。

造数必须满足的约束（否则系统自己会矛盾）：
    1. 库存不变式：stock_quantity = allocated_quantity + available_quantity
    2. 流水可对账：每个库存行的 SUM(change_quantity) 等于当前 stock_quantity
    3. 状态与动作一致：SHIPPED 的单必有 actual_ship_time；ALLOCATED 的单必有分配行
    4. 所有合成数据带 SIM 标记，--clean 可一键回滚

用法：
    python scripts/seed_scale.py --days 90 --orders 8000 --products 300
    python scripts/seed_scale.py --clean          # 只删合成数据
"""

from __future__ import annotations

import argparse
import random
import time
from datetime import datetime, timedelta

import pymysql
from pymysql.cursors import DictCursor

DB = dict(host="127.0.0.1", port=3306, user="root", password="123456", database="xingchenwms",
          charset="utf8mb4", cursorclass=DictCursor, autocommit=False)

SIM = "SIM"
NOW = datetime.now()
_id_seq = 1970000000000000000


def nid() -> str:
    global _id_seq
    _id_seq += 1
    return str(_id_seq)


def ts(dt: datetime) -> str:
    return dt.strftime("%Y-%m-%d %H:%M:%S")


def rand_time(days_ago_max: int, days: int) -> datetime:
    """在 [今天-days, 今天-days_ago_max] 里随机取一个工作时段的时间。"""
    d = days - random.randint(0, days_ago_max)
    base = NOW - timedelta(days=d)
    return base.replace(
        hour=random.randint(8, 21), minute=random.randint(0, 59), second=random.randint(0, 59),
        microsecond=0,
    )


# ------------------------------------------------------------------ 清理
def clean(conn):
    cur = conn.cursor()
    print("清理 SIM 合成数据 ...")
    steps = [
        ("wms_shipment_detail", "SELECT id FROM wms_shipment WHERE shipment_no LIKE 'SIM%'", "shipment_id"),
        ("wms_shipment", "shipment_no LIKE 'SIM%'", None),
        ("wms_wave_sku_summary", "SELECT id FROM wms_wave_master WHERE wave_no LIKE 'SIM%'", "wave_id"),
        ("wms_wave_master", "wave_no LIKE 'SIM%'", None),
        ("wms_tasks_records", "task_number LIKE 'SIM%'", None),
        ("wms_tasks", "task_number LIKE 'SIM%'", None),
        ("wms_shortage_registration", "source_location_code LIKE 'SIM%' OR process_remark LIKE '%SIM%'", None),
        ("wms_out_orders_allocation", "SELECT id FROM wms_out_orders WHERE order_no LIKE 'SIM%'", "order_id"),
        ("wms_out_orders_items", "SELECT id FROM wms_out_orders WHERE order_no LIKE 'SIM%'", "order_id"),
        ("wms_out_orders", "order_no LIKE 'SIM%'", None),
        ("wms_stock_in_order_items", "SELECT id FROM wms_stock_in_orders WHERE order_number LIKE 'SIM%'", "order_id"),
        ("wms_stock_in_orders", "order_number LIKE 'SIM%'", None),
        ("wms_inventory_trans", "remarks LIKE 'SIM%'", None),
        ("wms_inventory", "location_code LIKE 'SIM%'", None),
        ("wms_iot_alert_log", "device_code LIKE 'SIM%'", None),
        ("wms_products", "product_code LIKE 'SIM%'", None),
        ("wms_products_batchnum", "batch_number LIKE 'SIM%'", None),
        ("wms_storage_locations", "location_code LIKE 'SIM%'", None),
        ("wms_storage_zones", "zone_code LIKE 'SIM%'", None),
        ("wms_warehouses", "warehouse_code LIKE 'SIM%'", None),
        ("wms_cargo_owners", "owner_code LIKE 'SIM%'", None),
    ]
    for table, cond, sub in steps:
        if sub:
            sql = f"DELETE FROM {table} WHERE {sub} IN ({cond})"
        else:
            sql = f"DELETE FROM {table} WHERE {cond}"
        try:
            n = cur.execute(sql)
            print(f"  {table}: {n}")
        except Exception as e:
            print(f"  !! {table}: {e}")
    conn.commit()


# ------------------------------------------------------------------ 造数
def seed(conn, days: int, n_orders: int, n_products: int):
    cur = conn.cursor()
    t0 = time.time()

    # ---------- 货主 / 仓库 / 库区 / 储位 ----------
    owners = []
    for i, name in enumerate(["SIM华东供应链", "SIM优选贸易", "SIM跨境直邮"], 1):
        oid = nid()
        owners.append({"id": oid, "name": name, "code": f"{SIM}-OWN-{i:02d}"})
        cur.execute(
            "INSERT INTO wms_cargo_owners(id,owner_code,owner_name,country,city,status,create_time,create_by) "
            "VALUES (%s,%s,%s,'中国','上海','1',%s,'seed')",
            (oid, f"{SIM}-OWN-{i:02d}", name, ts(NOW - timedelta(days=days + 30))),
        )

    warehouses, zones, locations = [], [], []
    for i, wname in enumerate(["SIM华东仓", "SIM华北仓"], 1):
        wid = nid()
        warehouses.append({"id": wid, "name": wname, "code": f"{SIM}-WH-{i:02d}"})
        cur.execute(
            "INSERT INTO wms_warehouses(id,warehouse_code,warehouse_name,warehouse_attr,status,create_time,create_by) "
            "VALUES (%s,%s,%s,'自营','1',%s,'seed')",
            (wid, f"{SIM}-WH-{i:02d}", wname, ts(NOW - timedelta(days=days + 20))),
        )
        for z in range(1, 3):
            zid = nid()
            zones.append({"id": zid, "warehouse_id": wid, "code": f"{SIM}{i}{z:02d}"})
            cur.execute(
                "INSERT INTO wms_storage_zones(id,zone_code,zone_name,zone_type,status,is_sellable,warehouse_id,create_time,create_by) "
                "VALUES (%s,%s,%s,'存储区','1','1',%s,%s,'seed')",
                (zid, f"{SIM}{i}{z:02d}", f"{wname}-存储区{z}", wid, ts(NOW - timedelta(days=days + 20))),
            )
            for a in range(1, 6):        # 巷道
                for r in range(1, 5):    # 排
                    code = f"{SIM}{i}{z:02d}-{a:02d}-{r:02d}-01"
                    lid = nid()
                    locations.append({
                        "id": lid, "code": code, "warehouse_id": wid, "zone_id": zid,
                        "aisle": a, "rank": r, "line": 1, "layer": 1,
                    })
                    cur.execute(
                        "INSERT INTO wms_storage_locations"
                        "(id,location_code,location_category,location_type,status,zone_id,"
                        "location_aisle,location_line,location_rank,location_layer,"
                        "location_capacity,load_capacity,is_sellable,warehouse_id,create_time,create_by) "
                        "VALUES (%s,%s,'存储','拣货位','1',%s,%s,1,%s,1,500,300,'1',%s,%s,'seed')",
                        (lid, code, zid, a, r, wid, ts(NOW - timedelta(days=days + 20))),
                    )

    # ---------- 商品 ----------
    products = []
    cats = ["SIM日用", "SIM食品", "SIM数码", "SIM服饰"]
    for i in range(1, n_products + 1):
        pid = nid()
        owner = owners[i % len(owners)]
        expiry = i % 5 == 0
        products.append({"id": pid, "code": f"{SIM}-SKU-{i:04d}", "name": f"SIM商品{i:03d}",
                         "owner_id": owner["id"], "expiry": expiry})
        cur.execute(
            "INSERT INTO wms_products"
            "(id,product_name,owner_id,product_code,product_barcode,width,length,height,volume,"
            "gross_weight,net_weight,unit,is_expiry_controlled,shelf_life,status,create_time,create_by) "
            "VALUES (%s,%s,%s,%s,%s,20,30,15,9000,0.5,0.45,'件',%s,%s,'1',%s,'seed')",
            (pid, f"SIM商品{i:03d}", owner["id"], f"{SIM}-SKU-{i:04d}",
             f"69{i:011d}", "1" if expiry else "0", 365 if expiry else None,
             ts(NOW - timedelta(days=days + 15))),
        )

    # ---------- 库存（每 SKU 每仓 1-2 个批次）----------
    inventory = []
    for p in products:
        for wh in warehouses:
            for _ in range(random.randint(1, 2)):
                loc = random.choice([l for l in locations if l["warehouse_id"] == wh["id"]])
                stock = random.randint(20, 400)
                batch = (NOW - timedelta(days=random.randint(1, 200))).strftime("%Y%m%d") if p["expiry"] else f"{SIM}B{random.randint(1000,9999)}"
                expiry_date = (NOW + timedelta(days=random.randint(-10, 300))).strftime("%Y-%m-%d") if p["expiry"] else None
                inv = {
                    "id": nid(), "product_id": p["id"], "location_code": loc["code"],
                    "warehouse_id": wh["id"], "owner_id": p["owner_id"],
                    "batch": batch, "expiry": expiry_date, "stock": stock,
                    "allocated": 0, "trans": 0,
                    "stock_in_time": NOW - timedelta(days=random.randint(1, days)),
                    "sellable": "1" if random.random() > 0.06 else "0",
                }
                inventory.append(inv)
                inv["trans"] = stock
                cur.execute(
                    "INSERT INTO wms_inventory"
                    "(id,product_id,location_code,container_code,stock_quantity,allocated_quantity,"
                    "available_quantity,batch_number,stock_in_time,expiry_date,owner_id,is_sellable,"
                    "warehouse_id,create_time,create_by) "
                    "VALUES (%s,%s,%s,%s,%s,0,%s,%s,%s,%s,%s,%s,%s,%s,'seed')",
                    (inv["id"], inv["product_id"], inv["location_code"], f"{SIM}C{random.randint(1,999):03d}",
                     stock, stock, batch, ts(inv["stock_in_time"]), expiry_date,
                     inv["owner_id"], inv["sellable"], wh["id"], ts(inv["stock_in_time"])),
                )
                cur.execute(
                    "INSERT INTO wms_inventory_trans"
                    "(id,product_id,location_code,container_code,change_quantity,transaction_type,"
                    "reference_number,remarks,transaction_time,batch_number,create_time,create_by) "
                    "VALUES (%s,%s,%s,NULL,%s,'RECEIVING',%s,'SIM 初始入库',%s,%s,%s,'seed')",
                    (nid(), inv["product_id"], inv["location_code"], stock,
                     f"{SIM}INIT", ts(inv["stock_in_time"]), batch, ts(inv["stock_in_time"])),
                )

    # ---------- 入库单 ----------
    n_inbound = max(200, n_orders // 4)
    for i in range(n_inbound):
        sid = nid()
        wh = random.choice(warehouses)
        owner = random.choice(owners)
        created = rand_time(days, days)
        status = random.choices(
            ["CLOSED", "PUTAWAYED", "RECEIVED", "RECEIVING", "APPROVED"],
            weights=[55, 20, 10, 8, 7],
        )[0]
        items = random.sample([p for p in products if p["owner_id"] == owner["id"]],
                              k=min(random.randint(2, 6), n_products // 3))
        total_expected = 0
        total_received = 0
        total_shelved = 0
        for p in items:
            expected = random.randint(20, 200)
            recv = expected if status in ("CLOSED", "PUTAWAYED", "RECEIVED") else (
                int(expected * random.uniform(0.6, 1.0)) if status == "RECEIVING" else 0
            )
            shelved = recv if status in ("CLOSED", "PUTAWAYED") else 0
            total_expected += expected
            total_received += recv
            total_shelved += shelved
            cur.execute(
                "INSERT INTO wms_stock_in_order_items"
                "(id,order_id,product_id,expected_quantity,received_quantity,shelved_quantity,"
                "defective_quantity,status,create_time,create_by) VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,'seed')",
                (nid(), sid, p["id"], expected, recv, shelved,
                 random.choice([0, 0, 0, 0, 1, 2]), "RECEIVED" if recv else "INITIAL",
                 ts(created)),
            )
        cur.execute(
            "INSERT INTO wms_stock_in_orders"
            "(id,order_number,order_type,source_number,owner_id,expected_arrival_time,status,remarks,"
            "total_expected_quantity,total_received_quantity,total_shelved_quantity,"
            "total_defective_quantity,warehouse_id,create_time,create_by) "
            "VALUES (%s,%s,'NORMAL',%s,%s,%s,%s,'SIM 合成入库单',%s,%s,%s,0,%s,%s,'seed')",
            (sid, f"{SIM}IN{i:06d}", f"{SIM}PO{i:06d}", owner["id"],
             ts(created + timedelta(days=1)), status, total_expected, total_received,
             total_shelved, wh["id"], ts(created)),
        )

    # ---------- 波次 ----------
    waves = []
    for i in range(max(60, n_orders // 60)):
        wid = nid()
        wh = random.choice(warehouses)
        owner = random.choice(owners)
        created = rand_time(days, days)
        status = random.choices(["SHIPPED", "PICKED", "PICKING", "CREATED"], weights=[60, 15, 15, 10])[0]
        waves.append({"id": wid, "warehouse_id": wh["id"], "owner_id": owner["id"],
                      "created": created, "status": status})
        cur.execute(
            "INSERT INTO wms_wave_master"
            "(id,wave_no,warehouse_id,zone_id,wave_rule_id,total_orders,total_items,status,remark,"
            "total_skus,picked_quantity,sorting_quantity,sorting_order_quantity,create_time,create_by) "
            "VALUES (%s,%s,%s,%s,%s,0,0,%s,'SIM 合成波次',0,0,0,0,%s,'seed')",
            (wid, f"{SIM}WV{i:06d}", wh["id"], zones[0]["id"],
             random.choice([None, nid()]), status, ts(created)),
        )

    # ---------- 出库单 + 明细 + 分配 + 任务 + 包裹 ----------
    owner_products = {o["id"]: [p for p in products if p["owner_id"] == o["id"]] for o in owners}
    order_counter = {o["id"]: 0 for o in owners}
    shipment_n = 0
    for i in range(n_orders):
        oid = nid()
        owner = random.choice(owners)
        wh = random.choice(warehouses)
        created = rand_time(days, days)
        status = random.choices(
            ["SHIPPED", "PACKED", "PICKED", "PICKING", "ALLOCATED", "ALLOCATED_FAILED", "CREATED", "CANCELED"],
            weights=[72, 4, 3, 4, 3, 2, 9, 3],
        )[0]
        wave = random.choice(waves) if status in ("SHIPPED", "PICKED", "PICKING") else None
        skus = random.sample(owner_products[owner["id"]], k=min(random.randint(1, 4), max(1, len(owner_products[owner["id"]]) // 2)))
        total_qty = 0
        items = []
        for p in skus:
            qty = random.randint(1, 8)
            total_qty += qty
            items.append({"id": nid(), "sku": p["id"], "qty": qty})

        expected_ship = created + timedelta(hours=random.choice([24, 48, 72]))
        actual_ship = None
        if status == "SHIPPED":
            # 85% 准时，15% 超时
            actual_ship = expected_ship + timedelta(hours=random.choice([-6, -2, 1, 4, 12])) \
                if random.random() < 0.85 else expected_ship + timedelta(hours=random.randint(12, 72))

        order_counter[owner["id"]] += 1
        cur.execute(
            "INSERT INTO wms_out_orders"
            "(id,order_no,order_type,order_source,order_source_no,warehouse_id,owner_id,"
            "expected_ship_time,actual_ship_time,total_quantity,total_sku,total_weight,total_volume,"
            "carrier_code,consignee,shipping_address,contact,status,remark,wave_id,"
            "shipping_province,shipping_city,create_time,create_by) "
            "VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,'SIM 合成出库单',%s,%s,%s,%s,'seed')",
            (oid, f"{SIM}OUT{i:07d}", random.choice(["NORMAL", "SALE", "URGENT"]),
             random.choice(["OMS", "WMS", "MANUAL"]), f"{SIM}SO{i:07d}",
             wh["id"], owner["id"], ts(expected_ship), ts(actual_ship) if actual_ship else None,
             total_qty, len(items), round(total_qty * 0.5, 2), round(total_qty * 9000, 1),
             random.choice(["SF", "JD", "ZTO", "YTO"]), f"收件人{i % 50}",
             random.choice(["上海市浦东新区", "北京市朝阳区", "杭州市西湖区"]), f"138{i:08d}",
             status, wave["id"] if wave else None,
             random.choice(["上海", "北京", "浙江"]), random.choice(["上海", "北京", "杭州"]),
             ts(created)),
        )

        for it in items:
            picked = it["qty"] if status in ("SHIPPED", "PACKED", "PICKED") else 0
            allocated = it["qty"] if status in ("SHIPPED", "PACKED", "PICKED", "PICKING", "ALLOCATED") else 0
            cur.execute(
                "INSERT INTO wms_out_orders_items"
                "(id,order_id,sku_id,expected_quantity,allocated_quantity,picked_quantity,"
                "packed_quantity,batch_number,status,create_time,create_by) "
                "VALUES (%s,%s,%s,%s,%s,%s,%s,NULL,%s,%s,'seed')",
                (it["id"], oid, it["sku"], it["qty"], allocated, picked,
                 picked if status in ("SHIPPED", "PACKED") else 0,
                 "PICKED" if picked else ("ALLOCATED" if allocated else "CREATED"), ts(created)),
            )

        # 分配行：只有已分配/拣货/发货的单才有
        if status in ("SHIPPED", "PICKED", "PICKING", "PACKED", "ALLOCATED"):
            for it in items:
                cand = [inv for inv in inventory
                        if inv["product_id"] == it["sku"] and inv["warehouse_id"] == wh["id"]]
                if not cand:
                    continue
                inv = random.choice(cand)
                take = min(it["qty"], max(inv["stock"] - inv["allocated"], 0))
                if take <= 0:
                    continue
                if status in ("SHIPPED", "PICKED", "PACKED"):
                    # 已拣：实物扣减 + 流水
                    inv["stock"] -= take
                    inv["trans"] -= take
                    cur.execute(
                        "INSERT INTO wms_inventory_trans"
                        "(id,product_id,location_code,change_quantity,transaction_type,reference_number,"
                        "remarks,transaction_time,batch_number,create_time,create_by) "
                        "VALUES (%s,%s,%s,%s,'PICKING',%s,'SIM 拣货扣减',%s,%s,%s,'seed')",
                        (nid(), inv["product_id"], inv["location_code"], -take,
                         f"{SIM}OUT{i:07d}", ts(actual_ship or created + timedelta(hours=8)),
                         inv["batch"], ts(actual_ship or created + timedelta(hours=8))),
                    )
                else:
                    # 未拣：只占可用量
                    inv["allocated"] += take
                cur.execute(
                    "INSERT INTO wms_out_orders_allocation"
                    "(id,order_id,order_item_id,sku_id,location_code,batch_number,container_code,"
                    "allocated_quantity,picked_quantity,inventory_id,status,create_time,create_by) "
                    "VALUES (%s,%s,%s,%s,%s,%s,NULL,%s,%s,%s,%s,%s,'seed')",
                    (nid(), oid, it["id"], it["sku"], inv["location_code"], inv["batch"],
                     take, take if status in ("SHIPPED", "PICKED", "PACKED") else 0,
                     inv["id"], "PICKED" if status in ("SHIPPED", "PICKED", "PACKED") else "ALLOCATED",
                     ts(created + timedelta(hours=2))),
                )

                # 拣货任务 + 作业记录
                if status in ("SHIPPED", "PICKED"):
                    tnum = f"{SIM}TK{i:07d}{random.randint(10,99)}"
                    tid = nid()
                    cur.execute(
                        "INSERT INTO wms_tasks"
                        "(id,task_number,task_type,task_status,product_id,quantity,completed_quantity,"
                        "source_location_code,operator,operation_time,completed_at,out_order_id,"
                        "wave_order_id,source_warehouse_id,create_time,create_by) "
                        "VALUES (%s,%s,'PICKING_TASK','COMPLETED',%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,'seed')",
                        (tid, tnum, it["sku"], take, take, inv["location_code"],
                         random.choice(["张伟", "李娜", "王强", "赵敏", "陈刚"]),
                         ts(created + timedelta(hours=6)), ts(created + timedelta(hours=7)),
                         oid, wave["id"] if wave else None, wh["id"], ts(created)),
                    )
                    cur.execute(
                        "INSERT INTO wms_tasks_records"
                        "(id,task_number,task_type,product_id,exec_quantity,source_location_code,"
                        "operator,operation_time,inventory_attribute,task_id,out_order_id,"
                        "source_warehouse_id,create_time,create_by) "
                        "VALUES (%s,%s,'PICKING_TASK',%s,%s,%s,%s,%s,'可售',%s,%s,%s,%s,'seed')",
                        (nid(), tnum, it["sku"], take, inv["location_code"], "张伟",
                         ts(created + timedelta(hours=7)), tid, oid, wh["id"], ts(created)),
                    )

        # 包裹
        if status == "SHIPPED":
            shipment_n += 1
            shid = nid()
            cur.execute(
                "INSERT INTO wms_shipment"
                "(id,shipment_no,order_id,wave_id,shipment_type,carrier_id,tracking_no,total_weight,"
                "weight_unit,package_count,to_address,status,actual_departure,create_time,create_by) "
                "VALUES (%s,%s,%s,%s,'出库包裹',NULL,%s,%s,'kg',1,%s,'SHIPPED',%s,%s,'seed')",
                (shid, f"{SIM}PKG{shipment_n:07d}", oid, wave["id"] if wave else None,
                 f"{SIM}TRK{shipment_n:07d}", round(total_qty * 0.5, 2),
                 "上海市浦东新区", ts(actual_ship), ts(created)),
            )
            for it in items:
                cur.execute(
                    "INSERT INTO wms_shipment_detail"
                    "(id,shipment_id,order_id,order_item_id,sku_id,quantity,create_time,create_by) "
                    "VALUES (%s,%s,%s,%s,%s,%s,%s,'seed')",
                    (nid(), shid, oid, it["id"], it["sku"], it["qty"], ts(created)),
                )

    # ---------- 缺货登记 ----------
    for i in range(max(80, n_orders // 60)):
        inv = random.choice(inventory)
        cur.execute(
            "INSERT INTO wms_shortage_registration"
            "(id,wave_id,wave_sku_summary_id,task_id,product_id,source_location_code,batch_number,"
            "shortage_quantity,status,process_method,processor,process_time,process_remark,create_time,create_by) "
            "VALUES (%s,NULL,NULL,NULL,%s,%s,%s,%s,%s,%s,'调度员',%s,'SIM 缺货登记',%s,'seed')",
            (nid(), inv["product_id"], inv["location_code"], inv["batch"],
             random.randint(1, 12), random.choice(["待处理", "已处理"]),
             random.choice(["补拣", "拆单", "取消"]),
             ts(rand_time(days, days)), ts(rand_time(days, days))),
        )

    # ---------- IoT 告警 ----------
    for i in range(max(60, n_orders // 80)):
        t = rand_time(days, days)
        cur.execute(
            "INSERT INTO wms_iot_alert_log"
            "(id,rule_id,rule_name,rule_info,alert_level,device_code,device_name,alert_data,"
            "process_status,alert_time,warehouse_name,create_time,create_by) "
            "VALUES (%s,NULL,%s,'SIM',%s,%s,%s,%s,%s,%s,%s,%s,'seed')",
            (nid(), random.choice(["温度超限", "湿度超限", "设备离线"]),
             random.choice(["一般", "严重", "提示"]), f"{SIM}DEV{i:04d}",
             f"SIM温湿度传感器{i:03d}", random.randint(20, 40),
             random.choice(["已处理", "未处理"]), ts(t), random.choice([w["name"] for w in warehouses]), ts(t)),
        )

    # ---------- 回填库存的 allocated / available ----------
    print("回填库存三段量 ...")
    for inv in inventory:
        available = max(inv["stock"] - inv["allocated"], 0)
        cur.execute(
            "UPDATE wms_inventory SET stock_quantity=%s, allocated_quantity=%s, available_quantity=%s WHERE id=%s",
            (inv["stock"], inv["allocated"], available, inv["id"]),
        )

    conn.commit()
    print(f"完成，用时 {time.time() - t0:.1f}s")
    return inventory


def verify(conn):
    cur = conn.cursor()
    print("\n=== 数据校验 ===")
    checks = [
        ("库存入式不成立的行数",
         "SELECT COUNT(*) c FROM wms_inventory WHERE stock_quantity <> allocated_quantity + available_quantity"),
        ("负可用库存行数", "SELECT COUNT(*) c FROM wms_inventory WHERE available_quantity < 0"),
        ("已发货但无发货时间",
         "SELECT COUNT(*) c FROM wms_out_orders WHERE status='SHIPPED' AND actual_ship_time IS NULL"),
        ("未发货但有发货时间",
         "SELECT COUNT(*) c FROM wms_out_orders WHERE status<>'SHIPPED' AND actual_ship_time IS NOT NULL"),
        ("流水无法对账的库存行数",
         """SELECT COUNT(*) c FROM wms_inventory i
            LEFT JOIN (SELECT product_id, location_code, batch_number, SUM(change_quantity) s
                       FROM wms_inventory_trans GROUP BY 1,2,3) t
              ON t.product_id=i.product_id AND t.location_code=i.location_code
             AND (t.batch_number=i.batch_number OR (t.batch_number IS NULL AND i.batch_number IS NULL))
            WHERE COALESCE(t.s,0) <> i.stock_quantity"""),
    ]
    for label, sql in checks:
        cur.execute(sql)
        print(f"  {label}: {cur.fetchone()['c']}")
    for t in ["wms_inventory", "wms_out_orders", "wms_out_orders_items", "wms_inventory_trans",
              "wms_stock_in_orders", "wms_wave_master", "wms_tasks", "wms_shipment"]:
        cur.execute(f"SELECT COUNT(*) c FROM {t}")
        print(f"  {t}: {cur.fetchone()['c']} 行")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--days", type=int, default=90)
    ap.add_argument("--orders", type=int, default=8000)
    ap.add_argument("--products", type=int, default=300)
    ap.add_argument("--clean", action="store_true")
    ap.add_argument("--verify-only", action="store_true")
    args = ap.parse_args()

    random.seed(20261201)
    conn = pymysql.connect(**DB)
    try:
        if args.clean:
            clean(conn)
            verify(conn)
            return
        if args.verify_only:
            verify(conn)
            return
        seed(conn, args.days, args.orders, args.products)
        verify(conn)
    finally:
        conn.close()


if __name__ == "__main__":
    main()

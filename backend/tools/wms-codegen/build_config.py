#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
从 DDL 反推 config.json（32 张 wms 表 -> 实体/模块/前端路径/字典）

只做一次性的配置骨架生成，人工可再调；重跑会覆盖 config.json。
"""
import json
import os
import re

BASE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(BASE, "..", ".."))
SQL_PATH = os.path.join(ROOT, "db", "xingchenwms-20251114.sql")

# 表 -> (实体, 模块目录, 前端路径, 中文名)
TABLE_MAP = {
    "wms_warehouses": ("WmsWarehouses", "base/warehouse", "/base/wmsWarehouses", "仓库"),
    "wms_storage_zones": ("WmsStorageZones", "base/zone", "/base/wmsStorageZones", "库区"),
    "wms_storage_locations": ("WmsStorageLocations", "base/location", "/base/wmsStorageLocations", "储位"),
    "wms_cargo_owners": ("WmsCargoOwners", "base/owner", "/base/wmsCargoOwners", "货主"),
    "wms_carrier": ("WmsCarrier", "base/carrier", "/base/wmsCarrier", "承运商"),
    "wms_product_categories": ("WmsProductCategories", "base/product", "/base/wmsProductCategories", "商品分类"),
    "wms_product_brand": ("WmsProductBrand", "base/product", "/base/wmsProductBrand", "商品品牌"),
    "wms_products": ("WmsProducts", "base/product", "/base/wmsProducts", "商品"),
    "wms_products_batchnum": ("WmsProductsBatchnum", "base/product", "/base/wmsProductsBatchnum", "商品批次"),
    "wms_product_images": ("WmsProductImages", "base/product", "/base/wmsProductImages", "商品图片"),
    "wms_packaging_material": ("WmsPackagingMaterial", "base/material", "/base/wmsPackagingMaterial", "包装耗材"),
    "wms_stock_in_orders": ("WmsStockInOrders", "inorder", "/inorder/wmsStockInOrders", "入库单"),
    "wms_stock_in_order_items": ("WmsStockInOrderItems", "inorder", "/inorder/wmsStockInOrderItems", "入库单明细"),
    "wms_tasks": ("WmsTasks", "wmstask", "/wmstask/wmsTasks", "作业任务"),
    "wms_tasks_records": ("WmsTasksRecords", "wmstask", "/wmstask/wmsTasksRecords", "作业记录"),
    "wms_inventory": ("WmsInventory", "inventory", "/inventory/wmsInventory", "库存"),
    "wms_inventory_trans": ("WmsInventoryTrans", "inventory", "/inventory/wmsInventoryTrans", "库存流水"),
    "wms_out_orders": ("WmsOutOrders", "outorder", "/outorder/wmsOutOrders", "出库单"),
    "wms_out_orders_items": ("WmsOutOrdersItems", "outorder", "/outorder/wmsOutOrdersItems", "出库单明细"),
    "wms_out_orders_allocation": ("WmsOutOrdersAllocation", "outorder", "/outorder/wmsOutOrdersAllocation", "出库分配明细"),
    "wms_shipment": ("WmsShipment", "shipment", "/shipment/wmsShipment", "发运单"),
    "wms_shipment_detail": ("WmsShipmentDetail", "shipment", "/shipment/wmsShipmentDetail", "发运明细"),
    "wms_wave_master": ("WmsWaveMaster", "wave", "/wave/wmsWaveMaster", "波次"),
    "wms_wave_strategy": ("WmsWaveStrategy", "wave", "/wave/waveStrategy", "波次策略"),
    "wms_wave_sku_summary": ("WmsWaveSkuSummary", "wave", "/wave/wmsWaveSkuSummary", "波次SKU汇总"),
    "wms_shortage_registration": ("WmsShortageRegistration", "wave", "/wave/wmsShortageRegistration", "缺货登记"),
    "wms_iot_device": ("WmsIotDevice", "iot/device", "/iot/manage/device", "IoT设备"),
    "wms_iot_alert_log": ("WmsIotAlertLog", "iot/alert", "/iot/manage/alertLog", "IoT告警日志"),
    "wms_iot_alert_rule": ("WmsIotAlertRule", "iot/alert", "/iot/manage/alertRule", "IoT告警规则"),
    "wms_iot_monitor_config": ("WmsIotMonitorConfig", "iot/monitor", "/iot/manage/monitor", "IoT监控配置"),
    "wms_iot_product": ("WmsIotProduct", "iot/product", "/iot/manage/product", "IoT产品"),
    "wms_iot_product_model": ("WmsIotProductModel", "iot/model", "/iot/manage/model", "IoT物模型"),
}

# 字段名与字典码不相等时的显式覆盖
DICT_OVERRIDE = {
    "status": "wms_status",
    "is_sellable": "yn",
    "is_default": "yn",
    "is_deleted": "yn",
    "is_urgent": "yn",
    "is_enable": "yn",
    "enabled": "yn",
    "del_flag": "del_flag",
    "priority": "priority",
    "alert_level": "alert_level_dict",
    "device_status": "device_status_dict",
    "network_mode": "network_mode",
    "material_type": "material_type",
    "receiving_type": "receiving_type",
    "log_type": "log_type",
    "operate_type": "operate_type",
    "transaction_type": "inventory_transaction_type",
    "inventory_attribute": "inventory_attribute",
    "location_category": "location_category",
    "zone_type": "zone_type",
    "warehouse_attr": "warehouse_attr",
    "out_order_type": "out_order_type",
    "out_order_source": "out_order_source",
    "asn_type": "asn_type",
    "shipment_type": "shipment_type",
    "task_type": "task_type",
    "urgent_level": "urgent_level",
    "model_type": "model_type_dict",
}

COL_RE = re.compile(r"^\s*`(?P<name>\w+)`\s+(?P<type>[a-zA-Z]+)")


def main():
    text = open(SQL_PATH, encoding="utf-8", errors="ignore").read()
    tables = {}
    for m in re.finditer(r"CREATE TABLE `(\w+)` \((.*?)\n\) ENGINE", text, re.S):
        cols = []
        for line in m.group(2).split("\n"):
            cm = COL_RE.match(line)
            if cm and cm.group("name").upper() not in ("PRIMARY", "KEY", "UNIQUE", "INDEX"):
                cols.append(cm.group("name"))
        tables[m.group(1)] = cols

    cfg = {}
    missing = []
    for table, (entity, module, path, title) in TABLE_MAP.items():
        if table not in tables:
            missing.append(table)
            continue
        dicts = {}
        for col in tables[table]:
            if col in DICT_OVERRIDE:
                dicts[_camel(col)] = DICT_OVERRIDE[col]
        cfg[table] = {
            "enabled": True,
            "module": module,
            "entity": entity,
            "title": title,
            "path": path,
            "dicts": dicts,
        }
    out = os.path.join(BASE, "config.json")
    # 保留上一版里人工补充的键（extra_fields / view_only_fields 等）
    if os.path.exists(out):
        old = json.load(open(out, encoding="utf-8"))
        for table, c in cfg.items():
            for k in ("extra_fields", "view_only_fields"):
                if k in old.get(table, {}):
                    c[k] = old[table][k]
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        json.dump(cfg, f, ensure_ascii=False, indent=2)
    print("config.json: %d tables" % len(cfg))
    if missing:
        print("DDL 中缺失:", missing)
    not_mapped = [t for t in tables if t not in TABLE_MAP]
    if not_mapped:
        print("未映射的表:", not_mapped)


def _camel(name):
    parts = name.split("_")
    return parts[0] + "".join(p[:1].upper() + p[1:] for p in parts[1:])


if __name__ == "__main__":
    main()

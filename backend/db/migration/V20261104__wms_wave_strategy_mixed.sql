-- ----------------------------------------------------------------------------
-- 补一条「混合品项」兜底波次策略
--
-- 背景：库里原有的 4 条策略（SISQ / SIFQ_2 / SIW / EOW）要求 max_sku_items=1，
-- 也就是只能组「单 SKU」波次。只要有任意一张出库单含 2 个以上 SKU，
-- 所有策略都不命中，波次引擎就会一直走兜底分支——功能写了但永远演示不到。
--
-- 这条策略不改变原有业务口径，只是让多品项场景也有明确的阈值可依：
--   订单 1~200 张、SKU 品项 1~50 种、总件数 1~100000 件，
--   优先级 900（排在所有单 SKU 策略之后），仅在前面都不命中时才生效。
--
-- 执行：mysql -uroot -p xingchenwms < V20261104__wms_wave_strategy_mixed.sql
-- ----------------------------------------------------------------------------

INSERT INTO `wms_wave_strategy`
(`id`, `strategy_name`, `strategy_code`, `priority`,
 `min_order_count`, `max_order_count`,
 `min_sku_items`, `max_sku_items`,
 `min_sku_quantity`, `max_sku_quantity`,
 `is_auto_execute`, `group_by_owner`, `group_by_carrier`,
 `storage_area_code`, `max_storage_areas`,
 `min_sku_per_order`, `max_sku_per_order`,
 `is_enabled`, `tenant_id`, `create_time`, `update_time`)
SELECT 'WS-MIXED-0001', '混合品项波次策略', 'MIX', 900,
       1, 200,
       1, 50,
       1, 100000,
       '1', '0', '0',
       NULL, 0,
       0, 0,
       '1', 0, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM `wms_wave_strategy` WHERE `strategy_code` = 'MIX');

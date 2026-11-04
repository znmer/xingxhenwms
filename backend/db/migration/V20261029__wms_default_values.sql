-- ----------------------------------------------------------------------------
-- WMS 数据库契约补齐
--
-- 背景：原始 DDL 里有一批 NOT NULL 且无默认值的字段，前端新增单据时若没有
-- 显式填写，MySQL 会直接抛 "Field 'xxx' doesn't have a default value"，
-- 表现为「点新增就报数据库异常」。
--
-- 处理原则：
--   * 有业务默认值的字段（单据来源、初始状态、统计值）补 DEFAULT，属于合理收敛；
--   * 真正的业务必填（product_id / location_code / order_id 等）保持不变，
--     让缺参数在接口层就暴露，而不是被空串掩盖。
--
-- 执行：mysql -uroot -p xingchenwms < V20261029__wms_default_values.sql
-- ----------------------------------------------------------------------------

-- 出库单：来源/类型/状态都有明确默认值
ALTER TABLE `wms_out_orders`
    MODIFY COLUMN `order_source` varchar(32) NOT NULL DEFAULT 'MANUAL' COMMENT '订单来源',
    MODIFY COLUMN `order_type`   varchar(32) NOT NULL DEFAULT 'SALE'   COMMENT '出库类型',
    MODIFY COLUMN `status`       varchar(32) NOT NULL DEFAULT 'CREATED' COMMENT '状态';

-- 出库单明细：新建即 CREATED
ALTER TABLE `wms_out_orders_items`
    MODIFY COLUMN `status` varchar(32) NOT NULL DEFAULT 'CREATED' COMMENT '状态';

-- 波次：统计值默认 0；波次策略允许为空（不选策略也要能人工组波）
ALTER TABLE `wms_wave_master`
    MODIFY COLUMN `total_orders` int NOT NULL DEFAULT 0 COMMENT '订单数量',
    MODIFY COLUMN `total_items`  int NOT NULL DEFAULT 0 COMMENT 'sku种类数量',
    MODIFY COLUMN `total_skus`   int NOT NULL DEFAULT 0 COMMENT 'sku数量',
    MODIFY COLUMN `wave_rule_id` varchar(32) NULL COMMENT '波次策略';

-- 波次 SKU 汇总：数量默认 0，货主允许为空
ALTER TABLE `wms_wave_sku_summary`
    MODIFY COLUMN `allocated_quantity` int NOT NULL DEFAULT 0 COMMENT '分配数量',
    MODIFY COLUMN `owner_id` varchar(32) NULL COMMENT '货主';

-- 波次策略：优先级默认 0
ALTER TABLE `wms_wave_strategy`
    MODIFY COLUMN `priority` int NOT NULL DEFAULT 0 COMMENT '优先级';

-- 发运单：包裹类型默认普通件
ALTER TABLE `wms_shipment`
    MODIFY COLUMN `shipment_type` varchar(32) NOT NULL DEFAULT 'NORMAL' COMMENT '包裹类型';

-- 商品：货主允许为空（部分商品由系统公共持有）
ALTER TABLE `wms_products`
    MODIFY COLUMN `owner_id` varchar(32) NULL COMMENT '货主id';

-- 商品品牌：状态默认启用
ALTER TABLE `wms_product_brand`
    MODIFY COLUMN `status` varchar(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态';

-- 商品分类：根节点父级为空
ALTER TABLE `wms_product_categories`
    MODIFY COLUMN `parent_id` varchar(32) NULL COMMENT '父级id',
    MODIFY COLUMN `status` varchar(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态';

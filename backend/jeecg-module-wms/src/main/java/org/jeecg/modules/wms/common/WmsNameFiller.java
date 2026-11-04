package org.jeecg.modules.wms.common;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 列表展示字段回填器。
 * <p>
 * 前端列表要显示 productName / warehouseName / ownerName / carrierName，
 * 但业务表里只存了 id。三种做法：
 * 1) SQL 里 LEFT JOIN —— 会踩 QueryGenerator 的列名歧义（wms_warehouses 和
 *    wms_storage_zones 都有 status），且分页 count 语句也要跟着改；
 * 2) 逐行查名称 —— 典型 N+1，一页 20 行就是 60 次查询；
 * 3) 先分页取主表，再把当页涉及的 id 去重后批量查名称（本实现）。
 * <p>
 * 选 3：固定 1 + 最多 4 条 SQL，与分页大小无关，也不改任何分页 SQL。
 *
 * @author wms-codegen
 */
@Component
public class WmsNameFiller {

    @Autowired
    private BaseMapperHolder holder;

    /**
     * 回填一页数据。records 里没有对应 id 属性时会自动跳过，因此可以无脑对
     * 任意实体调用，不需要每张表写一套。
     */
    public void fill(List<?> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        BeanWrapperImpl probe = new BeanWrapperImpl(records.get(0));

        if (probe.isReadableProperty("productId") && probe.isWritableProperty("productName")) {
            apply(records, "productId", "productName",
                loadNames(holder.products(), "product_name", collect(records, "productId")));
        }
        if (probe.isReadableProperty("warehouseId") && probe.isWritableProperty("warehouseName")) {
            apply(records, "warehouseId", "warehouseName",
                loadNames(holder.warehouses(), "warehouse_name", collect(records, "warehouseId")));
        }
        if (probe.isReadableProperty("ownerId") && probe.isWritableProperty("ownerName")) {
            apply(records, "ownerId", "ownerName",
                loadNames(holder.owners(), "owner_name", collect(records, "ownerId")));
        }
        if (probe.isReadableProperty("carrierId") && probe.isWritableProperty("carrierName")) {
            apply(records, "carrierId", "carrierName",
                loadNames(holder.carriers(), "carrier_name", collect(records, "carrierId")));
        }
        if (probe.isReadableProperty("skuId") && probe.isWritableProperty("productName")) {
            apply(records, "skuId", "productName",
                loadNames(holder.products(), "product_name", collect(records, "skuId")));
        }
    }

    private Set<String> collect(List<?> records, String idProperty) {
        Set<String> ids = new LinkedHashSet<>();
        for (Object record : records) {
            BeanWrapperImpl wrapper = new BeanWrapperImpl(record);
            if (!wrapper.isReadableProperty(idProperty)) {
                continue;
            }
            Object value = wrapper.getPropertyValue(idProperty);
            if (value != null && !String.valueOf(value).isEmpty()) {
                ids.add(String.valueOf(value));
            }
        }
        return ids;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private Map<String, String> loadNames(BaseMapper mapper, String nameColumn, Set<String> ids) {
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper<Object> wrapper = new QueryWrapper<>();
        wrapper.select("id", nameColumn).in("id", ids);
        List<Map<String, Object>> rows = mapper.selectMaps(wrapper);
        Map<String, String> result = new HashMap<>(rows.size() * 2);
        for (Map<String, Object> row : rows) {
            Object id = row.get("id");
            Object name = row.get(nameColumn);
            if (id != null && name != null) {
                result.put(String.valueOf(id), String.valueOf(name));
            }
        }
        return result;
    }

    private void apply(List<?> records, String idProperty, String nameProperty, Map<String, String> names) {
        if (names.isEmpty()) {
            return;
        }
        for (Object record : records) {
            BeanWrapperImpl wrapper = new BeanWrapperImpl(record);
            if (!wrapper.isReadableProperty(idProperty) || !wrapper.isWritableProperty(nameProperty)) {
                continue;
            }
            Object id = wrapper.getPropertyValue(idProperty);
            if (id == null) {
                continue;
            }
            String name = names.get(String.valueOf(id));
            if (name != null) {
                wrapper.setPropertyValue(nameProperty, name);
            }
        }
    }

    /**
     * 集中持有四个基础资料 Mapper，避免 WmsNameFiller 上挂四个 @Autowired 字段
     * （也让单元测试可以只替换一个依赖）。
     */
    @Component
    public static class BaseMapperHolder {

        @Autowired
        private org.jeecg.modules.wms.base.product.mapper.WmsProductsMapper productsMapper;

        @Autowired
        private org.jeecg.modules.wms.base.warehouse.mapper.WmsWarehousesMapper warehousesMapper;

        @Autowired
        private org.jeecg.modules.wms.base.owner.mapper.WmsCargoOwnersMapper ownersMapper;

        @Autowired
        private org.jeecg.modules.wms.base.carrier.mapper.WmsCarrierMapper carriersMapper;

        public BaseMapper<?> products() {
            return productsMapper;
        }

        public BaseMapper<?> warehouses() {
            return warehousesMapper;
        }

        public BaseMapper<?> owners() {
            return ownersMapper;
        }

        public BaseMapper<?> carriers() {
            return carriersMapper;
        }
    }
}

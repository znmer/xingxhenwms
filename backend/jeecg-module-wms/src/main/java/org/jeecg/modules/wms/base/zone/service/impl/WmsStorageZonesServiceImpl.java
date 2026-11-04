package org.jeecg.modules.wms.base.zone.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.base.warehouse.mapper.WmsWarehousesMapper;
import org.jeecg.modules.wms.base.zone.entity.WmsStorageZones;
import org.jeecg.modules.wms.base.zone.mapper.WmsStorageZonesMapper;
import org.jeecg.modules.wms.base.zone.service.IWmsStorageZonesService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @Description: 库区 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsStorageZonesServiceImpl extends ServiceImpl<WmsStorageZonesMapper, WmsStorageZones> implements IWmsStorageZonesService {

    @Autowired
    private WmsWarehousesMapper warehousesMapper;

    /**
     * 分页查询后一次性批量补齐仓库名称。
     *
     * 选型说明：没有用 LEFT JOIN 自定义 SQL，原因是 wms_warehouses 与 wms_storage_zones
     * 同时存在 status 列，而 QueryGenerator 生成的是不带表别名的列条件，联表会报
     * "Column 'status' in where clause is ambiguous"。改为「主表分页 + 单次批量查名称」，
     * 共 2 条 SQL、无 N+1、也没有列歧义风险。
     */
    @Override
    public IPage<WmsStorageZones> queryPage(Page<WmsStorageZones> page, QueryWrapper<WmsStorageZones> queryWrapper) {
        IPage<WmsStorageZones> result = this.page(page, queryWrapper);
        fillWarehouseName(result.getRecords());
        return result;
    }

    private void fillWarehouseName(List<WmsStorageZones> zones) {
        if (zones == null || zones.isEmpty()) {
            return;
        }
        Set<String> warehouseIds = zones.stream()
                .map(WmsStorageZones::getWarehouseId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (warehouseIds.isEmpty()) {
            return;
        }
        List<WmsWarehouses> warehouses = warehousesMapper.selectBatchIds(warehouseIds);
        Map<String, String> nameMap = warehouses.stream()
                .collect(Collectors.toMap(WmsWarehouses::getId, WmsWarehouses::getWarehouseName, (a, b) -> a));
        zones.forEach(z -> z.setWarehouseName(nameMap.get(z.getWarehouseId())));
    }

    @Override
    public List<WmsStorageZones> listByWarehouseId(String warehouseId) {
        return this.lambdaQuery()
                .eq(warehouseId != null && !warehouseId.isEmpty(), WmsStorageZones::getWarehouseId, warehouseId)
                .orderByAsc(WmsStorageZones::getZoneCode)
                .list();
    }
}

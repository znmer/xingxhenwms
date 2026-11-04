package org.jeecg.modules.wms.base.location.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.location.entity.WmsStorageLocations;
import org.jeecg.modules.wms.base.location.mapper.WmsStorageLocationsMapper;
import org.jeecg.modules.wms.base.location.service.IWmsStorageLocationsService;
import org.jeecg.modules.wms.base.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.base.warehouse.mapper.WmsWarehousesMapper;
import org.jeecg.modules.wms.base.zone.entity.WmsStorageZones;
import org.jeecg.modules.wms.base.zone.mapper.WmsStorageZonesMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @Description: 储位 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsStorageLocationsServiceImpl extends ServiceImpl<WmsStorageLocationsMapper, WmsStorageLocations> implements IWmsStorageLocationsService {

    /** 拣选位类型（取 sys_dict_item.location_type = PICKING_LOC） */
    private static final String LOCATION_TYPE_PICKING = "PICKING_LOC";
    /** 启用状态（取 sys_dict_item.wms_status = ACTIVE） */
    private static final String STATUS_ACTIVE = "ACTIVE";

    @Autowired
    private WmsStorageZonesMapper zonesMapper;

    @Autowired
    private WmsWarehousesMapper warehousesMapper;

    @Override
    public IPage<WmsStorageLocations> queryPage(Page<WmsStorageLocations> page, QueryWrapper<WmsStorageLocations> queryWrapper) {
        IPage<WmsStorageLocations> result = this.page(page, queryWrapper);
        fillNames(result.getRecords());
        return result;
    }

    /**
     * 拣货/上架页面用的储位下拉：只返回启用中的拣选位，按「巷道-排-层」排序，
     * 与后续拣货路径算法保持同一套排序口径。
     */
    @Override
    public List<WmsStorageLocations> listByPickType(String warehouseId) {
        List<WmsStorageLocations> list = this.lambdaQuery()
                .eq(WmsStorageLocations::getLocationType, LOCATION_TYPE_PICKING)
                .eq(WmsStorageLocations::getStatus, STATUS_ACTIVE)
                .eq(warehouseId != null && !warehouseId.isEmpty(), WmsStorageLocations::getWarehouseId, warehouseId)
                .list();
        list.sort(Comparator
                .comparing((WmsStorageLocations l) -> nvl(l.getLocationAisle()))
                .thenComparing(l -> nvl(l.getLocationLine()))
                .thenComparing(l -> nvl(l.getLocationLayer()))
                .thenComparing(l -> nvl(l.getLocationCode())));
        return list;
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    /**
     * 批量补齐库区名 / 仓库名，规则同 WmsStorageZonesServiceImpl#queryPage。
     */
    private void fillNames(List<WmsStorageLocations> locations) {
        if (locations == null || locations.isEmpty()) {
            return;
        }
        Set<String> zoneIds = locations.stream()
                .map(WmsStorageLocations::getZoneId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<String> warehouseIds = locations.stream()
                .map(WmsStorageLocations::getWarehouseId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, String> zoneNameMap = zoneIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : zonesMapper.selectBatchIds(zoneIds).stream()
                .collect(Collectors.toMap(WmsStorageZones::getId, WmsStorageZones::getZoneName, (a, b) -> a));
        Map<String, String> warehouseNameMap = warehouseIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : warehousesMapper.selectBatchIds(warehouseIds).stream()
                .collect(Collectors.toMap(WmsWarehouses::getId, WmsWarehouses::getWarehouseName, (a, b) -> a));

        locations.forEach(l -> {
            l.setZoneName(zoneNameMap.get(l.getZoneId()));
            l.setWarehouseName(warehouseNameMap.get(l.getWarehouseId()));
        });
    }
}

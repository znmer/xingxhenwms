package org.jeecg.modules.wms.base.zone.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.zone.entity.WmsStorageZones;

import java.util.List;

/**
 * @Description: 库区 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsStorageZonesService extends IService<WmsStorageZones> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsStorageZones> queryPage(Page<WmsStorageZones> page, QueryWrapper<WmsStorageZones> queryWrapper);

    /**
     * 按仓库查询库区下拉数据
     */
    List<WmsStorageZones> listByWarehouseId(String warehouseId);
}

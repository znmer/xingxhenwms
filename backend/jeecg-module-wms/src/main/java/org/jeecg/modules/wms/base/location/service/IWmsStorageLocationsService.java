package org.jeecg.modules.wms.base.location.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.location.entity.WmsStorageLocations;

import java.util.List;

/**
 * @Description: 储位 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsStorageLocationsService extends IService<WmsStorageLocations> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsStorageLocations> queryPage(Page<WmsStorageLocations> page, QueryWrapper<WmsStorageLocations> queryWrapper);

    /**
     * 拣选位下拉：启用中的 PICKING_LOC，按巷道-排-层排序
     */
    List<WmsStorageLocations> listByPickType(String warehouseId);
}

package org.jeecg.modules.wms.base.warehouse.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.warehouse.entity.WmsWarehouses;

/**
 * @Description: 仓库 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsWarehousesService extends IService<WmsWarehouses> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsWarehouses> queryPage(Page<WmsWarehouses> page, QueryWrapper<WmsWarehouses> queryWrapper);
}

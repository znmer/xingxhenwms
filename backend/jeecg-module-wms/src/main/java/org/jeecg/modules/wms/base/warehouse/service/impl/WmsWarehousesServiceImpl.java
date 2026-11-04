package org.jeecg.modules.wms.base.warehouse.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.warehouse.mapper.WmsWarehousesMapper;
import org.jeecg.modules.wms.base.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.base.warehouse.service.IWmsWarehousesService;
import org.springframework.stereotype.Service;

/**
 * @Description: 仓库 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsWarehousesServiceImpl extends ServiceImpl<WmsWarehousesMapper, WmsWarehouses> implements IWmsWarehousesService {

    @Override
    public IPage<WmsWarehouses> queryPage(Page<WmsWarehouses> page, QueryWrapper<WmsWarehouses> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

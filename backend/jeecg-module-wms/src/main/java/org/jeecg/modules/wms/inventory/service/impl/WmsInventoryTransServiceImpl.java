package org.jeecg.modules.wms.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.inventory.mapper.WmsInventoryTransMapper;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryTransService;
import org.springframework.stereotype.Service;

/**
 * @Description: 库存流水 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsInventoryTransServiceImpl extends ServiceImpl<WmsInventoryTransMapper, WmsInventoryTrans> implements IWmsInventoryTransService {

    @Override
    public IPage<WmsInventoryTrans> queryPage(Page<WmsInventoryTrans> page, QueryWrapper<WmsInventoryTrans> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

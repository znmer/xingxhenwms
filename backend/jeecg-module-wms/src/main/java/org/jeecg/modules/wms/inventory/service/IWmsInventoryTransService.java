package org.jeecg.modules.wms.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;

/**
 * @Description: 库存流水 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsInventoryTransService extends IService<WmsInventoryTrans> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsInventoryTrans> queryPage(Page<WmsInventoryTrans> page, QueryWrapper<WmsInventoryTrans> queryWrapper);
}

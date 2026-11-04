package org.jeecg.modules.wms.outorder.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;

/**
 * @Description: 出库分配明细 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsOutOrdersAllocationService extends IService<WmsOutOrdersAllocation> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsOutOrdersAllocation> queryPage(Page<WmsOutOrdersAllocation> page, QueryWrapper<WmsOutOrdersAllocation> queryWrapper);
}

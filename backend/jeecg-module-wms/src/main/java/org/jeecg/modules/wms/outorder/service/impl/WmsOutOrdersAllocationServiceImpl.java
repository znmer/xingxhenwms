package org.jeecg.modules.wms.outorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersAllocationMapper;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersAllocationService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 出库分配明细 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsOutOrdersAllocationServiceImpl extends ServiceImpl<WmsOutOrdersAllocationMapper, WmsOutOrdersAllocation> implements IWmsOutOrdersAllocationService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsOutOrdersAllocation> queryPage(Page<WmsOutOrdersAllocation> page, QueryWrapper<WmsOutOrdersAllocation> queryWrapper) {
        IPage<WmsOutOrdersAllocation> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

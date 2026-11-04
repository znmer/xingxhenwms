package org.jeecg.modules.wms.outorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersItemsMapper;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersItemsService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 出库单明细 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsOutOrdersItemsServiceImpl extends ServiceImpl<WmsOutOrdersItemsMapper, WmsOutOrdersItems> implements IWmsOutOrdersItemsService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsOutOrdersItems> queryPage(Page<WmsOutOrdersItems> page, QueryWrapper<WmsOutOrdersItems> queryWrapper) {
        IPage<WmsOutOrdersItems> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

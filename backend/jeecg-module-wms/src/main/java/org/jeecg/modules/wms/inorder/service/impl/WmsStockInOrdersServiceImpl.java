package org.jeecg.modules.wms.inorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrdersMapper;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrdersService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 入库单 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsStockInOrdersServiceImpl extends ServiceImpl<WmsStockInOrdersMapper, WmsStockInOrders> implements IWmsStockInOrdersService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsStockInOrders> queryPage(Page<WmsStockInOrders> page, QueryWrapper<WmsStockInOrders> queryWrapper) {
        IPage<WmsStockInOrders> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

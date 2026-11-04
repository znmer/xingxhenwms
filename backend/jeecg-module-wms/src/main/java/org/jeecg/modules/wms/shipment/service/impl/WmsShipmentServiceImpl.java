package org.jeecg.modules.wms.shipment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.shipment.mapper.WmsShipmentMapper;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 发运单 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsShipmentServiceImpl extends ServiceImpl<WmsShipmentMapper, WmsShipment> implements IWmsShipmentService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsShipment> queryPage(Page<WmsShipment> page, QueryWrapper<WmsShipment> queryWrapper) {
        IPage<WmsShipment> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

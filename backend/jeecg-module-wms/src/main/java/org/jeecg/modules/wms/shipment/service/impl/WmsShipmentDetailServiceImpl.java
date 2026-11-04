package org.jeecg.modules.wms.shipment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.shipment.mapper.WmsShipmentDetailMapper;
import org.jeecg.modules.wms.shipment.entity.WmsShipmentDetail;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentDetailService;
import org.springframework.stereotype.Service;

/**
 * @Description: 发运明细 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsShipmentDetailServiceImpl extends ServiceImpl<WmsShipmentDetailMapper, WmsShipmentDetail> implements IWmsShipmentDetailService {

    @Override
    public IPage<WmsShipmentDetail> queryPage(Page<WmsShipmentDetail> page, QueryWrapper<WmsShipmentDetail> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

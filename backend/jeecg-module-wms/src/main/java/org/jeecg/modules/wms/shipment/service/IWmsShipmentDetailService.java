package org.jeecg.modules.wms.shipment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.shipment.entity.WmsShipmentDetail;

/**
 * @Description: 发运明细 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsShipmentDetailService extends IService<WmsShipmentDetail> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsShipmentDetail> queryPage(Page<WmsShipmentDetail> page, QueryWrapper<WmsShipmentDetail> queryWrapper);
}

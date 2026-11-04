package org.jeecg.modules.wms.shipment.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;

/**
 * @Description: 发运单 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsShipmentService extends IService<WmsShipment> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsShipment> queryPage(Page<WmsShipment> page, QueryWrapper<WmsShipment> queryWrapper);
}

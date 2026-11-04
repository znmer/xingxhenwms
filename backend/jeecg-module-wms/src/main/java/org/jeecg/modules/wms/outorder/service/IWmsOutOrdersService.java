package org.jeecg.modules.wms.outorder.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;

/**
 * @Description: 出库单 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsOutOrdersService extends IService<WmsOutOrders> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsOutOrders> queryPage(Page<WmsOutOrders> page, QueryWrapper<WmsOutOrders> queryWrapper);
}

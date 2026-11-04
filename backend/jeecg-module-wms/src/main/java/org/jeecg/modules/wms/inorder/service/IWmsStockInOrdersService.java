package org.jeecg.modules.wms.inorder.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;

/**
 * @Description: 入库单 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsStockInOrdersService extends IService<WmsStockInOrders> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsStockInOrders> queryPage(Page<WmsStockInOrders> page, QueryWrapper<WmsStockInOrders> queryWrapper);
}

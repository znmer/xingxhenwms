package org.jeecg.modules.wms.inorder.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;

/**
 * @Description: 入库单明细 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsStockInOrderItemsService extends IService<WmsStockInOrderItems> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsStockInOrderItems> queryPage(Page<WmsStockInOrderItems> page, QueryWrapper<WmsStockInOrderItems> queryWrapper);
}

package org.jeecg.modules.wms.outorder.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;

/**
 * @Description: 出库单明细 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsOutOrdersItemsService extends IService<WmsOutOrdersItems> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsOutOrdersItems> queryPage(Page<WmsOutOrdersItems> page, QueryWrapper<WmsOutOrdersItems> queryWrapper);
}

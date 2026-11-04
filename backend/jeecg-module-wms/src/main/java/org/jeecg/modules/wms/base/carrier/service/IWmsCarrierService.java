package org.jeecg.modules.wms.base.carrier.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.carrier.entity.WmsCarrier;

/**
 * @Description: 承运商 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsCarrierService extends IService<WmsCarrier> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsCarrier> queryPage(Page<WmsCarrier> page, QueryWrapper<WmsCarrier> queryWrapper);
}

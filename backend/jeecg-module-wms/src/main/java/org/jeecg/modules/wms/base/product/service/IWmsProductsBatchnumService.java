package org.jeecg.modules.wms.base.product.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.product.entity.WmsProductsBatchnum;

/**
 * @Description: 商品批次 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsProductsBatchnumService extends IService<WmsProductsBatchnum> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsProductsBatchnum> queryPage(Page<WmsProductsBatchnum> page, QueryWrapper<WmsProductsBatchnum> queryWrapper);
}

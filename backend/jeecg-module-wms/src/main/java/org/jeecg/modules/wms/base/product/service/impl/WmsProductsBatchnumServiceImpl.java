package org.jeecg.modules.wms.base.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.product.mapper.WmsProductsBatchnumMapper;
import org.jeecg.modules.wms.base.product.entity.WmsProductsBatchnum;
import org.jeecg.modules.wms.base.product.service.IWmsProductsBatchnumService;
import org.springframework.stereotype.Service;

/**
 * @Description: 商品批次 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsProductsBatchnumServiceImpl extends ServiceImpl<WmsProductsBatchnumMapper, WmsProductsBatchnum> implements IWmsProductsBatchnumService {

    @Override
    public IPage<WmsProductsBatchnum> queryPage(Page<WmsProductsBatchnum> page, QueryWrapper<WmsProductsBatchnum> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

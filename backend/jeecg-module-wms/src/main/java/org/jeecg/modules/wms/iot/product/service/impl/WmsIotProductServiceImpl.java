package org.jeecg.modules.wms.iot.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.product.mapper.WmsIotProductMapper;
import org.jeecg.modules.wms.iot.product.entity.WmsIotProduct;
import org.jeecg.modules.wms.iot.product.service.IWmsIotProductService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT产品 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotProductServiceImpl extends ServiceImpl<WmsIotProductMapper, WmsIotProduct> implements IWmsIotProductService {

    @Override
    public IPage<WmsIotProduct> queryPage(Page<WmsIotProduct> page, QueryWrapper<WmsIotProduct> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

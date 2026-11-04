package org.jeecg.modules.wms.base.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.product.mapper.WmsProductsMapper;
import org.jeecg.modules.wms.base.product.entity.WmsProducts;
import org.jeecg.modules.wms.base.product.service.IWmsProductsService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 商品 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsProductsServiceImpl extends ServiceImpl<WmsProductsMapper, WmsProducts> implements IWmsProductsService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsProducts> queryPage(Page<WmsProducts> page, QueryWrapper<WmsProducts> queryWrapper) {
        IPage<WmsProducts> result = this.page(page, queryWrapper);
        // 批量回填产品/仓库/货主名称，固定 1+N 条 SQL，与分页大小无关
        nameFiller.fill(result.getRecords());
        return result;
    }
}

package org.jeecg.modules.wms.base.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.product.mapper.WmsProductBrandMapper;
import org.jeecg.modules.wms.base.product.entity.WmsProductBrand;
import org.jeecg.modules.wms.base.product.service.IWmsProductBrandService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 商品品牌 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsProductBrandServiceImpl extends ServiceImpl<WmsProductBrandMapper, WmsProductBrand> implements IWmsProductBrandService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsProductBrand> queryPage(Page<WmsProductBrand> page, QueryWrapper<WmsProductBrand> queryWrapper) {
        IPage<WmsProductBrand> result = this.page(page, queryWrapper);
        // 批量回填产品/仓库/货主名称，固定 1+N 条 SQL，与分页大小无关
        nameFiller.fill(result.getRecords());
        return result;
    }
}

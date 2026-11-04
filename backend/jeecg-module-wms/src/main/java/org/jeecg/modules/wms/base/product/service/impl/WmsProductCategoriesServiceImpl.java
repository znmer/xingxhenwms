package org.jeecg.modules.wms.base.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.product.mapper.WmsProductCategoriesMapper;
import org.jeecg.modules.wms.base.product.entity.WmsProductCategories;
import org.jeecg.modules.wms.base.product.service.IWmsProductCategoriesService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 商品分类 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsProductCategoriesServiceImpl extends ServiceImpl<WmsProductCategoriesMapper, WmsProductCategories> implements IWmsProductCategoriesService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsProductCategories> queryPage(Page<WmsProductCategories> page, QueryWrapper<WmsProductCategories> queryWrapper) {
        IPage<WmsProductCategories> result = this.page(page, queryWrapper);
        // 批量回填产品/仓库/货主名称，固定 1+N 条 SQL，与分页大小无关
        nameFiller.fill(result.getRecords());
        return result;
    }
}

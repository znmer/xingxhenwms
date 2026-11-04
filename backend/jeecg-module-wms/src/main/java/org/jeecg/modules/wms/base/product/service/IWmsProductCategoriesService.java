package org.jeecg.modules.wms.base.product.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.product.entity.WmsProductCategories;

/**
 * @Description: 商品分类 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsProductCategoriesService extends IService<WmsProductCategories> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsProductCategories> queryPage(Page<WmsProductCategories> page, QueryWrapper<WmsProductCategories> queryWrapper);
}

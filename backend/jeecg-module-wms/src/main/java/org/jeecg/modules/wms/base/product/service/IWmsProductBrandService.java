package org.jeecg.modules.wms.base.product.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.product.entity.WmsProductBrand;

/**
 * @Description: 商品品牌 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsProductBrandService extends IService<WmsProductBrand> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsProductBrand> queryPage(Page<WmsProductBrand> page, QueryWrapper<WmsProductBrand> queryWrapper);
}

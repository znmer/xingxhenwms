package org.jeecg.modules.wms.base.material.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.material.entity.WmsPackagingMaterial;

/**
 * @Description: 包装耗材 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsPackagingMaterialService extends IService<WmsPackagingMaterial> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsPackagingMaterial> queryPage(Page<WmsPackagingMaterial> page, QueryWrapper<WmsPackagingMaterial> queryWrapper);
}

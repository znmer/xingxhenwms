package org.jeecg.modules.wms.base.owner.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.base.owner.entity.WmsCargoOwners;

/**
 * @Description: 货主 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsCargoOwnersService extends IService<WmsCargoOwners> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsCargoOwners> queryPage(Page<WmsCargoOwners> page, QueryWrapper<WmsCargoOwners> queryWrapper);
}

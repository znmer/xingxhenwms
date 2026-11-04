package org.jeecg.modules.wms.wave.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wave.entity.WmsShortageRegistration;

/**
 * @Description: 缺货登记 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsShortageRegistrationService extends IService<WmsShortageRegistration> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsShortageRegistration> queryPage(Page<WmsShortageRegistration> page, QueryWrapper<WmsShortageRegistration> queryWrapper);
}

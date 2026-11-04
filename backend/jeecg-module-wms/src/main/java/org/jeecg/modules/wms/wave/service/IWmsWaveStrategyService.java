package org.jeecg.modules.wms.wave.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wave.entity.WmsWaveStrategy;

/**
 * @Description: 波次策略 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsWaveStrategyService extends IService<WmsWaveStrategy> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsWaveStrategy> queryPage(Page<WmsWaveStrategy> page, QueryWrapper<WmsWaveStrategy> queryWrapper);
}

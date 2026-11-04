package org.jeecg.modules.wms.wave.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.wave.mapper.WmsWaveStrategyMapper;
import org.jeecg.modules.wms.wave.entity.WmsWaveStrategy;
import org.jeecg.modules.wms.wave.service.IWmsWaveStrategyService;
import org.springframework.stereotype.Service;

/**
 * @Description: 波次策略 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsWaveStrategyServiceImpl extends ServiceImpl<WmsWaveStrategyMapper, WmsWaveStrategy> implements IWmsWaveStrategyService {

    @Override
    public IPage<WmsWaveStrategy> queryPage(Page<WmsWaveStrategy> page, QueryWrapper<WmsWaveStrategy> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

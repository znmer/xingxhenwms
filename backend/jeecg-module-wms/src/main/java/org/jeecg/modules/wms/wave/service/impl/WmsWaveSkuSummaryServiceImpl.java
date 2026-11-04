package org.jeecg.modules.wms.wave.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.wave.mapper.WmsWaveSkuSummaryMapper;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;
import org.jeecg.modules.wms.wave.service.IWmsWaveSkuSummaryService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 波次SKU汇总 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsWaveSkuSummaryServiceImpl extends ServiceImpl<WmsWaveSkuSummaryMapper, WmsWaveSkuSummary> implements IWmsWaveSkuSummaryService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsWaveSkuSummary> queryPage(Page<WmsWaveSkuSummary> page, QueryWrapper<WmsWaveSkuSummary> queryWrapper) {
        IPage<WmsWaveSkuSummary> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

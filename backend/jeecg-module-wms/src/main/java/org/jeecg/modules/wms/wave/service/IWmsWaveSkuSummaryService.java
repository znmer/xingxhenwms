package org.jeecg.modules.wms.wave.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;

/**
 * @Description: 波次SKU汇总 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsWaveSkuSummaryService extends IService<WmsWaveSkuSummary> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsWaveSkuSummary> queryPage(Page<WmsWaveSkuSummary> page, QueryWrapper<WmsWaveSkuSummary> queryWrapper);
}

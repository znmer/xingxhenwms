package org.jeecg.modules.wms.base.carrier.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.base.carrier.mapper.WmsCarrierMapper;
import org.jeecg.modules.wms.base.carrier.entity.WmsCarrier;
import org.jeecg.modules.wms.base.carrier.service.IWmsCarrierService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 承运商 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsCarrierServiceImpl extends ServiceImpl<WmsCarrierMapper, WmsCarrier> implements IWmsCarrierService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsCarrier> queryPage(Page<WmsCarrier> page, QueryWrapper<WmsCarrier> queryWrapper) {
        IPage<WmsCarrier> result = this.page(page, queryWrapper);
        // 批量回填产品/仓库/货主名称，固定 1+N 条 SQL，与分页大小无关
        nameFiller.fill(result.getRecords());
        return result;
    }
}

package org.jeecg.modules.wms.wave.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.wave.mapper.WmsWaveMasterMapper;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.service.IWmsWaveMasterService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 波次 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsWaveMasterServiceImpl extends ServiceImpl<WmsWaveMasterMapper, WmsWaveMaster> implements IWmsWaveMasterService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsWaveMaster> queryPage(Page<WmsWaveMaster> page, QueryWrapper<WmsWaveMaster> queryWrapper) {
        IPage<WmsWaveMaster> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

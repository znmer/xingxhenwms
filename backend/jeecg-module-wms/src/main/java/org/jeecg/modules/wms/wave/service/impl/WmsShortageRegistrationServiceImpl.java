package org.jeecg.modules.wms.wave.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.wave.mapper.WmsShortageRegistrationMapper;
import org.jeecg.modules.wms.wave.entity.WmsShortageRegistration;
import org.jeecg.modules.wms.wave.service.IWmsShortageRegistrationService;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @Description: 缺货登记 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsShortageRegistrationServiceImpl extends ServiceImpl<WmsShortageRegistrationMapper, WmsShortageRegistration> implements IWmsShortageRegistrationService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Override
    public IPage<WmsShortageRegistration> queryPage(Page<WmsShortageRegistration> page, QueryWrapper<WmsShortageRegistration> queryWrapper) {
        IPage<WmsShortageRegistration> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }
}

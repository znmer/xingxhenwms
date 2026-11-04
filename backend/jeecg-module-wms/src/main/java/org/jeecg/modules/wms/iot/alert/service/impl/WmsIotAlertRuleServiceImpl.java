package org.jeecg.modules.wms.iot.alert.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.alert.mapper.WmsIotAlertRuleMapper;
import org.jeecg.modules.wms.iot.alert.entity.WmsIotAlertRule;
import org.jeecg.modules.wms.iot.alert.service.IWmsIotAlertRuleService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT告警规则 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotAlertRuleServiceImpl extends ServiceImpl<WmsIotAlertRuleMapper, WmsIotAlertRule> implements IWmsIotAlertRuleService {

    @Override
    public IPage<WmsIotAlertRule> queryPage(Page<WmsIotAlertRule> page, QueryWrapper<WmsIotAlertRule> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

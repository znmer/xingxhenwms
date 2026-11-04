package org.jeecg.modules.wms.iot.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.monitor.mapper.WmsIotMonitorConfigMapper;
import org.jeecg.modules.wms.iot.monitor.entity.WmsIotMonitorConfig;
import org.jeecg.modules.wms.iot.monitor.service.IWmsIotMonitorConfigService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT监控配置 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotMonitorConfigServiceImpl extends ServiceImpl<WmsIotMonitorConfigMapper, WmsIotMonitorConfig> implements IWmsIotMonitorConfigService {

    @Override
    public IPage<WmsIotMonitorConfig> queryPage(Page<WmsIotMonitorConfig> page, QueryWrapper<WmsIotMonitorConfig> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

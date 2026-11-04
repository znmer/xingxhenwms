package org.jeecg.modules.wms.iot.alert.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.alert.mapper.WmsIotAlertLogMapper;
import org.jeecg.modules.wms.iot.alert.entity.WmsIotAlertLog;
import org.jeecg.modules.wms.iot.alert.service.IWmsIotAlertLogService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT告警日志 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotAlertLogServiceImpl extends ServiceImpl<WmsIotAlertLogMapper, WmsIotAlertLog> implements IWmsIotAlertLogService {

    @Override
    public IPage<WmsIotAlertLog> queryPage(Page<WmsIotAlertLog> page, QueryWrapper<WmsIotAlertLog> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

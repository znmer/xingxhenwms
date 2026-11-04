package org.jeecg.modules.wms.iot.device.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.device.mapper.WmsIotDeviceMapper;
import org.jeecg.modules.wms.iot.device.entity.WmsIotDevice;
import org.jeecg.modules.wms.iot.device.service.IWmsIotDeviceService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT设备 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotDeviceServiceImpl extends ServiceImpl<WmsIotDeviceMapper, WmsIotDevice> implements IWmsIotDeviceService {

    @Override
    public IPage<WmsIotDevice> queryPage(Page<WmsIotDevice> page, QueryWrapper<WmsIotDevice> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

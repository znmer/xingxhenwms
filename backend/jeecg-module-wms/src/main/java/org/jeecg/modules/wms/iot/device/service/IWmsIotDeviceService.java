package org.jeecg.modules.wms.iot.device.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.iot.device.entity.WmsIotDevice;

/**
 * @Description: IoT设备 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsIotDeviceService extends IService<WmsIotDevice> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsIotDevice> queryPage(Page<WmsIotDevice> page, QueryWrapper<WmsIotDevice> queryWrapper);
}

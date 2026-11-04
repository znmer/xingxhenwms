package org.jeecg.modules.wms.iot.monitor.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.iot.monitor.entity.WmsIotMonitorConfig;

/**
 * @Description: IoT监控配置 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsIotMonitorConfigService extends IService<WmsIotMonitorConfig> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsIotMonitorConfig> queryPage(Page<WmsIotMonitorConfig> page, QueryWrapper<WmsIotMonitorConfig> queryWrapper);
}

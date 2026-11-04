package org.jeecg.modules.wms.iot.alert.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.iot.alert.entity.WmsIotAlertRule;

/**
 * @Description: IoT告警规则 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsIotAlertRuleService extends IService<WmsIotAlertRule> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsIotAlertRule> queryPage(Page<WmsIotAlertRule> page, QueryWrapper<WmsIotAlertRule> queryWrapper);
}

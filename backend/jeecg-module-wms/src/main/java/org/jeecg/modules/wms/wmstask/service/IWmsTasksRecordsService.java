package org.jeecg.modules.wms.wmstask.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;

/**
 * @Description: 作业记录 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsTasksRecordsService extends IService<WmsTasksRecords> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsTasksRecords> queryPage(Page<WmsTasksRecords> page, QueryWrapper<WmsTasksRecords> queryWrapper);
}

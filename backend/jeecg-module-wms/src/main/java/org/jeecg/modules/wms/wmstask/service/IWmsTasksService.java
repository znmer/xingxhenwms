package org.jeecg.modules.wms.wmstask.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;

/**
 * @Description: 作业任务 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsTasksService extends IService<WmsTasks> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsTasks> queryPage(Page<WmsTasks> page, QueryWrapper<WmsTasks> queryWrapper);
}

package org.jeecg.modules.wms.wave.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;

/**
 * @Description: 波次 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsWaveMasterService extends IService<WmsWaveMaster> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsWaveMaster> queryPage(Page<WmsWaveMaster> page, QueryWrapper<WmsWaveMaster> queryWrapper);
}

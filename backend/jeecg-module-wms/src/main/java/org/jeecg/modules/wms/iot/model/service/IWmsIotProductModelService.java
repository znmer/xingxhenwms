package org.jeecg.modules.wms.iot.model.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.iot.model.entity.WmsIotProductModel;

/**
 * @Description: IoT物模型 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsIotProductModelService extends IService<WmsIotProductModel> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsIotProductModel> queryPage(Page<WmsIotProductModel> page, QueryWrapper<WmsIotProductModel> queryWrapper);
}

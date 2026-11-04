package org.jeecg.modules.wms.iot.model.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.jeecg.modules.wms.iot.model.mapper.WmsIotProductModelMapper;
import org.jeecg.modules.wms.iot.model.entity.WmsIotProductModel;
import org.jeecg.modules.wms.iot.model.service.IWmsIotProductModelService;
import org.springframework.stereotype.Service;

/**
 * @Description: IoT物模型 Service 实现
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Service
public class WmsIotProductModelServiceImpl extends ServiceImpl<WmsIotProductModelMapper, WmsIotProductModel> implements IWmsIotProductModelService {

    @Override
    public IPage<WmsIotProductModel> queryPage(Page<WmsIotProductModel> page, QueryWrapper<WmsIotProductModel> queryWrapper) {
        return this.page(page, queryWrapper);
    }
}

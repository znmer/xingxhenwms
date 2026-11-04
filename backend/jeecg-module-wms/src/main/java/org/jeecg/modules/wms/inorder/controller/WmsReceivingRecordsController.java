package org.jeecg.modules.wms.inorder.controller;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.inorder.service.IWmsInboundService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 收货记录（/inorder/wmsReceivingRecords）
 * <p>
 * 库里没有 wms_receiving_records 表：收货记录在数据模型上就是
 * wms_tasks_records 里 task_type=RECEIVING_TASK 的行。这里保留独立路径
 * 是为了对齐前端已有的接口常量，内部直接复用入库编排，避免两套收货逻辑。
 *
 * @author wms-codegen
 */
@Slf4j
@RestController
@RequestMapping("/inorder/wmsReceivingRecords")
public class WmsReceivingRecordsController {

    @Autowired
    private IWmsInboundService inboundService;

    @AutoLog(value = "收货记录-新增")
    @PostMapping(value = "/add")
    public Result<String> add(@RequestBody WmsTasksRecords record) {
        inboundService.receive(record);
        return Result.OK("收货成功");
    }
}

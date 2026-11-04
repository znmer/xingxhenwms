package org.jeecg.modules.wms.inorder.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.inorder.service.IWmsInboundService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 上架任务（/inorder/putawayTasks）
 *
 * @author wms-codegen
 */
@Slf4j
@RestController
@RequestMapping("/inorder/putawayTasks")
public class WmsPutawayTaskController {

    @Autowired
    private IWmsInboundService inboundService;

    /**
     * 上架任务列表
     */
    @GetMapping(value = "/list")
    public Result<IPage<WmsTasks>> list(@RequestParam(name = "warehouseId", required = false) String warehouseId,
                                        @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                        @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        return Result.OK(inboundService.pageTasks(WmsConstants.TaskType.PUTAWAY, warehouseId, pageNo, pageSize));
    }

    /**
     * 上架确认：写记录 + 库存从收货位移到目标位 + 单据累计
     */
    @AutoLog(value = "上架任务-上架确认")
    @PostMapping(value = "/addRecords")
    public Result<String> addRecords(@RequestBody WmsTasksRecords record) {
        inboundService.putaway(record);
        return Result.OK("上架成功");
    }

    /**
     * 上架作业记录
     */
    @GetMapping(value = "/records")
    public Result<IPage<WmsTasksRecords>> records(@RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                  @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        return Result.OK(inboundService.pageRecords(WmsConstants.TaskType.PUTAWAY, pageNo, pageSize));
    }

    /**
     * 由上架动作顺带创建上架任务（前端批次上架时调用）
     */
    @AutoLog(value = "上架任务-创建")
    @PostMapping(value = "/add")
    public Result<String> add(HttpServletRequest request) {
        List<String> orderIds = WmsReceiveTaskController.collectIds(request);
        if (orderIds.isEmpty()) {
            return Result.error("请先选择入库单");
        }
        inboundService.createReceiveTasks(orderIds);
        return Result.OK("已创建上架任务");
    }
}

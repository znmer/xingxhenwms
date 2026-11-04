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
import java.util.ArrayList;
import java.util.List;

/**
 * 收货任务（/inorder/receiveTasks）
 * <p>
 * 这个 Controller 没有对应实体表，它操作的是 wms_tasks / wms_tasks_records
 * 的两类视图（按 task_type=RECEIVING_TASK 过滤），因此不进代码生成器。
 *
 * @author wms-codegen
 */
@Slf4j
@RestController
@RequestMapping("/inorder/receiveTasks")
public class WmsReceiveTaskController {

    @Autowired
    private IWmsInboundService inboundService;

    /**
     * 创建收货任务。
     * 前端以 query 参数传 orderIds（数组会被序列化成 orderIds[]=1&orderIds[]=2 或逗号串），
     * 这里统一从 ParameterMap 收割，避免因参数名差异拿不到值。
     */
    @AutoLog(value = "收货任务-创建")
    @PostMapping(value = "/add")
    public Result<String> add(HttpServletRequest request) {
        List<String> orderIds = collectIds(request);
        if (orderIds.isEmpty()) {
            return Result.error("请先选择入库单");
        }
        inboundService.createReceiveTasks(orderIds);
        return Result.OK("已创建收货任务");
    }

    /**
     * 收货任务列表
     */
    @GetMapping(value = "/list")
    public Result<IPage<WmsTasks>> list(@RequestParam(name = "warehouseId", required = false) String warehouseId,
                                        @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                        @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        return Result.OK(inboundService.pageTasks(WmsConstants.TaskType.RECEIVING, warehouseId, pageNo, pageSize));
    }

    /**
     * 收货确认：写记录 + 库存入库 + 单据累计
     */
    @AutoLog(value = "收货任务-收货确认")
    @PostMapping(value = "/addRecords")
    public Result<String> addRecords(@RequestBody WmsTasksRecords record) {
        inboundService.receive(record);
        return Result.OK("收货成功");
    }

    /**
     * 收货作业记录
     */
    @GetMapping(value = "/records")
    public Result<IPage<WmsTasksRecords>> records(@RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                  @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        return Result.OK(inboundService.pageRecords(WmsConstants.TaskType.RECEIVING, pageNo, pageSize));
    }

    static List<String> collectIds(HttpServletRequest request) {
        List<String> ids = new ArrayList<>();
        for (String key : new String[]{"orderIds", "orderIds[]", "ids", "id"}) {
            String[] values = request.getParameterValues(key);
            if (values == null) {
                continue;
            }
            for (String value : values) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                for (String part : value.split(",")) {
                    if (!part.isBlank()) {
                        ids.add(part.trim());
                    }
                }
            }
        }
        return ids;
    }
}

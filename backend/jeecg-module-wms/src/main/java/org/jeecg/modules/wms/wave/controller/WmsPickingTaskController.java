package org.jeecg.modules.wms.wave.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.inorder.service.IWmsInboundService;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;
import org.jeecg.modules.wms.wave.service.IWmsWaveService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksRecordsMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Date;
import java.util.List;

/**
 * 拣货任务（/wave/pickingTasks）
 * <p>
 * 波次拣货与入库任务共用 wms_tasks / wms_tasks_records，
 * 通过 task_type=PICKING_TASK 区分，因此单独暴露一组路径。
 *
 * @author wms-codegen
 */
@Slf4j
@RestController
@RequestMapping("/wave/pickingTasks")
public class WmsPickingTaskController {

    @Autowired
    private IWmsWaveService waveService;

    @Autowired
    private IWmsInboundService inboundService;

    @Autowired
    private WmsTasksRecordsMapper recordsMapper;

    /**
     * 拣货任务列表（前端传 waveId 过滤某个波次）
     */
    @GetMapping(value = "/list")
    public Result<IPage<WmsTasks>> list(@RequestParam(name = "waveId", required = false) String waveId,
                                        @RequestParam(name = "warehouseId", required = false) String warehouseId,
                                        @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                        @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        if (waveId != null && !waveId.isEmpty()) {
            List<WmsTasks> tasks = waveService.listPickTasks(waveId);
            IPage<WmsTasks> page = new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize, tasks.size());
            page.setRecords(tasks);
            return Result.OK(page);
        }
        return Result.OK(inboundService.pageTasks(WmsConstants.TaskType.PICKING, warehouseId, pageNo, pageSize));
    }

    /**
     * 拣货作业记录（只记录动作，扣减库存统一在 completePickTask 里做，避免重复扣）
     */
    @AutoLog(value = "拣货任务-作业记录")
    @PostMapping(value = "/addRecords")
    public Result<String> addRecords(@RequestBody WmsTasksRecords record) {
        record.setTaskType(WmsConstants.TaskType.PICKING);
        if (record.getOperationTime() == null) {
            record.setOperationTime(new Date());
        }
        recordsMapper.insert(record);
        return Result.OK("记录成功");
    }

    /**
     * 拣货作业记录分页
     */
    @GetMapping(value = "/records")
    public Result<IPage<WmsTasksRecords>> records(@RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                  @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize) {
        return Result.OK(inboundService.pageRecords(WmsConstants.TaskType.PICKING, pageNo, pageSize));
    }

    /**
     * 按 SKU 汇总生成拣货任务
     */
    @AutoLog(value = "拣货任务-生成")
    @PostMapping(value = "/createPickTask")
    public Result<String> createPickTask(HttpServletRequest request) {
        String waveId = firstParam(request, "waveId", "id", "ids");
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        waveService.createPickTasks(waveId);
        return Result.OK("拣货任务已生成");
    }

    /**
     * 拣货完成：扣减库存 + 波次转已拣货
     */
    @AutoLog(value = "拣货任务-完成拣货")
    @PostMapping(value = "/completePickTask")
    public Result<String> completePickTask(HttpServletRequest request) {
        String waveId = firstParam(request, "waveId", "id", "ids");
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        waveService.completePick(waveId);
        return Result.OK("拣货完成");
    }

    /**
     * 分拣完成：波次转已打包，进入发运环节
     */
    @AutoLog(value = "拣货任务-完成分拣")
    @PostMapping(value = "/completeSorting")
    public Result<String> completeSorting(HttpServletRequest request) {
        String waveId = firstParam(request, "waveId", "id", "ids");
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        waveService.completeSorting(waveId);
        return Result.OK("分拣完成");
    }

    /**
     * 拣货路径：按储位编码排序后的建议行走顺序
     */
    @GetMapping(value = "/viewPickPath")
    public Result<List<WmsWaveSkuSummary>> viewPickPath(@RequestParam(name = "waveId", required = false) String waveId,
                                                        @RequestParam(name = "id", required = false) String id) {
        String target = waveId != null ? waveId : id;
        if (target == null) {
            return Result.error("缺少波次 id");
        }
        return Result.OK(waveService.pickPath(target));
    }

    private String firstParam(HttpServletRequest request, String... keys) {
        for (String key : keys) {
            String value = request.getParameter(key);
            if (value != null && !value.isBlank()) {
                // 数组参数会以 "a,b" 形式出现，取第一个
                return value.split(",")[0].trim();
            }
            String[] values = request.getParameterValues(key + "[]");
            if (values != null && values.length > 0 && !values[0].isBlank()) {
                return values[0].trim();
            }
        }
        return null;
    }
}

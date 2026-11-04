package org.jeecg.modules.wms.iot.alert.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.iot.alert.entity.WmsIotAlertLog;
import org.jeecg.modules.wms.iot.alert.service.IWmsIotAlertLogService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: IoT告警日志
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/iot/manage/alertLog")
public class WmsIotAlertLogController extends JeecgController<WmsIotAlertLog, IWmsIotAlertLogService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "IoT告警日志-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsIotAlertLog>> queryPageList(WmsIotAlertLog wmsIotAlertLog,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsIotAlertLog> queryWrapper = QueryGenerator.initQueryWrapper(wmsIotAlertLog, req.getParameterMap());
        Page<WmsIotAlertLog> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "IoT告警日志-添加")
    @PostMapping(value = "/add")
    public Result<WmsIotAlertLog> add(@RequestBody WmsIotAlertLog wmsIotAlertLog) {
        service.save(wmsIotAlertLog);
        return Result.OK("添加成功！", wmsIotAlertLog);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "IoT告警日志-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsIotAlertLog> edit(@RequestBody WmsIotAlertLog wmsIotAlertLog) {
        service.updateById(wmsIotAlertLog);
        return Result.OK("编辑成功!", wmsIotAlertLog);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "IoT告警日志-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "IoT告警日志-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsIotAlertLog> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsIotAlertLog wmsIotAlertLog = service.getById(id);
        if (wmsIotAlertLog == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsIotAlertLog);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsIotAlertLog wmsIotAlertLog) {
        return super.exportXls(request, wmsIotAlertLog, WmsIotAlertLog.class, "IoT告警日志");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsIotAlertLog.class);
    }
}

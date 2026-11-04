package org.jeecg.modules.wms.wmstask.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 作业记录
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/wmstask/wmsTasksRecords")
public class WmsTasksRecordsController extends JeecgController<WmsTasksRecords, IWmsTasksRecordsService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "作业记录-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsTasksRecords>> queryPageList(WmsTasksRecords wmsTasksRecords,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsTasksRecords> queryWrapper = QueryGenerator.initQueryWrapper(wmsTasksRecords, req.getParameterMap());
        Page<WmsTasksRecords> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "作业记录-添加")
    @PostMapping(value = "/add")
    public Result<WmsTasksRecords> add(@RequestBody WmsTasksRecords wmsTasksRecords) {
        service.save(wmsTasksRecords);
        return Result.OK("添加成功！", wmsTasksRecords);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "作业记录-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsTasksRecords> edit(@RequestBody WmsTasksRecords wmsTasksRecords) {
        service.updateById(wmsTasksRecords);
        return Result.OK("编辑成功!", wmsTasksRecords);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "作业记录-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "作业记录-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsTasksRecords> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsTasksRecords wmsTasksRecords = service.getById(id);
        if (wmsTasksRecords == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsTasksRecords);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsTasksRecords wmsTasksRecords) {
        return super.exportXls(request, wmsTasksRecords, WmsTasksRecords.class, "作业记录");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsTasksRecords.class);
    }
}

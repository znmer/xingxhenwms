package org.jeecg.modules.wms.iot.alert.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.iot.alert.entity.WmsIotAlertRule;
import org.jeecg.modules.wms.iot.alert.service.IWmsIotAlertRuleService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: IoT告警规则
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/iot/manage/alertRule")
public class WmsIotAlertRuleController extends JeecgController<WmsIotAlertRule, IWmsIotAlertRuleService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "IoT告警规则-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsIotAlertRule>> queryPageList(WmsIotAlertRule wmsIotAlertRule,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsIotAlertRule> queryWrapper = QueryGenerator.initQueryWrapper(wmsIotAlertRule, req.getParameterMap());
        Page<WmsIotAlertRule> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "IoT告警规则-添加")
    @PostMapping(value = "/add")
    public Result<WmsIotAlertRule> add(@RequestBody WmsIotAlertRule wmsIotAlertRule) {
        service.save(wmsIotAlertRule);
        return Result.OK("添加成功！", wmsIotAlertRule);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "IoT告警规则-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsIotAlertRule> edit(@RequestBody WmsIotAlertRule wmsIotAlertRule) {
        service.updateById(wmsIotAlertRule);
        return Result.OK("编辑成功!", wmsIotAlertRule);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "IoT告警规则-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "IoT告警规则-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsIotAlertRule> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsIotAlertRule wmsIotAlertRule = service.getById(id);
        if (wmsIotAlertRule == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsIotAlertRule);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsIotAlertRule wmsIotAlertRule) {
        return super.exportXls(request, wmsIotAlertRule, WmsIotAlertRule.class, "IoT告警规则");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsIotAlertRule.class);
    }
}

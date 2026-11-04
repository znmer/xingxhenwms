package org.jeecg.modules.wms.wave.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.wave.entity.WmsShortageRegistration;
import org.jeecg.modules.wms.wave.service.IWmsShortageRegistrationService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 缺货登记
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/wave/wmsShortageRegistration")
public class WmsShortageRegistrationController extends JeecgController<WmsShortageRegistration, IWmsShortageRegistrationService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "缺货登记-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsShortageRegistration>> queryPageList(WmsShortageRegistration wmsShortageRegistration,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsShortageRegistration> queryWrapper = QueryGenerator.initQueryWrapper(wmsShortageRegistration, req.getParameterMap());
        Page<WmsShortageRegistration> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "缺货登记-添加")
    @PostMapping(value = "/add")
    public Result<WmsShortageRegistration> add(@RequestBody WmsShortageRegistration wmsShortageRegistration) {
        service.save(wmsShortageRegistration);
        return Result.OK("添加成功！", wmsShortageRegistration);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "缺货登记-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsShortageRegistration> edit(@RequestBody WmsShortageRegistration wmsShortageRegistration) {
        service.updateById(wmsShortageRegistration);
        return Result.OK("编辑成功!", wmsShortageRegistration);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "缺货登记-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "缺货登记-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsShortageRegistration> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsShortageRegistration wmsShortageRegistration = service.getById(id);
        if (wmsShortageRegistration == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsShortageRegistration);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsShortageRegistration wmsShortageRegistration) {
        return super.exportXls(request, wmsShortageRegistration, WmsShortageRegistration.class, "缺货登记");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsShortageRegistration.class);
    }
}

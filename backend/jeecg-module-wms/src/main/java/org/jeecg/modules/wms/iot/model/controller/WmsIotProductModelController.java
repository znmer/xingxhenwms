package org.jeecg.modules.wms.iot.model.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.iot.model.entity.WmsIotProductModel;
import org.jeecg.modules.wms.iot.model.service.IWmsIotProductModelService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: IoT物模型
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/iot/manage/model")
public class WmsIotProductModelController extends JeecgController<WmsIotProductModel, IWmsIotProductModelService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "IoT物模型-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsIotProductModel>> queryPageList(WmsIotProductModel wmsIotProductModel,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsIotProductModel> queryWrapper = QueryGenerator.initQueryWrapper(wmsIotProductModel, req.getParameterMap());
        Page<WmsIotProductModel> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "IoT物模型-添加")
    @PostMapping(value = "/add")
    public Result<WmsIotProductModel> add(@RequestBody WmsIotProductModel wmsIotProductModel) {
        service.save(wmsIotProductModel);
        return Result.OK("添加成功！", wmsIotProductModel);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "IoT物模型-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsIotProductModel> edit(@RequestBody WmsIotProductModel wmsIotProductModel) {
        service.updateById(wmsIotProductModel);
        return Result.OK("编辑成功!", wmsIotProductModel);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "IoT物模型-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "IoT物模型-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsIotProductModel> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsIotProductModel wmsIotProductModel = service.getById(id);
        if (wmsIotProductModel == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsIotProductModel);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsIotProductModel wmsIotProductModel) {
        return super.exportXls(request, wmsIotProductModel, WmsIotProductModel.class, "IoT物模型");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsIotProductModel.class);
    }
}

package org.jeecg.modules.wms.base.material.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.base.material.entity.WmsPackagingMaterial;
import org.jeecg.modules.wms.base.material.service.IWmsPackagingMaterialService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 包装耗材
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/goods/wmsPackagingMaterial")
public class WmsPackagingMaterialController extends JeecgController<WmsPackagingMaterial, IWmsPackagingMaterialService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "包装耗材-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsPackagingMaterial>> queryPageList(WmsPackagingMaterial wmsPackagingMaterial,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsPackagingMaterial> queryWrapper = QueryGenerator.initQueryWrapper(wmsPackagingMaterial, req.getParameterMap());
        Page<WmsPackagingMaterial> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "包装耗材-添加")
    @PostMapping(value = "/add")
    public Result<WmsPackagingMaterial> add(@RequestBody WmsPackagingMaterial wmsPackagingMaterial) {
        service.save(wmsPackagingMaterial);
        return Result.OK("添加成功！", wmsPackagingMaterial);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "包装耗材-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsPackagingMaterial> edit(@RequestBody WmsPackagingMaterial wmsPackagingMaterial) {
        service.updateById(wmsPackagingMaterial);
        return Result.OK("编辑成功!", wmsPackagingMaterial);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "包装耗材-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "包装耗材-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsPackagingMaterial> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsPackagingMaterial wmsPackagingMaterial = service.getById(id);
        if (wmsPackagingMaterial == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsPackagingMaterial);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsPackagingMaterial wmsPackagingMaterial) {
        return super.exportXls(request, wmsPackagingMaterial, WmsPackagingMaterial.class, "包装耗材");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsPackagingMaterial.class);
    }
}

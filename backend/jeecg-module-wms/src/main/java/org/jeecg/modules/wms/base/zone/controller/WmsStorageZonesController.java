package org.jeecg.modules.wms.base.zone.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.base.zone.entity.WmsStorageZones;
import org.jeecg.modules.wms.base.zone.service.IWmsStorageZonesService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;

/**
 * @Description: 库区
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/base/wmsStorageZones")
public class WmsStorageZonesController extends JeecgController<WmsStorageZones, IWmsStorageZonesService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "库区-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsStorageZones>> queryPageList(WmsStorageZones wmsStorageZones,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsStorageZones> queryWrapper = QueryGenerator.initQueryWrapper(wmsStorageZones, req.getParameterMap());
        Page<WmsStorageZones> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "库区-添加")
    @PostMapping(value = "/add")
    public Result<WmsStorageZones> add(@RequestBody WmsStorageZones wmsStorageZones) {
        service.save(wmsStorageZones);
        return Result.OK("添加成功！", wmsStorageZones);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "库区-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsStorageZones> edit(@RequestBody WmsStorageZones wmsStorageZones) {
        service.updateById(wmsStorageZones);
        return Result.OK("编辑成功!", wmsStorageZones);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "库区-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "库区-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsStorageZones> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsStorageZones wmsStorageZones = service.getById(id);
        if (wmsStorageZones == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsStorageZones);
    }

    /**
     * 按仓库查询库区（下拉选择器用）
     */
    @GetMapping(value = "/listByWarehouseId")
    public Result<List<WmsStorageZones>> listByWarehouseId(@RequestParam(name = "warehouseId", required = false) String warehouseId) {
        return Result.OK(service.listByWarehouseId(warehouseId));
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStorageZones wmsStorageZones) {
        return super.exportXls(request, wmsStorageZones, WmsStorageZones.class, "库区");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStorageZones.class);
    }
}

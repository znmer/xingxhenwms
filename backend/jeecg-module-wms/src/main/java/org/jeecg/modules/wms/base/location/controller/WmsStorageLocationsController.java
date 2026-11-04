package org.jeecg.modules.wms.base.location.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.base.location.entity.WmsStorageLocations;
import org.jeecg.modules.wms.base.location.service.IWmsStorageLocationsService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;

/**
 * @Description: 储位
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/base/wmsStorageLocations")
public class WmsStorageLocationsController extends JeecgController<WmsStorageLocations, IWmsStorageLocationsService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "储位-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsStorageLocations>> queryPageList(WmsStorageLocations wmsStorageLocations,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsStorageLocations> queryWrapper = QueryGenerator.initQueryWrapper(wmsStorageLocations, req.getParameterMap());
        Page<WmsStorageLocations> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "储位-添加")
    @PostMapping(value = "/add")
    public Result<WmsStorageLocations> add(@RequestBody WmsStorageLocations wmsStorageLocations) {
        service.save(wmsStorageLocations);
        return Result.OK("添加成功！", wmsStorageLocations);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "储位-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsStorageLocations> edit(@RequestBody WmsStorageLocations wmsStorageLocations) {
        service.updateById(wmsStorageLocations);
        return Result.OK("编辑成功!", wmsStorageLocations);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "储位-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "储位-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsStorageLocations> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsStorageLocations wmsStorageLocations = service.getById(id);
        if (wmsStorageLocations == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsStorageLocations);
    }

    /**
     * 拣选位下拉（上架/拣货页面用）
     *
     * 注意：前端 wave/WmsTasks.data.ts 用 resultField:'records' 取值，
     * 因此这里返回 IPage 结构而不是裸数组，不要改成 List。
     */
    @GetMapping(value = "/listByPickType")
    public Result<IPage<WmsStorageLocations>> listByPickType(@RequestParam(name = "warehouseId", required = false) String warehouseId) {
        List<WmsStorageLocations> list = service.listByPickType(warehouseId);
        Page<WmsStorageLocations> page = new Page<>(1, list.isEmpty() ? 1 : list.size());
        page.setRecords(list);
        page.setTotal(list.size());
        return Result.OK(page);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStorageLocations wmsStorageLocations) {
        return super.exportXls(request, wmsStorageLocations, WmsStorageLocations.class, "储位");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStorageLocations.class);
    }
}

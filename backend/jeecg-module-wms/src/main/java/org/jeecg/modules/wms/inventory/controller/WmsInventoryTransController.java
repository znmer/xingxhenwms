package org.jeecg.modules.wms.inventory.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryTransService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 库存流水
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/inventory/wmsInventoryTrans")
public class WmsInventoryTransController extends JeecgController<WmsInventoryTrans, IWmsInventoryTransService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "库存流水-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsInventoryTrans>> queryPageList(WmsInventoryTrans wmsInventoryTrans,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsInventoryTrans> queryWrapper = QueryGenerator.initQueryWrapper(wmsInventoryTrans, req.getParameterMap());
        Page<WmsInventoryTrans> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "库存流水-添加")
    @PostMapping(value = "/add")
    public Result<WmsInventoryTrans> add(@RequestBody WmsInventoryTrans wmsInventoryTrans) {
        service.save(wmsInventoryTrans);
        return Result.OK("添加成功！", wmsInventoryTrans);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "库存流水-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsInventoryTrans> edit(@RequestBody WmsInventoryTrans wmsInventoryTrans) {
        service.updateById(wmsInventoryTrans);
        return Result.OK("编辑成功!", wmsInventoryTrans);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "库存流水-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "库存流水-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsInventoryTrans> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsInventoryTrans wmsInventoryTrans = service.getById(id);
        if (wmsInventoryTrans == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsInventoryTrans);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsInventoryTrans wmsInventoryTrans) {
        return super.exportXls(request, wmsInventoryTrans, WmsInventoryTrans.class, "库存流水");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsInventoryTrans.class);
    }
}

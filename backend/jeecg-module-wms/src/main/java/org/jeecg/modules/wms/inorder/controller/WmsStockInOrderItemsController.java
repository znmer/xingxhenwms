package org.jeecg.modules.wms.inorder.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrderItemsService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: 入库单明细
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/inorder/wmsStockInOrderItems")
public class WmsStockInOrderItemsController extends JeecgController<WmsStockInOrderItems, IWmsStockInOrderItemsService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "入库单明细-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsStockInOrderItems>> queryPageList(WmsStockInOrderItems wmsStockInOrderItems,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsStockInOrderItems> queryWrapper = QueryGenerator.initQueryWrapper(wmsStockInOrderItems, req.getParameterMap());
        Page<WmsStockInOrderItems> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "入库单明细-添加")
    @PostMapping(value = "/add")
    public Result<WmsStockInOrderItems> add(@RequestBody WmsStockInOrderItems wmsStockInOrderItems) {
        service.save(wmsStockInOrderItems);
        return Result.OK("添加成功！", wmsStockInOrderItems);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "入库单明细-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsStockInOrderItems> edit(@RequestBody WmsStockInOrderItems wmsStockInOrderItems) {
        service.updateById(wmsStockInOrderItems);
        return Result.OK("编辑成功!", wmsStockInOrderItems);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "入库单明细-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "入库单明细-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsStockInOrderItems> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsStockInOrderItems wmsStockInOrderItems = service.getById(id);
        if (wmsStockInOrderItems == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsStockInOrderItems);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStockInOrderItems wmsStockInOrderItems) {
        return super.exportXls(request, wmsStockInOrderItems, WmsStockInOrderItems.class, "入库单明细");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStockInOrderItems.class);
    }
}

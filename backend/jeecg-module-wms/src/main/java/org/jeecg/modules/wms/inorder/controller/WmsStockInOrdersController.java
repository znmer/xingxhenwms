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
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;
import org.jeecg.modules.wms.inorder.service.IWmsInboundService;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrdersService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;

/**
 * @Description: 入库单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/inorder/wmsStockInOrders")
public class WmsStockInOrdersController extends JeecgController<WmsStockInOrders, IWmsStockInOrdersService> {

    @Autowired
    private IWmsInboundService inboundService;

    /**
     * 提交审核（前端以 query 参数传 id）
     */
    @AutoLog(value = "入库单-提交审核")
    @PostMapping(value = "/submitAudit")
    public Result<String> submitAudit(@RequestParam(name = "id") String id) {
        inboundService.submitAudit(id);
        return Result.OK("提交成功!");
    }

    /**
     * 审核（前端把整张表单作为 body 提交，只需 status）
     */
    @AutoLog(value = "入库单-审核")
    @PostMapping(value = "/audit")
    public Result<String> audit(@RequestBody WmsStockInOrders order) {
        if (order.getId() == null) {
            return Result.error("缺少入库单 id");
        }
        inboundService.audit(order.getId(), order.getStatus());
        return Result.OK("审核完成!");
    }

    /**
     * 入库单明细（前端子表 tab 用）
     */
    @GetMapping(value = "/queryWmsStockInOrderItemsByMainId")
    public Result<List<WmsStockInOrderItems>> queryItemsByMainId(
        @RequestParam(name = "id", required = false) String id,
        @RequestParam(name = "orderId", required = false) String orderId) {
        String mainId = orderId != null ? orderId : id;
        return Result.OK(inboundService.listItems(mainId));
    }

    /**
     * 分页列表查询
     */
    @AutoLog(value = "入库单-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsStockInOrders>> queryPageList(WmsStockInOrders wmsStockInOrders,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsStockInOrders> queryWrapper = QueryGenerator.initQueryWrapper(wmsStockInOrders, req.getParameterMap());
        Page<WmsStockInOrders> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "入库单-添加")
    @PostMapping(value = "/add")
    public Result<WmsStockInOrders> add(@RequestBody WmsStockInOrders wmsStockInOrders) {
        service.save(wmsStockInOrders);
        return Result.OK("添加成功！", wmsStockInOrders);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "入库单-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsStockInOrders> edit(@RequestBody WmsStockInOrders wmsStockInOrders) {
        service.updateById(wmsStockInOrders);
        return Result.OK("编辑成功!", wmsStockInOrders);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "入库单-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "入库单-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsStockInOrders> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsStockInOrders wmsStockInOrders = service.getById(id);
        if (wmsStockInOrders == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsStockInOrders);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStockInOrders wmsStockInOrders) {
        return super.exportXls(request, wmsStockInOrders, WmsStockInOrders.class, "入库单");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStockInOrders.class);
    }
}

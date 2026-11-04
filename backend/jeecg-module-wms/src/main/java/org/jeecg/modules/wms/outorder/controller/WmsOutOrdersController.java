package org.jeecg.modules.wms.outorder.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersService;
import org.jeecg.modules.wms.outorder.service.IWmsOutboundService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * @Description: 出库单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/outorder/wmsOutOrders")
public class WmsOutOrdersController extends JeecgController<WmsOutOrders, IWmsOutOrdersService> {

    @Autowired
    private IWmsOutboundService outboundService;

    /**
     * 提交审核（query 参数 id）
     */
    @AutoLog(value = "出库单-提交审核")
    @PostMapping(value = "/submitAudit")
    public Result<String> submitAudit(@RequestParam(name = "id") String id) {
        outboundService.submitAudit(id);
        return Result.OK("提交成功!");
    }

    /**
     * 审核（body 里的 status 决定通过/驳回）
     */
    @AutoLog(value = "出库单-审核")
    @PostMapping(value = "/audit")
    public Result<String> audit(@RequestBody WmsOutOrders order) {
        if (order.getId() == null) {
            return Result.error("缺少出库单 id");
        }
        outboundService.audit(order.getId(), order.getStatus());
        return Result.OK("审核完成!");
    }

    /**
     * 分配库存。前端传 ids（数组）作为 query 参数。
     */
    @AutoLog(value = "出库单-分配库存")
    @PostMapping(value = "/allocateStock")
    public Result<String> allocateStock(HttpServletRequest request) {
        List<String> ids = new ArrayList<>();
        for (String key : new String[]{"ids", "ids[]", "id"}) {
            String[] values = request.getParameterValues(key);
            if (values == null) {
                continue;
            }
            for (String value : values) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                for (String part : value.split(",")) {
                    if (!part.isBlank()) {
                        ids.add(part.trim());
                    }
                }
            }
        }
        if (ids.isEmpty()) {
            return Result.error("请先选择出库单");
        }
        Map<String, List<String>> result = outboundService.allocateStock(ids);
        List<String> failed = result.get("failed");
        String msg = "分配完成，成功 " + result.get("success").size() + " 单";
        if (failed != null && !failed.isEmpty()) {
            msg += "，失败 " + failed.size() + " 单：" + String.join(",", failed);
        }
        return Result.OK(msg);
    }

    /**
     * 出库单明细
     */
    @GetMapping(value = "/queryWmsOutOrdersItemsByMainId")
    public Result<List<WmsOutOrdersItems>> queryItemsByMainId(
        @RequestParam(name = "id", required = false) String id,
        @RequestParam(name = "orderId", required = false) String orderId) {
        return Result.OK(outboundService.listItems(orderId != null ? orderId : id));
    }

    /**
     * 出库分配明细（具体到储位/批次/容器）
     */
    @GetMapping(value = "/queryWmsOutOrdersAllocationByMainId")
    public Result<List<WmsOutOrdersAllocation>> queryAllocationsByMainId(
        @RequestParam(name = "id", required = false) String id,
        @RequestParam(name = "orderId", required = false) String orderId) {
        return Result.OK(outboundService.listAllocations(orderId != null ? orderId : id));
    }

    /**
     * 拣货确认
     */
    @AutoLog(value = "出库单-拣货确认")
    @PostMapping(value = "/confirmPick")
    public Result<String> confirmPick(@RequestParam(name = "id") String id) {
        outboundService.confirmPick(id);
        return Result.OK("拣货完成!");
    }

    /**
     * 取消出库单：释放已占用但未拣货的库存后置为已取消。
     * 已拣货/已发运的单会拒绝，需要走退货入库。
     */
    @AutoLog(value = "出库单-取消")
    @PostMapping(value = "/cancel")
    public Result<String> cancel(@RequestParam(name = "id") String id) {
        outboundService.cancel(id);
        return Result.OK("已取消，占用量已释放!");
    }

    /**
     * 分页列表查询
     */
    @AutoLog(value = "出库单-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsOutOrders>> queryPageList(WmsOutOrders wmsOutOrders,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsOutOrders> queryWrapper = QueryGenerator.initQueryWrapper(wmsOutOrders, req.getParameterMap());
        Page<WmsOutOrders> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "出库单-添加")
    @PostMapping(value = "/add")
    public Result<WmsOutOrders> add(@RequestBody WmsOutOrders wmsOutOrders) {
        service.save(wmsOutOrders);
        return Result.OK("添加成功！", wmsOutOrders);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "出库单-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsOutOrders> edit(@RequestBody WmsOutOrders wmsOutOrders) {
        service.updateById(wmsOutOrders);
        return Result.OK("编辑成功!", wmsOutOrders);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "出库单-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "出库单-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsOutOrders> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsOutOrders wmsOutOrders = service.getById(id);
        if (wmsOutOrders == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsOutOrders);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsOutOrders wmsOutOrders) {
        return super.exportXls(request, wmsOutOrders, WmsOutOrders.class, "出库单");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsOutOrders.class);
    }
}

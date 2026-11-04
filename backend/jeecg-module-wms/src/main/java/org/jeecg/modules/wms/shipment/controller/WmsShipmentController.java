package org.jeecg.modules.wms.shipment.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.shipment.entity.WmsShipmentDetail;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentBizService;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @Description: 发运单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/shipment/wmsShipment")
public class WmsShipmentController extends JeecgController<WmsShipment, IWmsShipmentService> {

    @Autowired
    private IWmsShipmentBizService shipmentBizService;

    /**
     * 按波次生成包裹
     */
    @AutoLog(value = "发运单-按波次生成包裹")
    @PostMapping(value = "/createShipment")
    public Result<List<WmsShipment>> createShipment(HttpServletRequest request) {
        String waveId = request.getParameter("waveId");
        if (waveId == null) {
            waveId = request.getParameter("id");
        }
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        List<WmsShipment> shipments = shipmentBizService.createShipment(waveId);
        return Result.OK("已生成 " + shipments.size() + " 个包裹", shipments);
    }

    /**
     * 波次打包完成
     */
    @AutoLog(value = "发运单-波次打包完成")
    @PostMapping(value = "/completePackByWave")
    public Result<String> completePackByWave(HttpServletRequest request) {
        String waveId = request.getParameter("waveId");
        if (waveId == null) {
            waveId = request.getParameter("id");
        }
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        shipmentBizService.completePackByWave(waveId);
        return Result.OK("打包完成");
    }

    /**
     * 包裹明细
     */
    @GetMapping(value = "/queryWmsShipmentDetailByMainId")
    public Result<List<WmsShipmentDetail>> queryDetailsByMainId(
        @RequestParam(name = "id", required = false) String id,
        @RequestParam(name = "shipmentId", required = false) String shipmentId) {
        return Result.OK(shipmentBizService.listDetails(shipmentId != null ? shipmentId : id));
    }

    private List<String> collectParam(HttpServletRequest request, String... keys) {
        List<String> values = new ArrayList<>();
        for (String key : keys) {
            String[] arr = request.getParameterValues(key);
            if (arr == null) {
                continue;
            }
            for (String value : arr) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                for (String part : value.split(",")) {
                    if (!part.isBlank()) {
                        values.add(part.trim());
                    }
                }
            }
        }
        return values;
    }

    /**
     * 分页列表查询
     */
    @AutoLog(value = "发运单-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsShipment>> queryPageList(WmsShipment wmsShipment,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsShipment> queryWrapper = QueryGenerator.initQueryWrapper(wmsShipment, req.getParameterMap());
        Page<WmsShipment> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "发运单-添加")
    @PostMapping(value = "/add")
    public Result<WmsShipment> add(@RequestBody WmsShipment wmsShipment) {
        service.save(wmsShipment);
        return Result.OK("添加成功！", wmsShipment);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "发运单-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsShipment> edit(@RequestBody WmsShipment wmsShipment) {
        service.updateById(wmsShipment);
        return Result.OK("编辑成功!", wmsShipment);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "发运单-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "发运单-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsShipment> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsShipment wmsShipment = service.getById(id);
        if (wmsShipment == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsShipment);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsShipment wmsShipment) {
        return super.exportXls(request, wmsShipment, WmsShipment.class, "发运单");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsShipment.class);
    }
}

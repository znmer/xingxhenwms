package org.jeecg.modules.wms.shipment.controller;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentBizService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * 运单（/shipment/waybill）
 * <p>
 * 未对接真实承运商接口（顺丰/京东等需要商户资质），因此：
 * - send：生成内部运单号并把包裹置为已发货
 * - printWaybill：返回包裹数据，由前端 LODOP 模板渲染打印
 * 后续接真实承运商时，只需替换 send 里的运单号生成逻辑。
 *
 * @author wms-codegen
 */
@Slf4j
@RestController
@RequestMapping("/shipment/waybill")
public class WmsWaybillController {

    @Autowired
    private IWmsShipmentBizService shipmentBizService;

    /**
     * 发货
     */
    @AutoLog(value = "运单-发货")
    @PostMapping(value = "/send")
    public Result<String> send(HttpServletRequest request) {
        List<String> ids = collect(request);
        if (ids.isEmpty()) {
            return Result.error("请先选择包裹");
        }
        int count = shipmentBizService.ship(ids);
        return Result.OK("已发货 " + count + " 个包裹");
    }

    /**
     * 打印运单：返回运单数据给前端渲染
     */
    @AutoLog(value = "运单-打印")
    @PostMapping(value = "/printWaybill")
    public Result<List<WmsShipment>> printWaybill(HttpServletRequest request) {
        List<String> ids = collect(request);
        if (ids.isEmpty()) {
            return Result.error("请先选择包裹");
        }
        return Result.OK(shipmentBizService.printWaybills(ids));
    }

    private List<String> collect(HttpServletRequest request) {
        List<String> values = new ArrayList<>();
        for (String key : new String[]{"ids", "ids[]", "id", "shipmentIds", "shipmentIds[]"}) {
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
}

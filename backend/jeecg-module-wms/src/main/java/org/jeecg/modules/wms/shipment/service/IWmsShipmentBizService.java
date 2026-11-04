package org.jeecg.modules.wms.shipment.service;

import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.shipment.entity.WmsShipmentDetail;

import java.util.List;

/**
 * 发运编排（打包 -> 生成包裹 -> 发货）。
 *
 * @author wms-codegen
 */
public interface IWmsShipmentBizService {

    /**
     * 按波次生成包裹：一个出库单一个包裹（多包裹策略留待后续按体积/重量拆包）。
     */
    List<WmsShipment> createShipment(String waveId);

    /** 打包完成：波次与出库单转 PACKED，包裹转 PACKED */
    void completePackByWave(String waveId);

    /** 包裹明细 */
    List<WmsShipmentDetail> listDetails(String shipmentId);

    /** 发货：包裹转 SHIPPED，回写出库单实际发货时间 */
    int ship(List<String> shipmentIds);

    /** 打印运单：返回可打印的运单数据（前端用 LODOP 渲染） */
    List<WmsShipment> printWaybills(List<String> shipmentIds);

    /** 波次下的包裹 */
    List<WmsShipment> listByWave(String waveId);

    /** 出库单明细（生成包裹时需要取件数） */
    List<WmsOutOrdersItems> listOrderItems(String orderId);

    /** 波次下的出库单 */
    List<WmsOutOrders> listWaveOrders(String waveId);
}

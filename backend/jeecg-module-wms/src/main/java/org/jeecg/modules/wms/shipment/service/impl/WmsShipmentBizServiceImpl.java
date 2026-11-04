package org.jeecg.modules.wms.shipment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersItemsMapper;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersMapper;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.shipment.entity.WmsShipmentDetail;
import org.jeecg.modules.wms.shipment.mapper.WmsShipmentDetailMapper;
import org.jeecg.modules.wms.shipment.mapper.WmsShipmentMapper;
import org.jeecg.modules.wms.shipment.service.IWmsShipmentBizService;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.mapper.WmsWaveMasterMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @Description: 发运编排实现
 *
 * @author wms-codegen
 */
@Slf4j
@Service
public class WmsShipmentBizServiceImpl implements IWmsShipmentBizService {

    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired
    private WmsShipmentMapper shipmentMapper;

    @Autowired
    private WmsShipmentDetailMapper detailMapper;

    @Autowired
    private WmsOutOrdersMapper outOrdersMapper;

    @Autowired
    private WmsOutOrdersItemsMapper itemsMapper;

    @Autowired
    private WmsWaveMasterMapper waveMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<WmsShipment> createShipment(String waveId) {
        List<WmsOutOrders> orders = listWaveOrders(waveId);
        if (orders.isEmpty()) {
            throw new JeecgBootException("波次下没有出库单，无法生成包裹");
        }
        long exists = shipmentMapper.selectCount(new QueryWrapper<WmsShipment>().eq("wave_id", waveId));
        if (exists > 0) {
            throw new JeecgBootException("该波次已生成包裹，请勿重复操作");
        }
        List<WmsShipment> created = new ArrayList<>();
        String stamp = LocalDateTime.now().format(NO_FORMAT);
        int seq = 1;
        for (WmsOutOrders order : orders) {
            if (!WmsConstants.Out.PICKED.equals(order.getStatus())
                && !WmsConstants.Out.PACKING.equals(order.getStatus())
                && !WmsConstants.Out.PACKED.equals(order.getStatus())) {
                throw new JeecgBootException("出库单 " + order.getOrderNo() + " 未拣货完成，不能打包");
            }
            WmsShipment shipment = new WmsShipment();
            shipment.setShipmentNo("PKG" + stamp + seq++);
            shipment.setOrderId(order.getId());
            shipment.setWaveId(waveId);
            shipment.setStatus(WmsConstants.Shipment.CREATED);
            shipment.setToAddress(order.getShippingAddress());
            shipment.setContact(order.getContact());
            shipmentMapper.insert(shipment);

            for (WmsOutOrdersItems item : listOrderItems(order.getId())) {
                WmsShipmentDetail detail = new WmsShipmentDetail();
                detail.setShipmentId(shipment.getId())
                    .setOrderId(order.getId())
                    .setOrderItemId(item.getId())
                    .setSkuId(item.getSkuId())
                    .setQuantity(item.getPickedQuantity() == null ? item.getExpectedQuantity() : item.getPickedQuantity());
                detailMapper.insert(detail);
            }
            order.setStatus(WmsConstants.Out.PACKING);
            outOrdersMapper.updateById(order);
            created.add(shipment);
        }
        WmsWaveMaster wave = waveMapper.selectById(waveId);
        if (wave != null) {
            wave.setStatus(WmsConstants.Wave.PACKING);
            waveMapper.updateById(wave);
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePackByWave(String waveId) {
        List<WmsShipment> shipments = listByWave(waveId);
        if (shipments.isEmpty()) {
            throw new JeecgBootException("该波次还没有包裹，请先生成包裹");
        }
        for (WmsShipment shipment : shipments) {
            shipment.setStatus(WmsConstants.Shipment.PACKED);
            shipmentMapper.updateById(shipment);
            WmsOutOrders order = outOrdersMapper.selectById(shipment.getOrderId());
            if (order != null) {
                order.setStatus(WmsConstants.Out.PACKED);
                outOrdersMapper.updateById(order);
            }
        }
        WmsWaveMaster wave = waveMapper.selectById(waveId);
        if (wave != null) {
            wave.setStatus(WmsConstants.Wave.PACKED);
            waveMapper.updateById(wave);
        }
    }

    @Override
    public List<WmsShipmentDetail> listDetails(String shipmentId) {
        if (shipmentId == null) {
            return new ArrayList<>();
        }
        return detailMapper.selectList(new QueryWrapper<WmsShipmentDetail>().eq("shipment_id", shipmentId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int ship(List<String> shipmentIds) {
        if (shipmentIds == null || shipmentIds.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (WmsShipment shipment : shipmentMapper.selectBatchIds(shipmentIds)) {
            if (WmsConstants.Shipment.SHIPPED.equals(shipment.getStatus())) {
                continue;
            }
            if (shipment.getTrackingNo() == null || shipment.getTrackingNo().isEmpty()) {
                // 未对接承运商时先给一个内部运单号，避免发货后无法追溯
                shipment.setTrackingNo("TRK" + LocalDateTime.now().format(NO_FORMAT) + shipment.getShipmentNo());
            }
            shipment.setStatus(WmsConstants.Shipment.SHIPPED);
            shipment.setActualDeparture(new Date());
            shipmentMapper.updateById(shipment);

            WmsOutOrders order = outOrdersMapper.selectById(shipment.getOrderId());
            if (order != null) {
                order.setStatus(WmsConstants.Out.SHIPPED);
                order.setActualShipTime(new Date());
                outOrdersMapper.updateById(order);
            }
            count++;
        }
        return count;
    }

    @Override
    public List<WmsShipment> printWaybills(List<String> shipmentIds) {
        if (shipmentIds == null || shipmentIds.isEmpty()) {
            return new ArrayList<>();
        }
        return shipmentMapper.selectBatchIds(shipmentIds);
    }

    @Override
    public List<WmsShipment> listByWave(String waveId) {
        if (waveId == null) {
            return new ArrayList<>();
        }
        return shipmentMapper.selectList(new QueryWrapper<WmsShipment>().eq("wave_id", waveId));
    }

    @Override
    public List<WmsOutOrdersItems> listOrderItems(String orderId) {
        return itemsMapper.selectList(new QueryWrapper<WmsOutOrdersItems>().eq("order_id", orderId));
    }

    @Override
    public List<WmsOutOrders> listWaveOrders(String waveId) {
        if (waveId == null) {
            return new ArrayList<>();
        }
        return outOrdersMapper.selectList(new QueryWrapper<WmsOutOrders>().eq("wave_id", waveId));
    }
}

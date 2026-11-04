package org.jeecg.modules.wms.outorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryService;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersAllocationMapper;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersItemsMapper;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersMapper;
import org.jeecg.modules.wms.outorder.service.IWmsOutboundService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @Description: 出库链路编排实现
 * <p>
 * 分配与扣减分离的原因：
 * 分配（allocate）只锁可用量，不动实物数量；真正扣减发生在拣货确认。
 * 这样「已分配未拣货」的库存仍然统计在库，符合 WMS 的账面口径，
 * 也避免分配后订单取消导致库存凭空消失。
 * <p>
 * 三个关键不变式（改代码前先读这里）：
 * 1. 一次分配失败必须把本次已占用的量退回去，否则可用量会被永久蚕食；
 * 2. 拣货确认只处理 status=ALLOCATED 的行，重复点击不能重复扣库存；
 * 3. 取消/重分配一律先 release 再改状态，释放逻辑只有 releaseByOrderId 一处。
 *
 * @author wms-codegen
 */
@Slf4j
@Service
public class WmsOutboundServiceImpl implements IWmsOutboundService {

    @Autowired
    private WmsOutOrdersMapper ordersMapper;

    @Autowired
    private WmsOutOrdersItemsMapper itemsMapper;

    @Autowired
    private WmsOutOrdersAllocationMapper allocationMapper;

    @Autowired
    private IWmsInventoryService inventoryService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAudit(String id) {
        WmsOutOrders order = requireOrder(id);
        if (!WmsConstants.Out.CREATED.equals(order.getStatus())
            && !WmsConstants.Out.REJECTED.equals(order.getStatus())) {
            throw new JeecgBootException("只有【已创建】或【审核失败】的出库单可以提交审核，当前：" + order.getStatus());
        }
        if (listItems(id).isEmpty()) {
            throw new JeecgBootException("出库单没有明细，不能提交审核");
        }
        order.setStatus(WmsConstants.Out.SUBMITTED);
        ordersMapper.updateById(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(String id, String status) {
        WmsOutOrders order = requireOrder(id);
        if (!WmsConstants.Out.SUBMITTED.equals(order.getStatus())) {
            throw new JeecgBootException("只有【提交审核】状态的出库单可以审核，当前：" + order.getStatus());
        }
        if (!WmsConstants.Out.APPROVED.equals(status) && !WmsConstants.Out.REJECTED.equals(status)) {
            throw new JeecgBootException("审核结果只能是 APPROVED 或 REJECTED");
        }
        order.setStatus(status);
        ordersMapper.updateById(order);
    }

    @Override
    public Map<String, List<String>> allocateStock(List<String> ids) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        List<String> success = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        result.put("success", success);
        result.put("failed", failed);
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        for (String id : ids) {
            WmsOutOrders order = ordersMapper.selectById(id);
            if (order == null) {
                failed.add(id);
                continue;
            }
            if (!isAllocatable(order.getStatus())) {
                log.warn("出库单 {} 状态为 {}，跳过分配", order.getOrderNo(), order.getStatus());
                failed.add(order.getOrderNo());
                continue;
            }
            // 单张单一个事务：中途任何异常都回滚到「分配前」，不会留下半套占用
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            try {
                Boolean ok = tx.execute(status -> allocateOneOrder(order));
                (Boolean.TRUE.equals(ok) ? success : failed).add(order.getOrderNo());
            } catch (Exception e) {
                log.error("出库单 {} 分配异常，已回滚", order.getOrderNo(), e);
                failed.add(order.getOrderNo());
            }
        }
        return result;
    }

    @Override
    public List<WmsOutOrdersItems> listItems(String orderId) {
        if (orderId == null) {
            return Collections.emptyList();
        }
        return itemsMapper.selectList(new QueryWrapper<WmsOutOrdersItems>()
            .eq("order_id", orderId)
            .orderByAsc("create_time"));
    }

    @Override
    public List<WmsOutOrdersAllocation> listAllocations(String orderId) {
        if (orderId == null) {
            return Collections.emptyList();
        }
        return allocationMapper.selectList(new QueryWrapper<WmsOutOrdersAllocation>()
            .eq("order_id", orderId)
            .orderByAsc("location_code"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmPick(String orderId) {
        WmsOutOrders order = requireOrder(orderId);
        if (!WmsConstants.Out.ALLOCATED.equals(order.getStatus())
            && !WmsConstants.Out.PICKING.equals(order.getStatus())) {
            throw new JeecgBootException("只有【已分配】或【拣货中】的出库单可以拣货确认，当前：" + order.getStatus());
        }
        // 幂等的关键：只取还没拣过的分配行。重复点击时这里为空，直接拒绝，不会二次扣减
        List<WmsOutOrdersAllocation> pending = new ArrayList<>();
        for (WmsOutOrdersAllocation allocation : listAllocations(orderId)) {
            if (WmsConstants.Out.ALLOCATED.equals(allocation.getStatus())) {
                pending.add(allocation);
            }
        }
        if (pending.isEmpty()) {
            throw new JeecgBootException("该出库单没有待拣货的分配记录（可能已完成拣货），请勿重复确认");
        }
        for (WmsOutOrdersAllocation allocation : pending) {
            allocation.setPickedQuantity(allocation.getAllocatedQuantity());
        }
        // 先扣库存（内部按分配行做条件 UPDATE），全部成功后才把分配行置为已拣
        inventoryService.confirmPick(pending);
        for (WmsOutOrdersAllocation allocation : pending) {
            allocation.setStatus(WmsConstants.Out.PICKED);
            allocationMapper.updateById(allocation);
        }
        refreshItemsPicked(orderId);

        order.setStatus(WmsConstants.Out.PICKED);
        ordersMapper.updateById(order);
        log.info("出库单 {} 拣货确认完成，共 {} 条分配行", order.getOrderNo(), pending.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String id) {
        WmsOutOrders order = requireOrder(id);
        String status = order.getStatus();
        // 已拣货之后的库存已经出库，不允许「取消」把它凭空加回来；要走退货入库
        if (WmsConstants.Out.PICKED.equals(status) || WmsConstants.Out.PACKED.equals(status)
            || WmsConstants.Out.SHIPPED.equals(status)) {
            throw new JeecgBootException("出库单已拣货/已发运，不能取消（请走退货入库流程），当前：" + status);
        }
        Set<String> cancelable = new HashSet<>(Arrays.asList(
            WmsConstants.Out.CREATED, WmsConstants.Out.SUBMITTED, WmsConstants.Out.REJECTED,
            WmsConstants.Out.APPROVED, WmsConstants.Out.ALLOCATED,
            WmsConstants.Out.ALLOCATED_FAILED, WmsConstants.Out.PICKING, WmsConstants.Out.PACKING));
        if (!cancelable.contains(status)) {
            throw new JeecgBootException("当前状态不能取消：" + status);
        }
        // 已分配/拣货中的单必须先把占用退回去，否则可用量就漏了
        int released = inventoryService.releaseByOrderId(order.getId());
        resetItemsAllocated(order.getId());
        order.setStatus(WmsConstants.Out.CANCELED);
        ordersMapper.updateById(order);
        log.info("出库单 {} 已取消，释放占用量 {}", order.getOrderNo(), released);
    }

    // ------------------------------------------------------------------ 私有

    private boolean isAllocatable(String status) {
        // 分配失败的单允许直接重试，不必退回审核
        return WmsConstants.Out.APPROVED.equals(status)
            || WmsConstants.Out.ALLOCATED_FAILED.equals(status);
    }

    /**
     * 单张出库单的分配（在调用方提供的事务内执行）。
     * <p>
     * 先释放历史占用再重新分配，保证重复点「分配库存」不会把量占两遍；
     * 本轮只要有任何一条明细分配不足，就把本轮占用全部退回并标 ALLOCATED_FAILED，
     * 不做「静默少发」。
     */
    private Boolean allocateOneOrder(WmsOutOrders order) {
        // 幂等前置：清掉上一次残留的占用（正常情况下已经是空的）
        inventoryService.releaseByOrderId(order.getId());
        resetItemsAllocated(order.getId());

        boolean allOk = true;
        for (WmsOutOrdersItems item : listItems(order.getId())) {
            int need = safe(item.getExpectedQuantity());
            if (need <= 0) {
                continue;
            }
            List<WmsOutOrdersAllocation> created = inventoryService.allocate(
                order.getId(), order.getWarehouseId(), Collections.singletonList(item));
            int got = created.stream().mapToInt(a -> safe(a.getAllocatedQuantity())).sum();
            item.setAllocatedQuantity(got);
            if (got < need) {
                allOk = false;
                item.setStatus(WmsConstants.Out.ALLOCATED_FAILED);
                log.warn("出库单 {} 商品 {} 分配不足：需求 {}，实得 {}，缺口 {}",
                    order.getOrderNo(), item.getSkuId(), need, got, need - got);
            } else {
                item.setStatus(WmsConstants.Out.ALLOCATED);
            }
            itemsMapper.updateById(item);
        }

        if (!allOk) {
            // 整单失败：把本轮已经占用的量退回去，明细分配量归零，状态标失败
            int released = inventoryService.releaseByOrderId(order.getId());
            resetItemsAllocated(order.getId());
            for (WmsOutOrdersItems item : listItems(order.getId())) {
                item.setStatus(WmsConstants.Out.ALLOCATED_FAILED);
                itemsMapper.updateById(item);
            }
            order.setStatus(WmsConstants.Out.ALLOCATED_FAILED);
            log.warn("出库单 {} 分配失败，已释放本轮占用 {}", order.getOrderNo(), released);
        } else {
            order.setStatus(WmsConstants.Out.ALLOCATED);
        }
        ordersMapper.updateById(order);
        return allOk;
    }

    /**
     * 按分配行重算每条明细的已分配量（释放后归零）。以分配表为准，不信任历史字段。
     */
    private void resetItemsAllocated(String orderId) {
        Map<String, Integer> bySku = new LinkedHashMap<>();
        for (WmsOutOrdersAllocation allocation : listAllocations(orderId)) {
            if (!WmsConstants.Out.ALLOCATED.equals(allocation.getStatus())) {
                continue;
            }
            bySku.merge(allocation.getOrderItemId(), safe(allocation.getAllocatedQuantity()), Integer::sum);
        }
        for (WmsOutOrdersItems item : listItems(orderId)) {
            item.setAllocatedQuantity(bySku.getOrDefault(item.getId(), 0));
            itemsMapper.updateById(item);
        }
    }

    /**
     * 按分配行重算明细的已拣数量。
     */
    private void refreshItemsPicked(String orderId) {
        Map<String, Integer> byItem = new LinkedHashMap<>();
        for (WmsOutOrdersAllocation allocation : listAllocations(orderId)) {
            if (!WmsConstants.Out.PICKED.equals(allocation.getStatus())) {
                continue;
            }
            byItem.merge(allocation.getOrderItemId(),
                allocation.getPickedQuantity() == null ? 0 : allocation.getPickedQuantity(), Integer::sum);
        }
        for (WmsOutOrdersItems item : listItems(orderId)) {
            int picked = byItem.getOrDefault(item.getId(), 0);
            item.setPickedQuantity(picked);
            item.setStatus(picked >= safe(item.getExpectedQuantity())
                ? WmsConstants.Out.PICKED : WmsConstants.Out.PICKING);
            itemsMapper.updateById(item);
        }
    }

    private WmsOutOrders requireOrder(String id) {
        WmsOutOrders order = ordersMapper.selectById(id);
        if (order == null) {
            throw new JeecgBootException("出库单不存在：" + id);
        }
        return order;
    }

    private int safe(Integer value) {
        return value == null ? 0 : value;
    }
}

package org.jeecg.modules.wms.inorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.base.location.entity.WmsStorageLocations;
import org.jeecg.modules.wms.base.location.mapper.WmsStorageLocationsMapper;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrderItemsMapper;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrdersMapper;
import org.jeecg.modules.wms.inorder.service.IWmsInboundService;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksMapper;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksRecordsMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * @Description: 入库链路编排实现
 * <p>
 * 状态机（取自字典 asn_status）：
 * INITIAL -> SUBMITTED -> APPROVED -> RECEIVING -> RECEIVED -> PUTAWAYING -> PUTAWAYED
 * 任一步校验失败都抛 JeecgBootException，由 @Transactional 整体回滚，
 * 不会出现「库存加了但单头还是收货中」这种半完成状态。
 *
 * @author wms-codegen
 */
@Slf4j
@Service
public class WmsInboundServiceImpl implements IWmsInboundService {

    @Autowired
    private WmsStockInOrdersMapper ordersMapper;

    @Autowired
    private WmsStockInOrderItemsMapper itemsMapper;

    @Autowired
    private WmsTasksMapper tasksMapper;

    @Autowired
    private WmsTasksRecordsMapper recordsMapper;

    @Autowired
    private WmsStorageLocationsMapper locationsMapper;

    @Autowired
    private IWmsInventoryService inventoryService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAudit(String id) {
        WmsStockInOrders order = requireOrder(id);
        String status = order.getStatus();
        if (!WmsConstants.Asn.INITIAL.equals(status) && !WmsConstants.Asn.REJECTED.equals(status)) {
            throw new JeecgBootException("只有【初始】或【审核失败】的入库单可以提交审核，当前状态：" + status);
        }
        List<WmsStockInOrderItems> items = listItems(id);
        if (items.isEmpty()) {
            throw new JeecgBootException("入库单没有明细，不能提交审核");
        }
        order.setStatus(WmsConstants.Asn.SUBMITTED);
        ordersMapper.updateById(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(String id, String status) {
        WmsStockInOrders order = requireOrder(id);
        if (!WmsConstants.Asn.SUBMITTED.equals(order.getStatus())) {
            throw new JeecgBootException("只有【提交审核】状态的入库单可以审核，当前状态：" + order.getStatus());
        }
        if (!WmsConstants.Asn.APPROVED.equals(status) && !WmsConstants.Asn.REJECTED.equals(status)) {
            throw new JeecgBootException("审核结果只能是 APPROVED 或 REJECTED");
        }
        order.setStatus(status);
        ordersMapper.updateById(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createReceiveTasks(List<String> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return;
        }
        for (String orderId : orderIds) {
            WmsStockInOrders order = requireOrder(orderId);
            if (!WmsConstants.Asn.APPROVED.equals(order.getStatus())) {
                throw new JeecgBootException("入库单 " + order.getOrderNumber() + " 未审核通过，不能创建收货任务");
            }
            List<WmsStockInOrderItems> items = listItems(orderId);
            int seq = 1;
            for (WmsStockInOrderItems item : items) {
                WmsTasks task = new WmsTasks();
                task.setTaskNumber(order.getOrderNumber() + "-R" + seq++);
                task.setTaskType(WmsConstants.TaskType.RECEIVING);
                task.setTaskStatus(WmsConstants.Task.CREATED);
                task.setProductId(item.getProductId());
                task.setQuantity(item.getExpectedQuantity());
                task.setCompletedQuantity(0);
                task.setStockInOrderId(orderId);
                task.setStockInOrderItemId(item.getId());
                task.setSourceWarehouseId(order.getWarehouseId());
                task.setTargetWarehouseId(order.getWarehouseId());
                tasksMapper.insert(task);
                // 明细进入收货中
                item.setStatus(WmsConstants.Asn.RECEIVING);
                itemsMapper.updateById(item);
            }
            order.setStatus(WmsConstants.Asn.RECEIVING);
            ordersMapper.updateById(order);
            log.info("入库单 {} 已创建 {} 条收货任务", order.getOrderNumber(), items.size());
        }
    }

    @Override
    public List<WmsStockInOrderItems> listItems(String orderId) {
        if (orderId == null) {
            return Collections.emptyList();
        }
        return itemsMapper.selectList(new QueryWrapper<WmsStockInOrderItems>()
            .eq("order_id", orderId)
            .orderByAsc("create_time"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(WmsTasksRecords record) {
        int qty = record.getExecQuantity() == null ? 0 : record.getExecQuantity();
        if (qty <= 0) {
            throw new JeecgBootException("收货数量必须大于 0");
        }
        WmsStockInOrderItems item = itemsMapper.selectById(record.getStockInOrderItemId());
        if (item == null) {
            throw new JeecgBootException("找不到入库明细：" + record.getStockInOrderItemId());
        }
        WmsStockInOrders order = requireOrder(item.getOrderId());
        if (!WmsConstants.Asn.RECEIVING.equals(order.getStatus())) {
            throw new JeecgBootException("只有【收货中】的入库单可以收货，请先创建收货任务，当前状态：" + order.getStatus());
        }
        String targetLocation = record.getTargetLocationCode();
        if (targetLocation == null || targetLocation.isEmpty()) {
            targetLocation = resolveReceivingLocation(order.getWarehouseId());
            record.setTargetLocationCode(targetLocation);
        }

        // 1. 原子累计收货量：把「累计不超过预期」写进 WHERE，由数据库判断并发下是否超收。
        //    之前是先查后改（read-modify-write），两个收货员同时提交会互相覆盖，也拦不住超收。
        int affected = itemsMapper.update(null, new UpdateWrapper<WmsStockInOrderItems>()
            .setSql("received_quantity = IFNULL(received_quantity, 0) + " + qty)
            .eq("id", item.getId())
            .apply("IFNULL(received_quantity, 0) + {0} <= IFNULL(expected_quantity, 0)", qty));
        if (affected == 0) {
            WmsStockInOrderItems latest = itemsMapper.selectById(item.getId());
            int expected = latest == null ? 0 : safeInt(latest.getExpectedQuantity());
            int receivedNow = latest == null ? 0 : safeInt(latest.getReceivedQuantity());
            throw new JeecgBootException("收货数量超出入库单预期：预期 " + expected
                + "，已收 " + receivedNow + "，本次 " + qty);
        }

        // 2. 收货入库：先进收货暂存位，上架时才移到存储位
        WmsInventory seed = new WmsInventory();
        seed.setProductId(item.getProductId())
            .setLocationCode(targetLocation)
            .setBatchNumber(record.getBatchNumber())
            .setWarehouseId(order.getWarehouseId())
            .setOwnerId(order.getOwnerId());
        inventoryService.inbound(seed, qty, WmsConstants.Trans.RECEIVING, order.getOrderNumber());

        // 3. 明细状态：以库里的累计值为准，不在内存里自己加
        WmsStockInOrderItems latest = itemsMapper.selectById(item.getId());
        int received = safeInt(latest.getReceivedQuantity());
        latest.setStatus(received >= safeInt(latest.getExpectedQuantity())
            ? WmsConstants.Asn.RECEIVED : WmsConstants.Asn.RECEIVING);
        itemsMapper.updateById(latest);

        // 4. 作业记录（幂等由前端一次提交保证，重复提交会多记一条记录但不重复加库存以外的单据状态）
        record.setTaskType(WmsConstants.TaskType.RECEIVING);
        if (record.getTaskNumber() == null) {
            record.setTaskNumber("RCV-" + order.getOrderNumber());
        }
        if (record.getOperationTime() == null) {
            record.setOperationTime(new Date());
        }
        recordsMapper.insert(record);

        // 5. 任务进度
        if (record.getTaskId() != null) {
            finishTask(record.getTaskId(), qty);
        }

        // 6. 单头汇总
        refreshOrderTotals(order);
        if (allItemsInState(order.getId(), WmsConstants.Asn.RECEIVED)) {
            order.setStatus(WmsConstants.Asn.RECEIVED);
            ordersMapper.updateById(order);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void putaway(WmsTasksRecords record) {
        int qty = record.getExecQuantity() == null ? 0 : record.getExecQuantity();
        if (qty <= 0) {
            throw new JeecgBootException("上架数量必须大于 0");
        }
        WmsStockInOrderItems item = itemsMapper.selectById(record.getStockInOrderItemId());
        if (item == null) {
            throw new JeecgBootException("找不到入库明细：" + record.getStockInOrderItemId());
        }
        WmsStockInOrders order = requireOrder(item.getOrderId());
        if (record.getTargetLocationCode() == null || record.getTargetLocationCode().isEmpty()) {
            throw new JeecgBootException("上架必须指定目标储位");
        }
        String sourceLocation = record.getSourceLocationCode();
        if (sourceLocation == null || sourceLocation.isEmpty()) {
            sourceLocation = resolveReceivingLocation(order.getWarehouseId());
        }

        // 1. 原子累计上架量：上架总量不能超过实际收货量，否则会把没收到的货架上货架
        int shelfAffected = itemsMapper.update(null, new UpdateWrapper<WmsStockInOrderItems>()
            .setSql("shelved_quantity = IFNULL(shelved_quantity, 0) + " + qty)
            .eq("id", item.getId())
            .apply("IFNULL(shelved_quantity, 0) + {0} <= IFNULL(received_quantity, 0)", qty));
        if (shelfAffected == 0) {
            WmsStockInOrderItems latestItem = itemsMapper.selectById(item.getId());
            int receivedQty = latestItem == null ? 0 : safeInt(latestItem.getReceivedQuantity());
            int shelvedNow = latestItem == null ? 0 : safeInt(latestItem.getShelvedQuantity());
            throw new JeecgBootException("上架数量超过已收货数量：已收 " + receivedQty
                + "，已上架 " + shelvedNow + "，本次 " + qty);
        }

        // 2. 从收货位扣减
        WmsInventory source = inventoryService.getOne(new QueryWrapper<WmsInventory>()
            .eq("product_id", item.getProductId())
            .eq("location_code", sourceLocation)
            .eq(record.getBatchNumber() != null, "batch_number", record.getBatchNumber())
            .last("limit 1"), false);
        if (source == null) {
            throw new JeecgBootException("收货位 " + sourceLocation + " 上没有该商品的库存，无法上架");
        }
        inventoryService.transferOut(source, qty, order.getOrderNumber(), WmsConstants.Trans.PUTAWAY);

        // 3. 加到目标存储位（同一事务，扣加成对，不会凭空多货）
        WmsInventory target = new WmsInventory();
        target.setProductId(item.getProductId())
            .setLocationCode(record.getTargetLocationCode())
            .setBatchNumber(record.getBatchNumber())
            .setWarehouseId(order.getWarehouseId())
            .setOwnerId(order.getOwnerId());
        inventoryService.inbound(target, qty, WmsConstants.Trans.PUTAWAY, order.getOrderNumber());

        // 4. 明细状态：同样以库里累计值为准
        WmsStockInOrderItems latestItem = itemsMapper.selectById(item.getId());
        int shelved = safeInt(latestItem.getShelvedQuantity());
        latestItem.setStatus(shelved >= safeInt(latestItem.getReceivedQuantity())
            ? WmsConstants.Asn.PUTAWAYED : WmsConstants.Asn.RECEIVED);
        itemsMapper.updateById(latestItem);

        record.setTaskType(WmsConstants.TaskType.PUTAWAY);
        record.setSourceLocationCode(sourceLocation);
        if (record.getOperationTime() == null) {
            record.setOperationTime(new Date());
        }
        recordsMapper.insert(record);
        if (record.getTaskId() != null) {
            finishTask(record.getTaskId(), qty);
        }

        refreshOrderTotals(order);
        if (allItemsInState(order.getId(), WmsConstants.Asn.PUTAWAYED)) {
            order.setStatus(WmsConstants.Asn.PUTAWAYED);
        } else {
            order.setStatus(WmsConstants.Asn.PUTAWAYING);
        }
        ordersMapper.updateById(order);
    }

    @Override
    public IPage<WmsTasks> pageTasks(String taskType, String warehouseId, Integer pageNo, Integer pageSize) {
        return tasksMapper.selectPage(new Page<>(safePage(pageNo), safeSize(pageSize)),
            new QueryWrapper<WmsTasks>()
                .eq(taskType != null, "task_type", taskType)
                .eq(warehouseId != null, "target_warehouse_id", warehouseId)
                .orderByDesc("create_time"));
    }

    @Override
    public IPage<WmsTasksRecords> pageRecords(String taskType, Integer pageNo, Integer pageSize) {
        return recordsMapper.selectPage(new Page<>(safePage(pageNo), safeSize(pageSize)),
            new QueryWrapper<WmsTasksRecords>()
                .eq(taskType != null, "task_type", taskType)
                .orderByDesc("operation_time"));
    }

    // ------------------------------------------------------------------ 私有

    private WmsStockInOrders requireOrder(String id) {
        WmsStockInOrders order = ordersMapper.selectById(id);
        if (order == null) {
            throw new JeecgBootException("入库单不存在：" + id);
        }
        return order;
    }

    /**
     * 收货暂存位：取该仓库第一个类型为收货位的储位。
     * 找不到直接报错而不是静默写空储位，否则库存会落在一个不存在的坐标上。
     */
    private String resolveReceivingLocation(String warehouseId) {
        List<WmsStorageLocations> locations = locationsMapper.selectList(
            new QueryWrapper<WmsStorageLocations>()
                .eq(warehouseId != null, "warehouse_id", warehouseId)
                .eq("location_type", "RECEIVING_LOC")
                .eq("status", "ACTIVE")
                .last("limit 1"));
        if (locations.isEmpty()) {
            throw new JeecgBootException("仓库未配置收货位（location_type=RECEIVING_LOC），无法收货");
        }
        return locations.get(0).getLocationCode();
    }

    private void finishTask(String taskId, int qty) {
        WmsTasks task = tasksMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        int completed = (task.getCompletedQuantity() == null ? 0 : task.getCompletedQuantity()) + qty;
        task.setCompletedQuantity(completed);
        if (completed >= safeInt(task.getQuantity())) {
            task.setTaskStatus(WmsConstants.Task.COMPLETED);
            task.setCompletedAt(new Date());
        } else {
            task.setTaskStatus(WmsConstants.Task.EXECUTING);
        }
        tasksMapper.updateById(task);
    }

    private void refreshOrderTotals(WmsStockInOrders order) {
        List<WmsStockInOrderItems> items = listItems(order.getId());
        int expected = 0, received = 0, shelved = 0, defective = 0;
        for (WmsStockInOrderItems item : items) {
            expected += safeInt(item.getExpectedQuantity());
            received += safeInt(item.getReceivedQuantity());
            shelved += safeInt(item.getShelvedQuantity());
            defective += safeInt(item.getDefectiveQuantity());
        }
        order.setTotalExpectedQuantity(expected);
        order.setTotalReceivedQuantity(received);
        order.setTotalShelvedQuantity(shelved);
        order.setTotalDefectiveQuantity(defective);
    }

    private boolean allItemsInState(String orderId, String status) {
        long notInState = itemsMapper.selectCount(new QueryWrapper<WmsStockInOrderItems>()
            .eq("order_id", orderId)
            .ne("status", status));
        return notInState == 0;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private long safePage(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long safeSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : pageSize;
    }
}

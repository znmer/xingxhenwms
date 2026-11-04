package org.jeecg.modules.wms.inventory.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;
import org.jeecg.modules.wms.inventory.mapper.WmsInventoryMapper;
import org.jeecg.modules.wms.inventory.mapper.WmsInventoryTransMapper;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryService;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersAllocationMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.jeecg.modules.wms.common.WmsNameFiller;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @Description: 库存 Service 实现
 * <p>
 * 库存是本系统唯一需要「防超卖」的地方，因此三条写路径全部走带条件的原子 UPDATE
 * （where available_quantity >= ?）而不是先查后改：并发下由数据库行锁保证
 * 同一批可用量不会被分配两次。
 *
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
@Slf4j
@Service
public class WmsInventoryServiceImpl extends ServiceImpl<WmsInventoryMapper, WmsInventory> implements IWmsInventoryService {

    @Autowired
    private WmsNameFiller nameFiller;

    @Autowired
    private WmsInventoryTransMapper inventoryTransMapper;

    @Autowired
    private WmsOutOrdersAllocationMapper allocationMapper;

    @Override
    public IPage<WmsInventory> queryPage(Page<WmsInventory> page, QueryWrapper<WmsInventory> queryWrapper) {
        IPage<WmsInventory> result = this.page(page, queryWrapper);
        nameFiller.fill(result.getRecords());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inbound(WmsInventory seed, int qty, String transType, String billNo) {
        if (qty <= 0) {
            return;
        }
        WmsInventory exist = this.getOne(dimensionWrapper(seed).last("limit 1"), false);
        if (exist == null) {
            seed.setStockQuantity(qty)
                .setAllocatedQuantity(0)
                .setAvailableQuantity(qty)
                .setStockInTime(new Date());
            if (seed.getIsSellable() == null) {
                seed.setIsSellable(WmsConstants.IS_SELLABLE);
            }
            this.save(seed);
        } else {
            // 已存在则累加，避免同一储位同一批次拆出多行碎片
            baseMapper.update(null, new UpdateWrapper<WmsInventory>()
                .setSql("stock_quantity = stock_quantity + " + qty)
                .setSql("available_quantity = available_quantity + " + qty)
                .eq("id", exist.getId()));
        }
        writeTrans(seed.getProductId(), seed.getLocationCode(), seed.getContainerCode(),
            seed.getBatchNumber(), qty, transType, billNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deduct(WmsInventory inv, int qty, String billNo, String transType) {
        if (qty <= 0) {
            return;
        }
        int affected = baseMapper.update(null, new UpdateWrapper<WmsInventory>()
            .setSql("stock_quantity = stock_quantity - " + qty)
            .setSql("allocated_quantity = GREATEST(allocated_quantity - " + qty + ", 0)")
            .eq("id", inv.getId())
            .ge("stock_quantity", qty));
        if (affected == 0) {
            throw new JeecgBootException("库存扣减失败：储位 " + inv.getLocationCode() + " 实际库存不足");
        }
        writeTrans(inv.getProductId(), inv.getLocationCode(), inv.getContainerCode(),
            inv.getBatchNumber(), -qty, transType, billNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferOut(WmsInventory inv, int qty, String billNo, String transType) {
        if (qty <= 0) {
            return;
        }
        int affected = baseMapper.update(null, new UpdateWrapper<WmsInventory>()
            .setSql("stock_quantity = stock_quantity - " + qty)
            .setSql("available_quantity = available_quantity - " + qty)
            .eq("id", inv.getId())
            .ge("stock_quantity", qty)
            .ge("available_quantity", qty));
        if (affected == 0) {
            throw new JeecgBootException("移库失败：储位 " + inv.getLocationCode() + " 可用库存不足");
        }
        writeTrans(inv.getProductId(), inv.getLocationCode(), inv.getContainerCode(),
            inv.getBatchNumber(), -qty, transType, billNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<WmsOutOrdersAllocation> allocate(String orderId, String warehouseId, List<WmsOutOrdersItems> items) {
        List<WmsOutOrdersAllocation> created = new ArrayList<>();
        if (items == null || items.isEmpty()) {
            return created;
        }
        for (WmsOutOrdersItems item : items) {
            int expected = item.getExpectedQuantity() == null ? 0 : item.getExpectedQuantity();
            int already = item.getAllocatedQuantity() == null ? 0 : item.getAllocatedQuantity();
            int need = expected - already;
            if (need <= 0) {
                continue;
            }
            // FEFO（先到期先出）：效期早的批次优先出库，无有效期（NULL）的排最后，
            // 同效期再按入库时间兜底。之前只按 stock_in_time 排序其实是 FIFO，
            // 会让临期批次一直压在库里。
            List<WmsInventory> stocks = this.list(new QueryWrapper<WmsInventory>()
                .eq("product_id", item.getSkuId())
                .eq(warehouseId != null, "warehouse_id", warehouseId)
                .gt("available_quantity", 0)
                .and(w -> w.eq("is_sellable", WmsConstants.IS_SELLABLE).or().isNull("is_sellable"))
                .last("ORDER BY (expiry_date IS NULL) ASC, expiry_date ASC, stock_in_time ASC"));
            for (WmsInventory inv : stocks) {
                if (need <= 0) {
                    break;
                }
                int take = Math.min(need, inv.getAvailableQuantity());
                // 原子占用：available_quantity 不足 take 时 affected=0，说明被并发抢走，跳过该行
                int affected = baseMapper.update(null, new UpdateWrapper<WmsInventory>()
                    .setSql("allocated_quantity = allocated_quantity + " + take)
                    .setSql("available_quantity = available_quantity - " + take)
                    .eq("id", inv.getId())
                    .ge("available_quantity", take));
                if (affected == 0) {
                    continue;
                }
                WmsOutOrdersAllocation allocation = new WmsOutOrdersAllocation();
                allocation.setOrderId(orderId)
                    .setOrderItemId(item.getId())
                    .setSkuId(item.getSkuId())
                    .setLocationCode(inv.getLocationCode())
                    .setBatchNumber(inv.getBatchNumber())
                    .setContainerCode(inv.getContainerCode())
                    .setAllocatedQuantity(take)
                    .setPickedQuantity(0)
                    .setInventoryId(inv.getId())
                    .setStatus(WmsConstants.Out.ALLOCATED);
                allocationMapper.insert(allocation);
                created.add(allocation);
                need -= take;
            }
            if (need > 0) {
                log.warn("出库明细 {} 分配不足，缺口 {}", item.getId(), need);
            }
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int releaseByOrderId(String orderId) {
        if (orderId == null) {
            return 0;
        }
        // 只释放还没拣货的占用行；已拣货的行库存已经扣掉了，再退就会凭空多货
        List<WmsOutOrdersAllocation> allocations = allocationMapper.selectList(
            new QueryWrapper<WmsOutOrdersAllocation>()
                .eq("order_id", orderId)
                .eq("status", WmsConstants.Out.ALLOCATED));
        int released = 0;
        for (WmsOutOrdersAllocation allocation : allocations) {
            int qty = allocation.getAllocatedQuantity() == null ? 0 : allocation.getAllocatedQuantity();
            if (qty > 0 && allocation.getInventoryId() != null) {
                // 占用时是 available-、allocated+，释放必须严格反向，且不允许把 allocated 减成负数
                int affected = baseMapper.update(null, new UpdateWrapper<WmsInventory>()
                    .setSql("allocated_quantity = allocated_quantity - " + qty)
                    .setSql("available_quantity = available_quantity + " + qty)
                    .eq("id", allocation.getInventoryId())
                    .ge("allocated_quantity", qty));
                if (affected == 0) {
                    log.warn("释放分配 {} 失败：库存行 {} 的已分配量不足 {}", allocation.getId(),
                        allocation.getInventoryId(), qty);
                } else {
                    released += qty;
                }
            }
            // 分配行本身没有「已释放」状态，直接删掉；流水会留痕在 inventory_trans
            allocationMapper.deleteById(allocation.getId());
        }
        if (released > 0) {
            log.info("出库单 {} 释放占用量 {}", orderId, released);
        }
        return released;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmPick(List<WmsOutOrdersAllocation> allocations) {
        if (allocations == null || allocations.isEmpty()) {
            return;
        }
        for (WmsOutOrdersAllocation allocation : allocations) {
            int qty = allocation.getPickedQuantity() != null && allocation.getPickedQuantity() > 0
                ? allocation.getPickedQuantity() : allocation.getAllocatedQuantity();
            if (qty <= 0) {
                continue;
            }
            // 找不到库存行属于数据异常，必须报错回滚，不能 continue 掉（否则分配占了量却没扣货）
            WmsInventory inv = this.getById(allocation.getInventoryId());
            if (inv == null) {
                throw new JeecgBootException("分配明细 " + allocation.getId()
                    + " 对应的库存行不存在：" + allocation.getInventoryId());
            }
            deduct(inv, qty, allocation.getOrderId(), WmsConstants.Trans.OUTBOUND);
        }
    }

    @Override
    public List<WmsInventory> listAvailableByProduct(String productId, String warehouseId) {
        return this.list(new QueryWrapper<WmsInventory>()
            .eq("product_id", productId)
            .eq(warehouseId != null, "warehouse_id", warehouseId)
            .gt("available_quantity", 0)
            .orderByAsc("stock_in_time"));
    }

    /**
     * 维度唯一键：商品 + 储位 + 容器 + 批次
     */
    private QueryWrapper<WmsInventory> dimensionWrapper(WmsInventory seed) {
        QueryWrapper<WmsInventory> wrapper = new QueryWrapper<WmsInventory>()
            .eq("product_id", seed.getProductId())
            .eq("location_code", seed.getLocationCode());
        if (seed.getContainerCode() == null) {
            wrapper.isNull("container_code");
        } else {
            wrapper.eq("container_code", seed.getContainerCode());
        }
        if (seed.getBatchNumber() == null) {
            wrapper.isNull("batch_number");
        } else {
            wrapper.eq("batch_number", seed.getBatchNumber());
        }
        return wrapper;
    }

    private void writeTrans(String productId, String locationCode, String containerCode,
                            String batchNumber, int changeQty, String transType, String billNo) {
        WmsInventoryTrans trans = new WmsInventoryTrans();
        trans.setProductId(productId)
            .setLocationCode(locationCode)
            .setContainerCode(containerCode)
            .setBatchNumber(batchNumber)
            .setChangeQuantity(changeQty)
            .setTransactionType(transType)
            .setReferenceNumber(billNo)
            .setTransactionTime(new Date());
        inventoryTransMapper.insert(trans);
    }
}

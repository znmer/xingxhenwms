package org.jeecg.modules.wms.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;

import java.util.List;

/**
 * @Description: 库存 Service
 * @Author: wms-codegen
 * @Date: 2026-10-29
 */
public interface IWmsInventoryService extends IService<WmsInventory> {

    /**
     * 分页查询（实现类负责补齐联表展示字段）
     */
    IPage<WmsInventory> queryPage(Page<WmsInventory> page, QueryWrapper<WmsInventory> queryWrapper);

    /**
     * 入库上架：向目标储位增加库存并记流水。
     * 同一「商品+储位+容器+批次」自动合并，不产生碎片行。
     *
     * @param seed      库存种子（商品、储位、批次、仓库、货主等维度）
     * @param qty       数量（正数）
     * @param transType 流水类型 {@link org.jeecg.modules.wms.common.WmsConstants.Trans}
     * @param billNo    关联单据号（入库单号 / 出库单号）
     */
    void inbound(WmsInventory seed, int qty, String transType, String billNo);

    /**
     * 出库扣减：从既有库存行扣数量并记流水（拣货确认时调用）
     */
    void deduct(WmsInventory inv, int qty, String billNo, String transType);

    /**
     * 移库扣减：库存从未被分配，因此 stock_quantity 与 available_quantity 同减。
     * <p>
     * 与 {@link #deduct} 的区别：deduct 场景下 available 早在分配环节就扣过了，
     * 这里若再扣 available 就会双扣；反之移库场景若只扣 stock，会留下
     * 「在库 0 但可用 10」的脏数据。两个方法刻意分开，避免一处修好另一处坏掉。
     */
    void transferOut(WmsInventory inv, int qty, String billNo, String transType);

    /**
     * 出库分配：按 FEFO（先到期先出，无有效期排最后，同效期按入库时间兜底）
     * 把出库明细分配到具体库存行。
     * 分配只锁定 available_quantity，不动 stock_quantity，真正扣减在拣货确认时发生。
     *
     * @return 本次生成的分配明细（已落库）；分配不足的明细不会补齐，由调用方判定失败
     */
    List<WmsOutOrdersAllocation> allocate(String orderId, String warehouseId, List<WmsOutOrdersItems> items);

    /**
     * 释放某张出库单尚未拣货（status=ALLOCATED）的占用：
     * 把 allocated_quantity 退还到 available_quantity，并删除分配行。
     * <p>
     * 分配失败、订单取消、重复分配前都必须调用一次，否则可用量会被永久占用
     * ——这是「分配与扣减分离」设计下最容易漏掉的一步。
     *
     * @return 实际释放的总数量
     */
    int releaseByOrderId(String orderId);

    /**
     * 拣货确认：扣减已分配库存（stock_quantity 与 allocated_quantity 同减）。
     * 只接受尚未拣货的分配行，调用方负责做幂等过滤。
     */
    void confirmPick(List<WmsOutOrdersAllocation> allocations);

    /**
     * 按商品查可用库存，便于波次拣货路径规划
     */
    List<WmsInventory> listAvailableByProduct(String productId, String warehouseId);
}

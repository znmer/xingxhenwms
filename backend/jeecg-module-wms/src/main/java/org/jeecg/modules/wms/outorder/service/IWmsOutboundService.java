package org.jeecg.modules.wms.outorder.service;

import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;

import java.util.List;
import java.util.Map;

/**
 * 出库链路编排（提交审核 → 审核 → 分配库存 → 拣货 → 打包 → 发运）。
 *
 * @author wms-codegen
 */
public interface IWmsOutboundService {

    /** 提交审核：CREATED / REJECTED -> SUBMITTED */
    void submitAudit(String id);

    /** 审核：SUBMITTED -> APPROVED / REJECTED */
    void audit(String id, String status);

    /**
     * 批量分配库存。
     * 单张单内部要么全部明细分配成功（ALLOCATED），要么标记 ALLOCATED_FAILED，
     * 不做「部分明细悄无声息地少发」——缺货必须显式暴露出来。
     * <p>
     * 分配失败会把本轮已占用的可用量整体退回；每张单一个独立事务，
     * 一张单失败不影响同批次其他单。
     *
     * @return 处理结果统计：success / failed 单号列表
     */
    Map<String, List<String>> allocateStock(List<String> ids);

    /** 主单下的明细 */
    List<WmsOutOrdersItems> listItems(String orderId);

    /** 主单下的分配明细 */
    List<WmsOutOrdersAllocation> listAllocations(String orderId);

    /**
     * 拣货确认：按分配行扣减库存，单据 ALLOCATED/PICKING -> PICKED。
     * 只处理尚未拣货的分配行，重复调用会拒绝而不是重复扣库存。
     */
    void confirmPick(String orderId);

    /**
     * 取消出库单：释放尚未拣货的占用后置为 CANCELED。
     * 已拣货/已发运的单不允许取消（库存已实际出库，应走退货入库）。
     */
    void cancel(String id);
}

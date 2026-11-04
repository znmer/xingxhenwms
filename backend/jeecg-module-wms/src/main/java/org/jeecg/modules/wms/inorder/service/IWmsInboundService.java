package org.jeecg.modules.wms.inorder.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;

import java.util.List;

/**
 * 入库链路编排（提交审核 → 审核 → 收货任务 → 收货 → 上架）。
 * <p>
 * 单独抽出而不塞进 WmsStockInOrdersService，是因为一条入库链路要横跨
 * 入库单 / 明细 / 任务 / 作业记录 / 库存 / 流水 六张表，放在主单 Service
 * 里会让它同时承担「单头维护」和「流程编排」两种变化原因。
 *
 * @author wms-codegen
 */
public interface IWmsInboundService {

    /** 提交审核：INITIAL / REJECTED -> SUBMITTED */
    void submitAudit(String id);

    /** 审核：SUBMITTED -> APPROVED / REJECTED */
    void audit(String id, String status);

    /** 审核通过后按明细创建收货任务，单头进入 RECEIVING */
    void createReceiveTasks(List<String> orderIds);

    /** 主单下的明细（前端子表 tab 用） */
    List<WmsStockInOrderItems> listItems(String orderId);

    /** 收货：写作业记录 -> 库存入库 -> 明细/单头累计 */
    void receive(WmsTasksRecords record);

    /** 上架：写作业记录 -> 库存移库（收货位 -> 目标位）-> 明细/单头累计 */
    void putaway(WmsTasksRecords record);

    /** 按任务类型分页查任务 */
    IPage<WmsTasks> pageTasks(String taskType, String warehouseId, Integer pageNo, Integer pageSize);

    /** 按任务类型分页查作业记录 */
    IPage<WmsTasksRecords> pageRecords(String taskType, Integer pageNo, Integer pageSize);
}

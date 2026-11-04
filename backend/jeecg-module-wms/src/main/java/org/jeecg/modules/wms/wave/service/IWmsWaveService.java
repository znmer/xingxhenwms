package org.jeecg.modules.wms.wave.service;

import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;

import java.util.List;

/**
 * 波次编排（组波 -> SKU 汇总 -> 拣货任务 -> 拣货 -> 分拣 -> 打包发运）。
 *
 * @author wms-codegen
 */
public interface IWmsWaveService {

    /**
     * 创建波次。
     * orderIds 为空时自动捞取该仓库下「已分配但未进波次」的出库单，
     * 这是仓内最常见的用法：审核分配完，一键组波。
     */
    WmsWaveMaster createWave(String warehouseId, List<String> orderIds);

    /** 波次下的出库单 */
    List<WmsOutOrders> listWaveOrders(String waveId);

    /** 往已有波次追加出库单（重算 SKU 汇总） */
    void addOrders(String waveId, List<String> orderIds);

    /** 从波次移除出库单（重算 SKU 汇总） */
    void removeOrders(String waveId, List<String> orderIds);

    /** 波次 SKU 汇总明细 */
    List<WmsWaveSkuSummary> listSkuSummary(String waveId);

    /** 按 SKU 汇总生成拣货任务 */
    void createPickTasks(String waveId);

    /** 波次下的拣货任务 */
    List<WmsTasks> listPickTasks(String waveId);

    /**
     * 拣货路径：按储位编码排序输出建议拣货顺序。
     * 真实仓库会用巷道坐标做 S 形路径，这里用储位编码字典序作为可运行的近似。
     */
    List<WmsWaveSkuSummary> pickPath(String waveId);

    /** 拣货确认：扣减库存、波次转 PICKED */
    void completePick(String waveId);

    /** 分拣完成：波次转 PACKED，等待打包发运 */
    void completeSorting(String waveId);
}

package org.jeecg.modules.wms.wmstask.entity;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.springframework.format.annotation.DateTimeFormat;
import org.jeecg.common.aspect.annotation.Dict;
import org.jeecgframework.poi.excel.annotation.Excel;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * @Description: 作业任务
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_tasks")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsTasks implements Serializable {
    private static final long serialVersionUID = 1L;

    /** id */
    @TableId(type = IdType.ASSIGN_ID)
    @Excel(name = "id", width = 15)
    private String id;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建人", width = 15)
    private String createBy;

    /** 创建日期 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建日期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Excel(name = "更新人", width = 15)
    private String updateBy;

    /** 更新日期 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Excel(name = "更新日期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    /** 所属部门 */
    @Excel(name = "所属部门", width = 15)
    private String sysOrgCode;

    /** 任务号 */
    @Excel(name = "任务号", width = 15)
    private String taskNumber;

    /** 任务类型 */
    @Excel(name = "任务类型", width = 15, dicCode = "task_type")
    @Dict(dicCode = "task_type")
    private String taskType;

    /** 任务状态 */
    @Excel(name = "任务状态", width = 15)
    private String taskStatus;

    /** 商品id */
    @Excel(name = "商品id", width = 15)
    private String productId;

    /** 数量 */
    @Excel(name = "数量", width = 15)
    private Integer quantity;

    /** 完成数量 */
    @Excel(name = "完成数量", width = 15)
    private Integer completedQuantity;

    /** 来源储位编码 */
    @Excel(name = "来源储位编码", width = 15)
    private String sourceLocationCode;

    /** 目的储位编码 */
    @Excel(name = "目的储位编码", width = 15)
    private String targetLocationCode;

    /** 来源容器编码 */
    @Excel(name = "来源容器编码", width = 15)
    private String sourceContainerCode;

    /** 目的容器编码 */
    @Excel(name = "目的容器编码", width = 15)
    private String targetContainerCode;

    /** 执行人 */
    @Excel(name = "执行人", width = 15)
    private String operator;

    /** 执行时间 */
    @Excel(name = "执行时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operationTime;

    /** 完成时间 */
    @Excel(name = "完成时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date completedAt;

    /** 入库单id */
    @Excel(name = "入库单id", width = 15)
    private String stockInOrderId;

    /** 入库明细id */
    @Excel(name = "入库明细id", width = 15)
    private String stockInOrderItemId;

    /** 波次单id */
    @Excel(name = "波次单id", width = 15)
    private String waveOrderId;

    /** 批次号 */
    @Excel(name = "批次号", width = 15)
    private String batchNumber;

    /** 保质期 */
    @Excel(name = "保质期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private Date expiryDate;

    /** 出库单id */
    @Excel(name = "出库单id", width = 15)
    private String outOrderId;

    /** 波次拣货明细id */
    @Excel(name = "波次拣货明细id", width = 15)
    private String waveSkuSummaryId;

    /** 目的仓库 */
    @Excel(name = "目的仓库", width = 15)
    private String targetWarehouseId;

    /** 来源仓库 */
    @Excel(name = "来源仓库", width = 15)
    private String sourceWarehouseId;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 商品名称 */
    @TableField(exist = false)
    @Excel(name = "商品名称", width = 15)
    private String productName;

    /** 仓库名称 */
    @TableField(exist = false)
    @Excel(name = "仓库名称", width = 15)
    private String warehouseName;

}

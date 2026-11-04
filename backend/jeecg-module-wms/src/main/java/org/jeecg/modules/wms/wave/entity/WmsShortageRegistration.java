package org.jeecg.modules.wms.wave.entity;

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
 * @Description: 缺货登记
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_shortage_registration")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsShortageRegistration implements Serializable {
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

    /** 波次ID */
    @Excel(name = "波次ID", width = 15)
    private String waveId;

    /** 波次拣货明细ID */
    @Excel(name = "波次拣货明细ID", width = 15)
    private String waveSkuSummaryId;

    /** 关联任务ID */
    @Excel(name = "关联任务ID", width = 15)
    private String taskId;

    /** 商品ID */
    @Excel(name = "商品ID", width = 15)
    private String productId;

    /** 储位编码 */
    @Excel(name = "储位编码", width = 15)
    private String sourceLocationCode;

    /** 批次号 */
    @Excel(name = "批次号", width = 15)
    private String batchNumber;

    /** 缺货数量 */
    @Excel(name = "缺货数量", width = 15)
    private Integer shortageQuantity;

    /** 状态(待处理/已补货/已取消) */
    @Excel(name = "状态(待处理/已补货/已取消)", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 处理方式(补货/换货/取消) */
    @Excel(name = "处理方式(补货/换货/取消)", width = 15)
    private String processMethod;

    /** 处理人 */
    @Excel(name = "处理人", width = 15)
    private String processor;

    /** 处理时间 */
    @Excel(name = "处理时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date processTime;

    /** 处理备注 */
    @Excel(name = "处理备注", width = 15)
    private String processRemark;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 商品名称 */
    @TableField(exist = false)
    @Excel(name = "商品名称", width = 15)
    private String productName;

}

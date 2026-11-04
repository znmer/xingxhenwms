package org.jeecg.modules.wms.inventory.entity;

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
 * @Description: 库存流水
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_inventory_trans")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsInventoryTrans implements Serializable {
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

    /** 商品id */
    @Excel(name = "商品id", width = 15)
    private String productId;

    /** 储位编码 */
    @Excel(name = "储位编码", width = 15)
    private String locationCode;

    /** 容器编码 */
    @Excel(name = "容器编码", width = 15)
    private String containerCode;

    /** 变更数量 */
    @Excel(name = "变更数量", width = 15)
    private Integer changeQuantity;

    /** 变更类型 */
    @Excel(name = "变更类型", width = 15, dicCode = "inventory_transaction_type")
    @Dict(dicCode = "inventory_transaction_type")
    private String transactionType;

    /** 关联单据号 */
    @Excel(name = "关联单据号", width = 15)
    private String referenceNumber;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remarks;

    /** 变更时间 */
    @Excel(name = "变更时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date transactionTime;

    /** 批次号 */
    @Excel(name = "批次号", width = 15)
    private String batchNumber;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

}

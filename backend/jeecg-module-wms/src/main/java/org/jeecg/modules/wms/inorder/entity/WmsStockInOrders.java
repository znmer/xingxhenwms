package org.jeecg.modules.wms.inorder.entity;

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
 * @Description: 入库单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_stock_in_orders")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsStockInOrders implements Serializable {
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

    /** 入库单号 */
    @Excel(name = "入库单号", width = 15)
    private String orderNumber;

    /** 入库类型 */
    @Excel(name = "入库类型", width = 15)
    private String orderType;

    /** 来源单号 */
    @Excel(name = "来源单号", width = 15)
    private String sourceNumber;

    /** 货主id */
    @Excel(name = "货主id", width = 15)
    private String ownerId;

    /** 预计到货时间 */
    @Excel(name = "预计到货时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expectedArrivalTime;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remarks;

    /** 预期总数量(冗余字段) */
    @Excel(name = "预期总数量(冗余字段)", width = 15)
    private Integer totalExpectedQuantity;

    /** 实际收货总量 */
    @Excel(name = "实际收货总量", width = 15)
    private Integer totalReceivedQuantity;

    /** 已上架总量 */
    @Excel(name = "已上架总量", width = 15)
    private Integer totalShelvedQuantity;

    /** 不良品总数量(冗余字段) */
    @Excel(name = "不良品总数量(冗余字段)", width = 15)
    private Integer totalDefectiveQuantity;

    /** 仓库 */
    @Excel(name = "仓库", width = 15)
    private String warehouseId;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 货主名称 */
    @TableField(exist = false)
    @Excel(name = "货主名称", width = 15)
    private String ownerName;

    /** 仓库名称 */
    @TableField(exist = false)
    @Excel(name = "仓库名称", width = 15)
    private String warehouseName;

}

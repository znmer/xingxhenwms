package org.jeecg.modules.wms.outorder.entity;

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
 * @Description: 出库单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_out_orders")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsOutOrders implements Serializable {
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

    /** 出库单号 */
    @Excel(name = "出库单号", width = 15)
    private String orderNo;

    /** 出库类型 */
    @Excel(name = "出库类型", width = 15)
    private String orderType;

    /** 订单来源 */
    @Excel(name = "订单来源", width = 15)
    private String orderSource;

    /** 来源单号 */
    @Excel(name = "来源单号", width = 15)
    private String orderSourceNo;

    /** 仓库id */
    @Excel(name = "仓库id", width = 15)
    private String warehouseId;

    /** 货主id */
    @Excel(name = "货主id", width = 15)
    private String ownerId;

    /** 客户id */
    @Excel(name = "客户id", width = 15)
    private String customerId;

    /** 预计发货时间 */
    @Excel(name = "预计发货时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expectedShipTime;

    /** 实际发货时间 */
    @Excel(name = "实际发货时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date actualShipTime;

    /** 总商品数量 */
    @Excel(name = "总商品数量", width = 15)
    private Integer totalQuantity;

    /** 总sku种类数 */
    @Excel(name = "总sku种类数", width = 15)
    private Integer totalSku;

    /** 总重量 */
    @Excel(name = "总重量", width = 15)
    private Integer totalWeight;

    /** 总体积 */
    @Excel(name = "总体积", width = 15)
    private Integer totalVolume;

    /** 承运商编码 */
    @Excel(name = "承运商编码", width = 15)
    private String carrierCode;

    /** 收货人 */
    @Excel(name = "收货人", width = 15)
    private String consignee;

    /** 收货时间 */
    @Excel(name = "收货时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date shippingTime;

    /** 收货地址 */
    @Excel(name = "收货地址", width = 15)
    private String shippingAddress;

    /** 联系方式 */
    @Excel(name = "联系方式", width = 15)
    private String contact;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remark;

    /** 波次id */
    @Excel(name = "波次id", width = 15)
    private String waveId;

    /** 是否创建运单 */
    @Excel(name = "是否创建运单", width = 15)
    private String createdWaybill;

    /** 包裹策略 */
    @Excel(name = "包裹策略", width = 15)
    private String shipmentStrategy;

    /** 收件人省 */
    @Excel(name = "收件人省", width = 15)
    private String shippingProvince;

    /** 收件人市 */
    @Excel(name = "收件人市", width = 15)
    private String shippingCity;

    /** 收件人县区 */
    @Excel(name = "收件人县区", width = 15)
    private String shippingCounty;

    /** 省市区编码 */
    @Excel(name = "省市区编码", width = 15)
    private String region;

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

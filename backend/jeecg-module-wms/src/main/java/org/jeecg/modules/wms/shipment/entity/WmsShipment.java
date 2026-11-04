package org.jeecg.modules.wms.shipment.entity;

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
 * @Description: 发运单
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_shipment")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsShipment implements Serializable {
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

    /** 包裹编码 */
    @Excel(name = "包裹编码", width = 15)
    private String shipmentNo;

    /** 出库单id */
    @Excel(name = "出库单id", width = 15)
    private String orderId;

    /** 波次id */
    @Excel(name = "波次id", width = 15)
    private String waveId;

    /** 包裹类型 */
    @Excel(name = "包裹类型", width = 15, dicCode = "shipment_type")
    @Dict(dicCode = "shipment_type")
    private String shipmentType;

    /** 承运商id */
    @Excel(name = "承运商id", width = 15)
    private String carrierId;

    /** 物流单号 */
    @Excel(name = "物流单号", width = 15)
    private String trackingNo;

    /** 包材id */
    @Excel(name = "包材id", width = 15)
    private String packagingId;

    /** 总重量 */
    @Excel(name = "总重量", width = 15)
    private Double totalWeight;

    /** 重量单位 */
    @Excel(name = "重量单位", width = 15)
    private String weightUnit;

    /** 长 */
    @Excel(name = "长", width = 15)
    private Double sizeLength;

    /** 宽 */
    @Excel(name = "宽", width = 15)
    private Double sizeWidth;

    /** 高 */
    @Excel(name = "高", width = 15)
    private Double sizeHeight;

    /** 尺寸单位 */
    @Excel(name = "尺寸单位", width = 15)
    private String sizeUnit;

    /** 总体积 */
    @Excel(name = "总体积", width = 15)
    private Double totalVolume;

    /** 体积单位 */
    @Excel(name = "体积单位", width = 15)
    private String volumeUnit;

    /** 包裹件数 */
    @Excel(name = "包裹件数", width = 15)
    private Integer packageCount;

    /** 送货地址 */
    @Excel(name = "送货地址", width = 15)
    private String fromAddress;

    /** 收货地址 */
    @Excel(name = "收货地址", width = 15)
    private String toAddress;

    /** 联系方式 */
    @Excel(name = "联系方式", width = 15)
    private String contact;

    /** 预计到达时间 */
    @Excel(name = "预计到达时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date estimatedArrival;

    /** 实际发货时间 */
    @Excel(name = "实际发货时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date actualDeparture;

    /** 实际到达时间 */
    @Excel(name = "实际到达时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date actualArrival;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 打包人 */
    @Excel(name = "打包人", width = 15)
    private String packerId;

    /** 发货人 */
    @Excel(name = "发货人", width = 15)
    private String shipperId;

    /** 运单pdf */
    @Excel(name = "运单pdf", width = 15)
    private String waybillPdf;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 承运商名称 */
    @TableField(exist = false)
    @Excel(name = "承运商名称", width = 15)
    private String carrierName;

}

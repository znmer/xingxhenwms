package org.jeecg.modules.wms.base.product.entity;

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
 * @Description: 商品
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_products")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsProducts implements Serializable {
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

    /** 商品名称 */
    @Excel(name = "商品名称", width = 15)
    private String productName;

    /** 货主id */
    @Excel(name = "货主id", width = 15)
    private String ownerId;

    /** 商品编码 */
    @Excel(name = "商品编码", width = 15)
    private String productCode;

    /** 商品条码 */
    @Excel(name = "商品条码", width = 15)
    private String productBarcode;

    /** 宽 */
    @Excel(name = "宽", width = 15)
    private Double width;

    /** 长 */
    @Excel(name = "长", width = 15)
    private Double length;

    /** 高 */
    @Excel(name = "高", width = 15)
    private Double height;

    /** 体积 */
    @Excel(name = "体积", width = 15)
    private Double volume;

    /** 毛重 */
    @Excel(name = "毛重", width = 15)
    private Double grossWeight;

    /** 净重 */
    @Excel(name = "净重", width = 15)
    private Double netWeight;

    /** 商品一级分类id */
    @Excel(name = "商品一级分类id", width = 15)
    private String categoryId;

    /** 包装规格 */
    @Excel(name = "包装规格", width = 15)
    private String packagingSpec;

    /** 养护周期(天) */
    @Excel(name = "养护周期(天)", width = 15)
    private Integer maintenanceCycle;

    /** 保质期(天) */
    @Excel(name = "保质期(天)", width = 15)
    private Integer shelfLife;

    /** 计量单位 */
    @Excel(name = "计量单位", width = 15)
    private String unit;

    /** 是否保质期管控 */
    @Excel(name = "是否保质期管控", width = 15)
    private Integer isExpiryControlled;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 供应商条码 */
    @Excel(name = "供应商条码", width = 15)
    private String supplierBarcode;

    /** 商品批次 */
    @Excel(name = "商品批次", width = 15)
    private String productBatch;

    /** 商品规格 */
    @Excel(name = "商品规格", width = 15)
    private String productSpec;

    /** 商品品牌 */
    @Excel(name = "商品品牌", width = 15)
    private String productBrand;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

}

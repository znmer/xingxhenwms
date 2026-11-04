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
 * @Description: 波次SKU汇总
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_wave_sku_summary")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsWaveSkuSummary implements Serializable {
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

    /** 波次id */
    @Excel(name = "波次id", width = 15)
    private String waveId;

    /** 商品id */
    @Excel(name = "商品id", width = 15)
    private String skuId;

    /** 货主id */
    @Excel(name = "货主id", width = 15)
    private String ownerId;

    /** 商品条码 */
    @Excel(name = "商品条码", width = 15)
    private String productBarcode;

    /** 储位编码 */
    @Excel(name = "储位编码", width = 15)
    private String locationCode;

    /** 批次号 */
    @Excel(name = "批次号", width = 15)
    private String batchNumber;

    /** 容器编码 */
    @Excel(name = "容器编码", width = 15)
    private String containerCode;

    /** 分配数量 */
    @Excel(name = "分配数量", width = 15)
    private Integer allocatedQuantity;

    /** 拣货数量 */
    @Excel(name = "拣货数量", width = 15)
    private Integer pickedQuantity;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 商品名称 */
    @TableField(exist = false)
    @Excel(name = "商品名称", width = 15)
    private String productName;

}

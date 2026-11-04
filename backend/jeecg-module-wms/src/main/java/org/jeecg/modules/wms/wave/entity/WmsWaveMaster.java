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
 * @Description: 波次
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_wave_master")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsWaveMaster implements Serializable {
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

    /** 波次编号 */
    @Excel(name = "波次编号", width = 15)
    private String waveNo;

    /** 仓库id */
    @Excel(name = "仓库id", width = 15)
    private String warehouseId;

    /** 储区id */
    @Excel(name = "储区id", width = 15)
    private String zoneId;

    /** 波次策略 */
    @Excel(name = "波次策略", width = 15)
    private String waveRuleId;

    /** 订单数量 */
    @Excel(name = "订单数量", width = 15)
    private Integer totalOrders;

    /** sku种类数量 */
    @Excel(name = "sku种类数量", width = 15)
    private Integer totalItems;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remark;

    /** sku数量 */
    @Excel(name = "sku数量", width = 15)
    private Integer totalSkus;

    /** 拣货数量 */
    @Excel(name = "拣货数量", width = 15)
    private Integer pickedQuantity;

    /** 分拣数量 */
    @Excel(name = "分拣数量", width = 15)
    private Integer sortingQuantity;

    /** 分拣订单数 */
    @Excel(name = "分拣订单数", width = 15)
    private Integer sortingOrderQuantity;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** pickPath */
    @Excel(name = "pickPath", width = 15)
    private String pickPath;

    /** pickPathImg */
    @Excel(name = "pickPathImg", width = 15)
    private String pickPathImg;

    /** 仓库名称 */
    @TableField(exist = false)
    @Excel(name = "仓库名称", width = 15)
    private String warehouseName;

}

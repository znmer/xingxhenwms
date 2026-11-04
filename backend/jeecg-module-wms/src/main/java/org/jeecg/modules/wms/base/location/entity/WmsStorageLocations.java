package org.jeecg.modules.wms.base.location.entity;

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
 * @Description: 储位
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_storage_locations")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsStorageLocations implements Serializable {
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

    /** 库位编码 */
    @Excel(name = "库位编码", width = 15)
    private String locationCode;

    /** 储位类别 */
    @Excel(name = "储位类别", width = 15, dicCode = "location_category")
    @Dict(dicCode = "location_category")
    private String locationCategory;

    /** 库位类型 */
    @Excel(name = "库位类型", width = 15)
    private String locationType;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** 所属库区 */
    @Excel(name = "所属库区", width = 15)
    private String zoneId;

    /** 巷道 */
    @Excel(name = "巷道", width = 15)
    private String locationAisle;

    /** 排 */
    @Excel(name = "排", width = 15)
    private String locationLine;

    /** 列 */
    @Excel(name = "列", width = 15)
    private String locationRank;

    /** 层 */
    @Excel(name = "层", width = 15)
    private String locationLayer;

    /** 长 */
    @Excel(name = "长", width = 15)
    private Double locationLength;

    /** 宽 */
    @Excel(name = "宽", width = 15)
    private Double locationWidth;

    /** 容积 */
    @Excel(name = "容积", width = 15)
    private Double locationCapacity;

    /** 承重 */
    @Excel(name = "承重", width = 15)
    private Double loadCapacity;

    /** 是否可售 */
    @Excel(name = "是否可售", width = 15, dicCode = "yn")
    @Dict(dicCode = "yn")
    private String isSellable;

    /** 所属仓库 */
    @Excel(name = "所属仓库", width = 15)
    private String warehouseId;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 仓库名称 */
    @TableField(exist = false)
    @Excel(name = "仓库名称", width = 15)
    private String warehouseName;

    /** 库区名称 */
    @TableField(exist = false)
    @Excel(name = "库区名称", width = 15)
    private String zoneName;

}

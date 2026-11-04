package org.jeecg.modules.wms.base.material.entity;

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
 * @Description: 包装耗材
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_packaging_material")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsPackagingMaterial implements Serializable {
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

    /** 编号 */
    @Excel(name = "编号", width = 15)
    private String materialCode;

    /** 包材类型 */
    @Excel(name = "包材类型", width = 15, dicCode = "material_type")
    @Dict(dicCode = "material_type")
    private String materialType;

    /** 包材名称 */
    @Excel(name = "包材名称", width = 15)
    private String materialName;

    /** 货主id */
    @Excel(name = "货主id", width = 15)
    private String ownerId;

    /** 长 */
    @Excel(name = "长", width = 15)
    private Double length;

    /** 宽 */
    @Excel(name = "宽", width = 15)
    private Double width;

    /** 高 */
    @Excel(name = "高", width = 15)
    private Double height;

    /** 体积 */
    @Excel(name = "体积", width = 15)
    private Double volume;

    /** 重量 */
    @Excel(name = "重量", width = 15)
    private Double weight;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

}

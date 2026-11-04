package org.jeecg.modules.wms.iot.model.entity;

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
 * @Description: IoT物模型
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_product_model")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotProductModel implements Serializable {
    private static final long serialVersionUID = 1L;

    /** id */
    @TableId(type = IdType.ASSIGN_ID)
    @Excel(name = "id", width = 15)
    private String id;

    /** 功能名称 */
    @Excel(name = "功能名称", width = 15)
    private String modelName;

    /** 功能编码 */
    @Excel(name = "功能编码", width = 15)
    private String code;

    /** 功能类型 */
    @Excel(name = "功能类型", width = 15)
    private String type;

    /** 产品编码 */
    @Excel(name = "产品编码", width = 15)
    private String productCode;

    /** 指令 */
    @Excel(name = "指令", width = 15)
    private String command;

    /** 是否传参 */
    @Excel(name = "是否传参", width = 15)
    private Integer needExtraArg;

    /** 参数类型 */
    @Excel(name = "参数类型", width = 15)
    private String argType;

    /** 功能描述 */
    @Excel(name = "功能描述", width = 15)
    private String modelDesc;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建人", width = 15)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /** 更新日期 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Excel(name = "更新日期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    /** 单位 */
    @Excel(name = "单位", width = 15)
    private String unit;

    /** 所属部门 */
    @Excel(name = "所属部门", width = 15)
    private String sysOrgCode;

    /** 租户ID */
    @Excel(name = "租户ID", width = 15)
    private Integer tenantId;

}

package org.jeecg.modules.wms.iot.product.entity;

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
 * @Description: IoT产品
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_product")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotProduct implements Serializable {
    private static final long serialVersionUID = 1L;

    /** id */
    @TableId(type = IdType.ASSIGN_ID)
    @Excel(name = "id", width = 15)
    private String id;

    /** 产品名称 */
    @Excel(name = "产品名称", width = 15)
    private String productName;

    /** 产品编码 */
    @Excel(name = "产品编码", width = 15)
    private String productCode;

    /** 创建日期 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建日期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    @Excel(name = "创建人", width = 15)
    private String createBy;

    /** 更新日期 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @Excel(name = "更新日期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    /** 产品描述 */
    @Excel(name = "产品描述", width = 15)
    private String productDesc;

    /** 认证方式 */
    @Excel(name = "认证方式", width = 15)
    private String authType;

    /** 节点类型 */
    @Excel(name = "节点类型", width = 15)
    private String nodeType;

    /** 连网方式 */
    @Excel(name = "连网方式", width = 15, dicCode = "network_mode")
    @Dict(dicCode = "network_mode")
    private String networkMode;

    /** 产品图片 */
    @Excel(name = "产品图片", width = 15)
    private String imageUrl;

    /** 所属部门 */
    @Excel(name = "所属部门", width = 15)
    private String sysOrgCode;

    /** 租户ID */
    @Excel(name = "租户ID", width = 15)
    private Integer tenantId;

}

package org.jeecg.modules.wms.base.carrier.entity;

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
 * @Description: 承运商
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_carrier")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsCarrier implements Serializable {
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

    /** 承运商编码 */
    @Excel(name = "承运商编码", width = 15)
    private String carrierCode;

    /** 承运商名称 */
    @Excel(name = "承运商名称", width = 15)
    private String carrierName;

    /** 类型 */
    @Excel(name = "类型", width = 15)
    private String carrierType;

    /** 联系人 */
    @Excel(name = "联系人", width = 15)
    private String contactPerson;

    /** 联系电话 */
    @Excel(name = "联系电话", width = 15)
    private String contactPhone;

    /** 邮箱 */
    @Excel(name = "邮箱", width = 15)
    private String contactEmail;

    /** 地址 */
    @Excel(name = "地址", width = 15)
    private String address;

    /** 国家 */
    @Excel(name = "国家", width = 15)
    private String country;

    /** 省 */
    @Excel(name = "省", width = 15)
    private String province;

    /** 市 */
    @Excel(name = "市", width = 15)
    private String city;

    /** 邮政编码 */
    @Excel(name = "邮政编码", width = 15)
    private String postalCode;

    /** 税号 */
    @Excel(name = "税号", width = 15)
    private String taxId;

    /** 银行账号 */
    @Excel(name = "银行账号", width = 15)
    private String bankAccount;

    /** 开户行 */
    @Excel(name = "开户行", width = 15)
    private String bankName;

    /** 账户持有人 */
    @Excel(name = "账户持有人", width = 15)
    private String accountHolder;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

}

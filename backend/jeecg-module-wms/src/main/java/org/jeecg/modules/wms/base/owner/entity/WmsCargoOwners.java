package org.jeecg.modules.wms.base.owner.entity;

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
 * @Description: 货主
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_cargo_owners")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsCargoOwners implements Serializable {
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

    /** 货主编码 */
    @Excel(name = "货主编码", width = 15)
    private String ownerCode;

    /** 货主名称 */
    @Excel(name = "货主名称", width = 15)
    private String ownerName;

    /** 国家 */
    @Excel(name = "国家", width = 15)
    private String country;

    /** 城市 */
    @Excel(name = "城市", width = 15)
    private String city;

    /** 地址 */
    @Excel(name = "地址", width = 15)
    private String address;

    /** 邮编 */
    @Excel(name = "邮编", width = 15)
    private String postalCode;

    /** 邮箱 */
    @Excel(name = "邮箱", width = 15)
    private String email;

    /** 电话 */
    @Excel(name = "电话", width = 15)
    private String phone;

    /** 法人代表 */
    @Excel(name = "法人代表", width = 15)
    private String legalPerson;

    /** 联系人 */
    @Excel(name = "联系人", width = 15)
    private String contactPerson;

    /** 联系人电话 */
    @Excel(name = "联系人电话", width = 15)
    private String contactPhone;

    /** 许可证号码 */
    @Excel(name = "许可证号码", width = 15)
    private String licenseNumber;

    /** 许可证有效期 */
    @Excel(name = "许可证有效期", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private Date licenseValidDate;

    /** 许可证附件 */
    @Excel(name = "许可证附件", width = 15)
    private String licenseAttachment;

    /** 统一社会信用代码 */
    @Excel(name = "统一社会信用代码", width = 15)
    private String usci;

    /** 营业执照附件路径 */
    @Excel(name = "营业执照附件路径", width = 15)
    private String businessLicenseAttachment;

    /** 结算币种 */
    @Excel(name = "结算币种", width = 15)
    private String settlementCurrency;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remarks;

    /** 状态 */
    @Excel(name = "状态", width = 15, dicCode = "wms_status")
    @Dict(dicCode = "wms_status")
    private String status;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

}

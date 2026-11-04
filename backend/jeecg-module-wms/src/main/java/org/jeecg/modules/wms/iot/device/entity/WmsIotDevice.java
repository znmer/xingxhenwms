package org.jeecg.modules.wms.iot.device.entity;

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
 * @Description: IoT设备
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_device")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotDevice implements Serializable {
    private static final long serialVersionUID = 1L;

    /** id */
    @TableId(type = IdType.ASSIGN_ID)
    @Excel(name = "id", width = 15)
    private String id;

    /** 设备名称 */
    @Excel(name = "设备名称", width = 15)
    private String deviceName;

    /** 设备编码 */
    @Excel(name = "设备编码", width = 15)
    private String deviceCode;

    /** 产品编号 */
    @Excel(name = "产品编号", width = 15)
    private String productCode;

    /** 启用/禁用 */
    @Excel(name = "启用/禁用", width = 15, dicCode = "yn")
    @Dict(dicCode = "yn")
    private String isEnable;

    /** 设备备注 */
    @Excel(name = "设备备注", width = 15)
    private String remark;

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

    /** 所属产品 */
    @Excel(name = "所属产品", width = 15)
    private String productName;

    /** 设备状态 */
    @Excel(name = "设备状态", width = 15, dicCode = "device_status_dict")
    @Dict(dicCode = "device_status_dict")
    private Integer deviceStatus;

    /** 仓库编码 */
    @Excel(name = "仓库编码", width = 15)
    private String warehouseCode;

    /** 所属仓库 */
    @Excel(name = "所属仓库", width = 15)
    private String warehouseName;

    /** IP地址 */
    @Excel(name = "IP地址", width = 15)
    private String ipAddr;

    /** 所属部门 */
    @Excel(name = "所属部门", width = 15)
    private String sysOrgCode;

    /** 租户 */
    @Excel(name = "租户", width = 15)
    private Integer tenantId;

}

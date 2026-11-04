package org.jeecg.modules.wms.iot.alert.entity;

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
 * @Description: IoT告警规则
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_alert_rule")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotAlertRule implements Serializable {
    private static final long serialVersionUID = 1L;

    /** id */
    @TableId(type = IdType.ASSIGN_ID)
    @Excel(name = "id", width = 15)
    private String id;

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

    /** 报警规则名称 */
    @Excel(name = "报警规则名称", width = 15)
    private String alertName;

    /** 产品编码 */
    @Excel(name = "产品编码", width = 15)
    private String productCode;

    /** 所属产品 */
    @Excel(name = "所属产品", width = 15)
    private String productName;

    /** 设备编码 */
    @Excel(name = "设备编码", width = 15)
    private String deviceCode;

    /** 关联设备 */
    @Excel(name = "关联设备", width = 15)
    private String deviceName;

    /** 指标编码 */
    @Excel(name = "指标编码", width = 15)
    private String modelCode;

    /** 监控指标 */
    @Excel(name = "监控指标", width = 15)
    private String modelName;

    /** 报警级别 */
    @Excel(name = "报警级别", width = 15, dicCode = "alert_level_dict")
    @Dict(dicCode = "alert_level_dict")
    private String alertLevel;

    /** 运算符 */
    @Excel(name = "运算符", width = 15)
    private String operator;

    /** 阈值 */
    @Excel(name = "阈值", width = 15)
    private Double threshold;

    /** 连续周期 */
    @Excel(name = "连续周期", width = 15)
    private String cycle;

    /** 沉默周期 */
    @Excel(name = "沉默周期", width = 15)
    private String ignoreDuration;

    /** 启用/禁用 */
    @Excel(name = "启用/禁用", width = 15, dicCode = "yn")
    @Dict(dicCode = "yn")
    private String isEnable;

    /** 通知方式 */
    @Excel(name = "通知方式", width = 15)
    private String notifyType;

    /** 租户ID */
    @Excel(name = "租户ID", width = 15)
    private Integer tenantId;

    /** 所属仓库 */
    @Excel(name = "所属仓库", width = 15)
    private String warehouseName;

}

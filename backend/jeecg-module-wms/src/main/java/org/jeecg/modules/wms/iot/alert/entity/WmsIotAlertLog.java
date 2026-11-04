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
 * @Description: IoT告警日志
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_alert_log")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotAlertLog implements Serializable {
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

    /** 报警规则ID */
    @Excel(name = "报警规则ID", width = 15)
    private String ruleId;

    /** 报警规则名称 */
    @Excel(name = "报警规则名称", width = 15)
    private String ruleName;

    /** 报警规则 */
    @Excel(name = "报警规则", width = 15)
    private String ruleInfo;

    /** 报警级别 */
    @Excel(name = "报警级别", width = 15, dicCode = "alert_level_dict")
    @Dict(dicCode = "alert_level_dict")
    private String alertLevel;

    /** 关联设备编码 */
    @Excel(name = "关联设备编码", width = 15)
    private String deviceCode;

    /** 关联设备 */
    @Excel(name = "关联设备", width = 15)
    private String deviceName;

    /** 异常数据 */
    @Excel(name = "异常数据", width = 15)
    private Double alertData;

    /** 处理进度 */
    @Excel(name = "处理进度", width = 15)
    private String processStatus;

    /** 处理时间 */
    @Excel(name = "处理时间", width = 15)
    private String processTime;

    /** 处理方案 */
    @Excel(name = "处理方案", width = 15)
    private String processPlan;

    /** 报警时间 */
    @Excel(name = "报警时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date alertTime;

    /** 通知信息 */
    @Excel(name = "通知信息", width = 15)
    private String notifyInfo;

    /** 备注 */
    @Excel(name = "备注", width = 15)
    private String remark;

    /** 所属产品 */
    @Excel(name = "所属产品", width = 15)
    private String productName;

    /** 所属仓库 */
    @Excel(name = "所属仓库", width = 15)
    private String warehouseName;

    /** 物模型编码 */
    @Excel(name = "物模型编码", width = 15)
    private String modelCode;

    /** 产品编码 */
    @Excel(name = "产品编码", width = 15)
    private String productCode;

    /** 租户ID */
    @Excel(name = "租户ID", width = 15)
    private Integer tenantId;

}

package org.jeecg.modules.wms.iot.monitor.entity;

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
 * @Description: IoT监控配置
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_iot_monitor_config")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsIotMonitorConfig implements Serializable {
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

    /** 产品编码 */
    @Excel(name = "产品编码", width = 15)
    private String productCode;

    /** 产品名称 */
    @Excel(name = "产品名称", width = 15)
    private String productName;

    /** 设备编码 */
    @Excel(name = "设备编码", width = 15)
    private String deviceCode;

    /** 设备名称 */
    @Excel(name = "设备名称", width = 15)
    private String deviceName;

    /** 物模型编码 */
    @Excel(name = "物模型编码", width = 15)
    private String modelCode;

    /** 物模型名称 */
    @Excel(name = "物模型名称", width = 15)
    private String modelName;

    /** 单位 */
    @Excel(name = "单位", width = 15)
    private String unit;

    /** 租户ID */
    @Excel(name = "租户ID", width = 15)
    private Integer tenantId;

    /** 设备及仓库名 */
    @Excel(name = "设备及仓库名", width = 15)
    private String deviceWithWarehouseName;

}

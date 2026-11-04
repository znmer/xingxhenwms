package org.jeecg.modules.wms.inventory.entity;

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
 * @Description: 库存
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Data
@TableName("wms_inventory")
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
public class WmsInventory implements Serializable {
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

    /** 商品id */
    @Excel(name = "商品id", width = 15)
    private String productId;

    /** 储位编码 */
    @Excel(name = "储位编码", width = 15)
    private String locationCode;

    /** 容器编码 */
    @Excel(name = "容器编码", width = 15)
    private String containerCode;

    /** 在库数量 */
    @Excel(name = "在库数量", width = 15)
    private Integer stockQuantity;

    /** 分配数量 */
    @Excel(name = "分配数量", width = 15)
    private Integer allocatedQuantity;

    /** 可用数量 */
    @Excel(name = "可用数量", width = 15)
    private Integer availableQuantity;

    /** 批号  */
    @Excel(name = "批号 ", width = 15)
    private String batchNumber;

    /** 入库时间 */
    @Excel(name = "入库时间", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date stockInTime;

    /** 保质期到期日 */
    @Excel(name = "保质期到期日", width = 15, format = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(timezone = "GMT+8", pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private Date expiryDate;

    /** 货主 */
    @Excel(name = "货主", width = 15)
    private String ownerId;

    /** 是否可售 */
    @Excel(name = "是否可售", width = 15, dicCode = "yn")
    @Dict(dicCode = "yn")
    private String isSellable;

    /** 仓库id */
    @Excel(name = "仓库id", width = 15)
    private String warehouseId;

    /** tenantId */
    @Excel(name = "tenantId", width = 15)
    private Integer tenantId;

    /** 商品名称 */
    @TableField(exist = false)
    @Excel(name = "商品名称", width = 15)
    private String productName;

    /** 仓库名称 */
    @TableField(exist = false)
    @Excel(name = "仓库名称", width = 15)
    private String warehouseName;

    /** 货主名称 */
    @TableField(exist = false)
    @Excel(name = "货主名称", width = 15)
    private String ownerName;

}

package org.jeecg.modules.wms.common;

/**
 * WMS 业务常量。
 * <p>
 * 状态值全部取自 sys_dict 中已预置的字典码（asn_status / out_order_status /
 * wave_status / task_status），不另行发明枚举，保证前后端与报表口径一致。
 *
 * @author wms-codegen
 */
public interface WmsConstants {

    /** 入库单状态，对应字典 asn_status */
    interface Asn {
        String INITIAL = "INITIAL";
        String SUBMITTED = "SUBMITTED";
        String APPROVED = "APPROVED";
        String REJECTED = "REJECTED";
        String RECEIVING = "RECEIVING";
        String RECEIVED = "RECEIVED";
        String PUTAWAYING = "PUTAWAYING";
        String PUTAWAYED = "PUTAWAYED";
        String CLOSED = "CLOSED";
        String CANCELED = "CANCELED";
    }

    /** 出库单状态，对应字典 out_order_status */
    interface Out {
        String CREATED = "CREATED";
        String SUBMITTED = "SUBMITTED";
        String APPROVED = "APPROVED";
        String REJECTED = "REJECTED";
        String ALLOCATED = "ALLOCATED";
        String ALLOCATED_FAILED = "ALLOCATED_FAILED";
        String PICKING = "PICKING";
        String PICKED = "PICKED";
        String PACKING = "PACKING";
        String PACKED = "PACKED";
        String SHIPPED = "SHIPPED";
        String CANCELED = "CANCELED";
    }

    /** 波次状态，对应字典 wave_status */
    interface Wave {
        String CREATED = "CREATED";
        String PICKING = "PICKING";
        String PICKED = "PICKED";
        String PACKING = "PACKING";
        String PACKED = "PACKED";
        String SHIPPED = "SHIPPED";
        String COMPLETED = "COMPLETED";
        String CANCELED = "CANCELED";
    }

    /** 任务状态，对应字典 task_status */
    interface Task {
        String CREATED = "CREATED";
        String ASSIGNED = "ASSIGNED";
        String EXECUTING = "EXECUTING";
        String COMPLETED = "COMPLETED";
        String CANCELED = "CANCELED";
    }

    /** 任务类型，对应字典 task_type */
    interface TaskType {
        String RECEIVING = "RECEIVING_TASK";
        String PUTAWAY = "PUTAWAY_TASK";
        String PICKING = "PICKING_TASK";
        String PACKING = "PACKING_TASK";
    }

    /** 库存流水类型，对应字典 inventory_transaction_type */
    interface Trans {
        String RECEIVING = "RECEIVING";
        String PUTAWAY = "PUTAWAY";
        String OUTBOUND = "OUTBOUND";
        String TRANSFER = "TRANSFER";
        String ADJUSTMENT = "ADJUSTMENT";
    }

    /** 发运单状态，对应字典 shipment_status */
    interface Shipment {
        String CREATED = "CREATED";
        String PACKED = "PACKED";
        String SHIPPED = "SHIPPED";
        String DELIVERED = "DELIVERED";
        String CANCELED = "CANCELED";
    }

    /** 是否可售（字典 yn） */
    String IS_SELLABLE = "1";
}

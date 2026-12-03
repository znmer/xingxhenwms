package org.jeecg.modules.wms.bigscreen.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 首页大屏统计。
 *
 * <p>原来前端 IndexBigscreen.vue 里四个方法（待办 / 入库趋势 / 出库趋势 / 货主排行）
 * 全都在请求 /bigscreen/todo-tasks —— 一个从来没实现过的接口，属于代码生成后留下的占位。
 * 表现就是进首页必弹三条「No static resource bigscreen/todo-tasks」。
 *
 * <p>这里的 SQL 都做了 warehouseId 可选过滤：传了就按仓库收敛，没传就全仓汇总。
 *
 * @Author: wms
 * @Date: 2026-12-02
 */
@Mapper
public interface BigscreenMapper {

    /**
     * 按任务类型统计「待处理」与「今日已完成」。
     * 任务表有 source/target 两个仓库字段，取 coalesce 是为了让收发两侧的任务都能被仓库条件命中。
     */
    @Select("<script>"
            + "SELECT task_type AS taskType, "
            + "       SUM(CASE WHEN task_status = 'CREATED' THEN 1 ELSE 0 END) AS pending, "
            + "       SUM(CASE WHEN task_status = 'COMPLETED' AND completed_at &gt;= CURDATE() THEN 1 ELSE 0 END) AS doneToday "
            + "FROM wms_tasks "
            + "WHERE 1 = 1 "
            + "<if test='warehouseId != null and warehouseId != \"\"'>"
            + "  AND COALESCE(target_warehouse_id, source_warehouse_id) = #{warehouseId} "
            + "</if>"
            + "GROUP BY task_type"
            + "</script>")
    List<Map<String, Object>> todoTasks(@Param("warehouseId") String warehouseId);

    /**
     * 入库单按月趋势（近 N 个月，含本月）。
     * GROUP BY 里带两个表达式是为了兼容 ONLY_FULL_GROUP_BY：SELECT 的非聚合列必须出现在 GROUP BY。
     */
    @Select("<script>"
            + "SELECT DATE_FORMAT(create_time, '%c月') AS name, COUNT(*) AS value "
            + "FROM wms_stock_in_orders "
            + "WHERE create_time &gt;= #{startDate} "
            + "<if test='warehouseId != null and warehouseId != \"\"'>"
            + "  AND warehouse_id = #{warehouseId} "
            + "</if>"
            + "GROUP BY DATE_FORMAT(create_time, '%Y-%m'), DATE_FORMAT(create_time, '%c月') "
            + "ORDER BY DATE_FORMAT(create_time, '%Y-%m')"
            + "</script>")
    List<Map<String, Object>> inOrderTrend(@Param("warehouseId") String warehouseId,
                                          @Param("startDate") String startDate);

    /**
     * 出库单按月趋势。口径与入库一致，只统计未取消的单。
     */
    @Select("<script>"
            + "SELECT DATE_FORMAT(create_time, '%c月') AS name, COUNT(*) AS value "
            + "FROM wms_out_orders "
            + "WHERE create_time &gt;= #{startDate} "
            + "  AND status &lt;&gt; 'CANCELED' "
            + "<if test='warehouseId != null and warehouseId != \"\"'>"
            + "  AND warehouse_id = #{warehouseId} "
            + "</if>"
            + "GROUP BY DATE_FORMAT(create_time, '%Y-%m'), DATE_FORMAT(create_time, '%c月') "
            + "ORDER BY DATE_FORMAT(create_time, '%Y-%m')"
            + "</script>")
    List<Map<String, Object>> outOrderTrend(@Param("warehouseId") String warehouseId,
                                           @Param("startDate") String startDate);

    /**
     * 货主出库量排行（近 30 天已发货）。
     *
     * <p>注意 LEFT JOIN：货主主数据可能缺行（这是库里已知的坑），
     * 用 INNER JOIN 会让这些单直接消失，排行榜就少人了。
     */
    @Select("<script>"
            + "SELECT COALESCE(ow.owner_name, o.owner_id) AS name, "
            + "       SUM(o.total_quantity) AS total "
            + "FROM wms_out_orders o "
            + "LEFT JOIN wms_cargo_owners ow ON ow.id = o.owner_id "
            + "WHERE o.status = 'SHIPPED' "
            + "  AND o.actual_ship_time &gt;= DATE_SUB(NOW(), INTERVAL 30 DAY) "
            + "<if test='warehouseId != null and warehouseId != \"\"'>"
            + "  AND o.warehouse_id = #{warehouseId} "
            + "</if>"
            + "GROUP BY o.owner_id, ow.owner_name "
            + "ORDER BY total DESC "
            + "LIMIT 5"
            + "</script>")
    List<Map<String, Object>> ownerRank(@Param("warehouseId") String warehouseId);
}

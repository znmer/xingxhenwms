package org.jeecg.modules.wms.bigscreen.controller;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.bigscreen.mapper.BigscreenMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页大屏。
 *
 * <p>补的是前端早就写好、后端一直没实现的四个接口。
 * 之前前端四个方法全部指向 /bigscreen/todo-tasks，所以进入首页必然弹三条
 * 「No static resource bigscreen/todo-tasks」—— 那是 Spring 把未匹配的请求
 * 当成静态资源去找了，不是真的缺文件。
 *
 * @Author: wms
 * @Date: 2026-12-02
 */
@Slf4j
@RestController
@RequestMapping("/bigscreen")
public class BigscreenController {

    /** 卡片文案 → 任务类型。顺序即前端展示顺序。 */
    private static final String[][] CARDS = {
            {"待收货任务", "visit-count|svg", "RECEIVING_TASK"},
            {"待上架任务", "total-sales|svg", "PUTAWAY_TASK"},
            {"待拣货任务", "download-count|svg", "PICKING_TASK"},
    };

    @Autowired
    private BigscreenMapper bigscreenMapper;

    /**
     * 首页顶部三张待办卡片。
     *
     * <p>value 是当前待处理数，total 是今日已处理数 —— 对应前端卡片上的大数字和小字。
     */
    @AutoLog(value = "首页大屏-待办任务")
    @GetMapping("/todo-tasks")
    public Result<List<Map<String, Object>>> todoTasks(
            @RequestParam(name = "warehouseId", required = false) String warehouseId) {

        List<Map<String, Object>> rows = bigscreenMapper.todoTasks(warehouseId);

        // 库里没有某类任务时也要返回 0，不能让卡片消失
        Map<String, Map<String, Object>> byType = new HashMap<>();
        for (Map<String, Object> row : rows) {
            byType.put(str(row, "taskType"), row);
        }

        List<Map<String, Object>> cards = new ArrayList<>();
        for (String[] def : CARDS) {
            Map<String, Object> row = byType.get(def[2]);
            Map<String, Object> card = new HashMap<>();
            card.put("title", def[0]);
            card.put("icon", def[1]);
            card.put("value", row == null ? 0L : num(row, "pending"));
            card.put("total", row == null ? 0L : num(row, "doneToday"));
            card.put("action", "当天");
            cards.add(card);
        }
        return Result.OK(cards);
    }

    /**
     * 入库单按月趋势，默认近 6 个月。
     */
    @AutoLog(value = "首页大屏-入库趋势")
    @GetMapping("/in-order-trend")
    public Result<List<Map<String, Object>>> inOrderTrend(
            @RequestParam(name = "warehouseId", required = false) String warehouseId,
            @RequestParam(name = "months", defaultValue = "6") Integer months) {

        return Result.OK(bigscreenMapper.inOrderTrend(warehouseId, monthsStart(months)));
    }

    /**
     * 出库单按月趋势，默认近 6 个月。
     */
    @AutoLog(value = "首页大屏-出库趋势")
    @GetMapping("/out-order-trend")
    public Result<List<Map<String, Object>>> outOrderTrend(
            @RequestParam(name = "warehouseId", required = false) String warehouseId,
            @RequestParam(name = "months", defaultValue = "6") Integer months) {

        return Result.OK(bigscreenMapper.outOrderTrend(warehouseId, monthsStart(months)));
    }

    /**
     * 货主出库量排行 Top5（近 30 天）。
     */
    @AutoLog(value = "首页大屏-货主排行")
    @GetMapping("/owner-rank")
    public Result<List<Map<String, Object>>> ownerRank(
            @RequestParam(name = "warehouseId", required = false) String warehouseId) {

        return Result.OK(bigscreenMapper.ownerRank(warehouseId));
    }

    /**
     * 取「近 N 个月」的起点：本月 1 号往前推 N-1 个月，再格式化成 yyyy-MM-dd。
     * 例：今天 12-02、months=6 → 07-01，这样正好覆盖 7~12 月六个月。
     */
    private String monthsStart(Integer months) {
        int n = (months == null || months < 1) ? 6 : months;
        return LocalDate.now().withDayOfMonth(1).minusMonths(n - 1L).toString();
    }

    /**
     * 从 MyBatis 返回的 Map 里取值。
     * 不同驱动/配置下 key 可能是 camelCase、snake_case 或全小写，这里统一兼容，
     * 免得因为一个 Map 的 key 大小写问题在首页上表现为「明明有数据却全是 0」。
     */
    private Object get(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private String str(Map<String, Object> row, String key) {
        Object v = get(row, key);
        return v == null ? "" : String.valueOf(v);
    }

    private Object num(Map<String, Object> row, String key) {
        Object v = get(row, key);
        return v == null ? 0L : v;
    }
}

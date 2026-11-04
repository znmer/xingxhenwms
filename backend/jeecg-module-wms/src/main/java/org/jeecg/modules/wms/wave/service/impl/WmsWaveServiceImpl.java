package org.jeecg.modules.wms.wave.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.base.location.entity.WmsStorageLocations;
import org.jeecg.modules.wms.base.location.mapper.WmsStorageLocationsMapper;
import org.jeecg.modules.wms.base.zone.entity.WmsStorageZones;
import org.jeecg.modules.wms.base.zone.mapper.WmsStorageZonesMapper;
import org.jeecg.modules.wms.common.WmsConstants;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersAllocationMapper;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersItemsMapper;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersMapper;
import org.jeecg.modules.wms.outorder.service.IWmsOutboundService;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;
import org.jeecg.modules.wms.wave.entity.WmsWaveStrategy;
import org.jeecg.modules.wms.wave.mapper.WmsWaveMasterMapper;
import org.jeecg.modules.wms.wave.mapper.WmsWaveSkuSummaryMapper;
import org.jeecg.modules.wms.wave.mapper.WmsWaveStrategyMapper;
import org.jeecg.modules.wms.wave.service.IWmsWaveService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @Description: 波次编排实现
 * <p>
 * 波次的作用是「把多张出库单压缩成一张拣货清单」：同一商品的多个订单量
 * 先按 SKU+储位+批次 汇总，再生成一条拣货任务，拣完分拣回各订单。
 * 这一步能把拣货行走距离从「按订单拣」降为「按 SKU 拣」。
 * <p>
 * 组波不是「把状态是已分配的单全捞出来」，而是按 wms_wave_strategy 的阈值筛：
 * 单订单 SKU 数 → 订单数 / SKU 品项数 / SKU 件数 / 储区数 → 货主或承运商分组。
 * 策略按 priority 从小到大尝试，第一条「装得下且装够」的胜出；
 * 全部不命中时退回默认规则（受 {@link #DEFAULT_MAX_ORDERS} 硬上限保护），
 * 并在波次备注里写明「未命中策略」，不假装命中。
 *
 * @author wms-codegen
 */
@Slf4j
@Service
public class WmsWaveServiceImpl implements IWmsWaveService {

    private static final DateTimeFormatter WAVE_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 未命中策略时的兜底订单上限，防止一次组出上千单的巨浪 */
    private static final int DEFAULT_MAX_ORDERS = 200;

    private static final String YES = "1";

    @Autowired
    private WmsWaveMasterMapper waveMapper;

    @Autowired
    private WmsWaveSkuSummaryMapper skuSummaryMapper;

    @Autowired
    private WmsWaveStrategyMapper strategyMapper;

    @Autowired
    private WmsOutOrdersMapper outOrdersMapper;

    @Autowired
    private WmsOutOrdersItemsMapper itemsMapper;

    @Autowired
    private WmsOutOrdersAllocationMapper allocationMapper;

    @Autowired
    private WmsStorageLocationsMapper locationsMapper;

    @Autowired
    private WmsStorageZonesMapper zonesMapper;

    @Autowired
    private WmsTasksMapper tasksMapper;

    @Autowired
    private IWmsOutboundService outboundService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WmsWaveMaster createWave(String warehouseId, List<String> orderIds) {
        boolean explicit = orderIds != null && !orderIds.isEmpty();
        List<WmsOutOrders> candidates;
        if (explicit) {
            candidates = outOrdersMapper.selectBatchIds(orderIds);
        } else {
            candidates = outOrdersMapper.selectList(new QueryWrapper<WmsOutOrders>()
                .eq(warehouseId != null, "warehouse_id", warehouseId)
                .eq("status", WmsConstants.Out.ALLOCATED)
                .isNull("wave_id")
                .orderByAsc("create_time"));
        }
        if (candidates.isEmpty()) {
            throw new JeecgBootException("没有可组波的出库单：需先审核通过并完成库存分配");
        }
        for (WmsOutOrders order : candidates) {
            if (!WmsConstants.Out.ALLOCATED.equals(order.getStatus())) {
                throw new JeecgBootException("出库单 " + order.getOrderNo() + " 未分配库存，不能组波");
            }
            if (order.getWaveId() != null) {
                throw new JeecgBootException("出库单 " + order.getOrderNo() + " 已在其他波次中");
            }
        }

        // 手动指定订单时不按阈值裁剪（人已经选好了），但仍尝试记录命中的策略，便于追溯
        StrategyPick pick = explicit
            ? new StrategyPick(findSatisfiedStrategy(candidates), candidates)
            : matchStrategy(candidates);

        List<WmsOutOrders> orders = pick.orders;
        WmsWaveMaster wave = new WmsWaveMaster();
        wave.setWaveNo("W" + LocalDateTime.now().format(WAVE_NO_FORMAT));
        wave.setWarehouseId(warehouseId != null ? warehouseId : orders.get(0).getWarehouseId());
        wave.setStatus(WmsConstants.Wave.CREATED);
        wave.setTotalOrders(orders.size());
        if (pick.strategy != null) {
            wave.setWaveRuleId(pick.strategy.getId());
            // remark 只有 varchar(32)，策略全称放不下，编码 + wave_rule_id 足够追溯
            wave.setRemark("策略 " + pick.strategy.getStrategyCode());
        } else {
            wave.setRemark("默认规则(未命中策略)");
        }
        waveMapper.insert(wave);

        for (WmsOutOrders order : orders) {
            order.setWaveId(wave.getId());
            order.setStatus(WmsConstants.Out.PICKING);
            outOrdersMapper.updateById(order);
        }
        refreshSummary(wave);
        log.info("组波 {}：策略 {}，订单 {} 张", wave.getWaveNo(),
            pick.strategy == null ? "默认" : pick.strategy.getStrategyCode(), orders.size());
        return wave;
    }

    @Override
    public List<WmsOutOrders> listWaveOrders(String waveId) {
        if (waveId == null) {
            return new ArrayList<>();
        }
        return outOrdersMapper.selectList(new QueryWrapper<WmsOutOrders>()
            .eq("wave_id", waveId)
            .orderByAsc("order_no"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addOrders(String waveId, List<String> orderIds) {
        WmsWaveMaster wave = requireWave(waveId);
        if (WmsConstants.Wave.PICKED.equals(wave.getStatus())) {
            throw new JeecgBootException("波次已拣货完成，不能再追加订单");
        }
        if (orderIds == null || orderIds.isEmpty()) {
            return;
        }
        for (WmsOutOrders order : outOrdersMapper.selectBatchIds(orderIds)) {
            if (!WmsConstants.Out.ALLOCATED.equals(order.getStatus())) {
                throw new JeecgBootException("出库单 " + order.getOrderNo() + " 未分配库存，不能加入波次");
            }
            order.setWaveId(waveId);
            order.setStatus(WmsConstants.Out.PICKING);
            outOrdersMapper.updateById(order);
        }
        refreshSummary(wave);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeOrders(String waveId, List<String> orderIds) {
        WmsWaveMaster wave = requireWave(waveId);
        if (orderIds == null || orderIds.isEmpty()) {
            return;
        }
        for (WmsOutOrders order : outOrdersMapper.selectBatchIds(orderIds)) {
            if (!waveId.equals(order.getWaveId())) {
                continue;
            }
            order.setWaveId(null);
            order.setStatus(WmsConstants.Out.ALLOCATED);
            outOrdersMapper.updateById(order);
        }
        refreshSummary(wave);
    }

    @Override
    public List<WmsWaveSkuSummary> listSkuSummary(String waveId) {
        return skuSummaryMapper.selectList(new QueryWrapper<WmsWaveSkuSummary>()
            .eq("wave_id", waveId)
            .orderByAsc("location_code"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createPickTasks(String waveId) {
        WmsWaveMaster wave = requireWave(waveId);
        // 按拣货路径顺序生成任务，任务号即行走顺序，拣货员按号走就不会来回折返
        List<WmsWaveSkuSummary> summaries = pickPath(waveId);
        if (summaries.isEmpty()) {
            throw new JeecgBootException("波次没有可拣货的 SKU 汇总，请先加入出库单");
        }
        long exists = tasksMapper.selectCount(new QueryWrapper<WmsTasks>()
            .eq("wave_order_id", waveId)
            .eq("task_type", WmsConstants.TaskType.PICKING));
        if (exists > 0) {
            throw new JeecgBootException("该波次已生成拣货任务，请勿重复生成");
        }
        int seq = 1;
        for (WmsWaveSkuSummary summary : summaries) {
            WmsTasks task = new WmsTasks();
            task.setTaskNumber(wave.getWaveNo() + "-P" + seq++);
            task.setTaskType(WmsConstants.TaskType.PICKING);
            task.setTaskStatus(WmsConstants.Task.CREATED);
            task.setProductId(summary.getSkuId());
            task.setQuantity(summary.getAllocatedQuantity());
            task.setCompletedQuantity(0);
            task.setSourceLocationCode(summary.getLocationCode());
            task.setSourceContainerCode(summary.getContainerCode());
            task.setBatchNumber(summary.getBatchNumber());
            task.setWaveOrderId(waveId);
            task.setWaveSkuSummaryId(summary.getId());
            task.setSourceWarehouseId(wave.getWarehouseId());
            tasksMapper.insert(task);

            summary.setStatus(WmsConstants.Out.PICKING);
            skuSummaryMapper.updateById(summary);
        }
        wave.setStatus(WmsConstants.Wave.PICKING);
        waveMapper.updateById(wave);
        log.info("波次 {} 生成 {} 条拣货任务", wave.getWaveNo(), summaries.size());
    }

    @Override
    public List<WmsTasks> listPickTasks(String waveId) {
        return tasksMapper.selectList(new QueryWrapper<WmsTasks>()
            .eq("wave_order_id", waveId)
            .eq("task_type", WmsConstants.TaskType.PICKING)
            .orderByAsc("task_number"));
    }

    @Override
    public List<WmsWaveSkuSummary> pickPath(String waveId) {
        List<WmsWaveSkuSummary> summaries = listSkuSummary(waveId);
        if (summaries.size() < 2) {
            return summaries;
        }
        Map<String, WmsStorageLocations> locationByCode = loadLocations(summaries);
        Map<String, String> zoneCodeById = loadZoneCodes(locationByCode.values());
        // 排序键：储区 → 巷道 → 排 → 列 → 层，缺主数据时退回储位编码字符串比较
        Comparator<WmsWaveSkuSummary> byPath = (a, b) -> {
            WmsStorageLocations la = locationByCode.get(a.getLocationCode());
            WmsStorageLocations lb = locationByCode.get(b.getLocationCode());
            int cmp = compareKey(zoneCode(la, zoneCodeById), zoneCode(lb, zoneCodeById));
            if (cmp != 0) {
                return cmp;
            }
            cmp = compareKey(field(la, WmsStorageLocations::getLocationAisle), field(lb, WmsStorageLocations::getLocationAisle));
            if (cmp != 0) {
                return cmp;
            }
            cmp = compareKey(field(la, WmsStorageLocations::getLocationLine), field(lb, WmsStorageLocations::getLocationLine));
            if (cmp != 0) {
                return cmp;
            }
            cmp = compareKey(field(la, WmsStorageLocations::getLocationRank), field(lb, WmsStorageLocations::getLocationRank));
            if (cmp != 0) {
                return cmp;
            }
            cmp = compareKey(field(la, WmsStorageLocations::getLocationLayer), field(lb, WmsStorageLocations::getLocationLayer));
            if (cmp != 0) {
                return cmp;
            }
            return compareKey(a.getLocationCode(), b.getLocationCode());
        };
        summaries.sort(byPath);
        return summaries;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePick(String waveId) {
        WmsWaveMaster wave = requireWave(waveId);
        List<WmsOutOrders> orders = listWaveOrders(waveId);
        if (orders.isEmpty()) {
            throw new JeecgBootException("波次下没有出库单");
        }
        int pickedTotal = 0;
        for (WmsOutOrders order : orders) {
            // 已拣过的单跳过，避免重复确认把库存扣两遍
            if (WmsConstants.Out.PICKED.equals(order.getStatus())) {
                continue;
            }
            outboundService.confirmPick(order.getId());
        }
        for (WmsWaveSkuSummary summary : listSkuSummary(waveId)) {
            summary.setPickedQuantity(summary.getAllocatedQuantity());
            summary.setStatus(WmsConstants.Out.PICKED);
            skuSummaryMapper.updateById(summary);
            pickedTotal += summary.getAllocatedQuantity() == null ? 0 : summary.getAllocatedQuantity();
        }
        for (WmsTasks task : listPickTasks(waveId)) {
            task.setCompletedQuantity(task.getQuantity());
            task.setTaskStatus(WmsConstants.Task.COMPLETED);
            task.setCompletedAt(new java.util.Date());
            tasksMapper.updateById(task);
        }
        wave.setPickedQuantity(pickedTotal);
        wave.setStatus(WmsConstants.Wave.PICKED);
        waveMapper.updateById(wave);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeSorting(String waveId) {
        WmsWaveMaster wave = requireWave(waveId);
        List<WmsOutOrders> orders = listWaveOrders(waveId);
        int sortingQty = 0;
        for (WmsOutOrders order : orders) {
            order.setStatus(WmsConstants.Out.PACKED);
            outOrdersMapper.updateById(order);
            sortingQty += order.getTotalQuantity() == null ? 0 : order.getTotalQuantity();
        }
        wave.setSortingQuantity(sortingQty);
        wave.setSortingOrderQuantity(orders.size());
        wave.setStatus(WmsConstants.Wave.PACKED);
        waveMapper.updateById(wave);
    }

    // ------------------------------------------------------------------ 策略引擎

    /**
     * 按优先级尝试所有启用策略，第一条命中的胜出；全不命中则退回默认规则。
     */
    private StrategyPick matchStrategy(List<WmsOutOrders> candidates) {
        List<WmsWaveStrategy> strategies = loadEnabledStrategies();
        if (strategies.isEmpty()) {
            log.warn("没有启用的波次策略，按默认规则组波");
            return new StrategyPick(null, cap(candidates, DEFAULT_MAX_ORDERS));
        }
        Map<String, OrderSnapshot> snaps = snapshot(candidates);
        for (WmsWaveStrategy strategy : strategies) {
            List<WmsOutOrders> matched = match(candidates, snaps, strategy);
            if (matched != null && !matched.isEmpty()) {
                return new StrategyPick(strategy, matched);
            }
            log.debug("策略 {} 未命中（候选 {} 单）", strategy.getStrategyCode(), candidates.size());
        }
        log.warn("候选 {} 张出库单未命中任何波次策略，按默认规则组波", candidates.size());
        return new StrategyPick(null, cap(candidates, DEFAULT_MAX_ORDERS));
    }

    /**
     * 手动指定订单时，只判断「哪条策略本来会命中」，不做裁剪。
     */
    private WmsWaveStrategy findSatisfiedStrategy(List<WmsOutOrders> orders) {
        Map<String, OrderSnapshot> snaps = snapshot(orders);
        for (WmsWaveStrategy strategy : loadEnabledStrategies()) {
            List<WmsOutOrders> matched = match(orders, snaps, strategy);
            if (matched != null && matched.size() == orders.size()) {
                return strategy;
            }
        }
        return null;
    }

    private List<WmsWaveStrategy> loadEnabledStrategies() {
        return strategyMapper.selectList(new QueryWrapper<WmsWaveStrategy>()
            .and(w -> w.eq("is_enabled", YES).or().isNull("is_enabled"))
            // priority 为空的当作最低优先级排在最后
            .last("ORDER BY (priority IS NULL) ASC, priority ASC, strategy_code ASC"));
    }

    /**
     * 单条策略的匹配：先按单订单 SKU 数过滤，再按货主/承运商分组，最后增量装填并校验上下限。
     *
     * @return 命中的订单列表；不满足任何一条阈值时返回 null
     */
    private List<WmsOutOrders> match(List<WmsOutOrders> candidates, Map<String, OrderSnapshot> snaps,
                                    WmsWaveStrategy strategy) {
        List<WmsOutOrders> pool = new ArrayList<>();
        for (WmsOutOrders order : candidates) {
            OrderSnapshot snap = snaps.get(order.getId());
            if (snap == null) {
                continue;
            }
            if (!within(strategy.getMinSkuPerOrder(), strategy.getMaxSkuPerOrder(), snap.skuIds.size())) {
                continue;
            }
            pool.add(order);
        }
        if (pool.isEmpty()) {
            return null;
        }
        pool = narrowByGroup(pool, strategy);
        if (pool.isEmpty()) {
            return null;
        }

        int maxOrders = positive(strategy.getMaxOrderCount(), pool.size());
        int maxSkus = positive(strategy.getMaxSkuItems(), Integer.MAX_VALUE);
        int maxQty = positive(strategy.getMaxSkuQuantity(), Integer.MAX_VALUE);
        int maxZones = positive(strategy.getMaxStorageAreas(), Integer.MAX_VALUE);
        String requiredZone = strategy.getStorageAreaCode();
        boolean needZones = (requiredZone != null && !requiredZone.isBlank()) || maxZones != Integer.MAX_VALUE;

        Set<String> skus = new LinkedHashSet<>();
        Set<String> zones = new LinkedHashSet<>();
        List<WmsOutOrders> selected = new ArrayList<>();
        int qtySum = 0;
        Map<String, Set<String>> zonesByOrder = needZones ? zoneCodesByOrder(candidates) : Collections.emptyMap();

        for (WmsOutOrders order : pool) {
            if (selected.size() >= maxOrders) {
                break;
            }
            OrderSnapshot snap = snaps.get(order.getId());
            Set<String> orderZones = zonesByOrder.getOrDefault(order.getId(), Collections.emptySet());
            if (requiredZone != null && !requiredZone.isBlank() && !orderZones.contains(requiredZone)) {
                // 这张单不在策略要求的储区，跳过它但继续看下一张
                continue;
            }
            Set<String> newSkus = new LinkedHashSet<>(snap.skuIds);
            newSkus.removeAll(skus);
            if (skus.size() + newSkus.size() > maxSkus) {
                break;
            }
            if (qtySum + snap.quantity > maxQty) {
                break;
            }
            Set<String> mergedZones = new LinkedHashSet<>(zones);
            mergedZones.addAll(orderZones);
            if (mergedZones.size() > maxZones) {
                break;
            }
            selected.add(order);
            skus.addAll(newSkus);
            zones = mergedZones;
            qtySum += snap.quantity;
        }

        if (selected.isEmpty()) {
            return null;
        }
        if (selected.size() < positive(strategy.getMinOrderCount(), 0)) {
            return null;
        }
        if (skus.size() < positive(strategy.getMinSkuItems(), 0)) {
            return null;
        }
        if (qtySum < positive(strategy.getMinSkuQuantity(), 0)) {
            return null;
        }
        return selected;
    }

    /**
     * 按货主 / 承运商分组，只取其中最大的一组，保证一个波次不混货主。
     */
    private List<WmsOutOrders> narrowByGroup(List<WmsOutOrders> pool, WmsWaveStrategy strategy) {
        boolean byOwner = YES.equals(strategy.getGroupByOwner());
        boolean byCarrier = YES.equals(strategy.getGroupByCarrier());
        if (!byOwner && !byCarrier) {
            return pool;
        }
        Map<String, List<WmsOutOrders>> groups = new LinkedHashMap<>();
        for (WmsOutOrders order : pool) {
            String key = (byOwner ? String.valueOf(order.getOwnerId()) : "")
                + "|" + (byCarrier ? String.valueOf(order.getCarrierCode()) : "");
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(order);
        }
        return groups.values().stream()
            .max(Comparator.comparingInt(List::size))
            .orElse(pool);
    }

    /**
     * 每张单的 SKU 集合与总件数，一次查询算完，避免逐单查明细。
     */
    private Map<String, OrderSnapshot> snapshot(List<WmsOutOrders> orders) {
        Map<String, OrderSnapshot> result = new HashMap<>();
        if (orders.isEmpty()) {
            return result;
        }
        List<String> ids = orders.stream().map(WmsOutOrders::getId).collect(Collectors.toList());
        for (WmsOutOrdersItems item : itemsMapper.selectList(
            new QueryWrapper<WmsOutOrdersItems>().in("order_id", ids))) {
            OrderSnapshot snap = result.computeIfAbsent(item.getOrderId(), k -> new OrderSnapshot());
            if (item.getSkuId() != null) {
                snap.skuIds.add(item.getSkuId());
            }
            snap.quantity += item.getExpectedQuantity() == null ? 0 : item.getExpectedQuantity();
        }
        return result;
    }

    /**
     * 订单 → 涉及储区编码集合（分配明细 → 储位 → 库区），只在策略需要储区约束时才查。
     */
    private Map<String, Set<String>> zoneCodesByOrder(List<WmsOutOrders> orders) {
        if (orders.isEmpty()) {
            return Collections.emptyMap();
        }
        List<String> ids = orders.stream().map(WmsOutOrders::getId).collect(Collectors.toList());
        List<WmsOutOrdersAllocation> allocations = allocationMapper.selectList(
            new QueryWrapper<WmsOutOrdersAllocation>().in("order_id", ids));
        Set<String> codes = allocations.stream()
            .map(WmsOutOrdersAllocation::getLocationCode)
            .filter(code -> code != null && !code.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (codes.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, WmsStorageLocations> locationByCode = new HashMap<>();
        for (WmsStorageLocations location : locationsMapper.selectList(
            new QueryWrapper<WmsStorageLocations>().in("location_code", codes))) {
            locationByCode.put(location.getLocationCode(), location);
        }
        Map<String, String> zoneCodeById = loadZoneCodes(locationByCode.values());
        Map<String, Set<String>> result = new HashMap<>();
        for (WmsOutOrdersAllocation allocation : allocations) {
            WmsStorageLocations location = locationByCode.get(allocation.getLocationCode());
            if (location == null) {
                continue;
            }
            String code = zoneCode(location, zoneCodeById);
            result.computeIfAbsent(allocation.getOrderId(), k -> new LinkedHashSet<>()).add(code);
        }
        return result;
    }

    private Map<String, WmsStorageLocations> loadLocations(List<WmsWaveSkuSummary> summaries) {
        Set<String> codes = summaries.stream()
            .map(WmsWaveSkuSummary::getLocationCode)
            .filter(code -> code != null && !code.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (codes.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, WmsStorageLocations> result = new HashMap<>();
        for (WmsStorageLocations location : locationsMapper.selectList(
            new QueryWrapper<WmsStorageLocations>().in("location_code", codes))) {
            result.put(location.getLocationCode(), location);
        }
        return result;
    }

    private Map<String, String> loadZoneCodes(java.util.Collection<WmsStorageLocations> locations) {
        Set<String> zoneIds = locations.stream()
            .map(WmsStorageLocations::getZoneId)
            .filter(id -> id != null && !id.isBlank())
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (zoneIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new HashMap<>();
        for (WmsStorageZones zone : zonesMapper.selectBatchIds(zoneIds)) {
            result.put(zone.getId(), zone.getZoneCode() == null ? zone.getZoneName() : zone.getZoneCode());
        }
        return result;
    }

    // ------------------------------------------------------------------ 私有

    /**
     * 重算波次 SKU 汇总：以分配明细为口径（SKU + 储位 + 批次 + 容器），
     * 因为拣货必须落到具体储位，只按 SKU 汇总无法指导拣货员行走。
     */
    private void refreshSummary(WmsWaveMaster wave) {
        skuSummaryMapper.delete(new QueryWrapper<WmsWaveSkuSummary>().eq("wave_id", wave.getId()));
        List<WmsOutOrders> orders = listWaveOrders(wave.getId());
        if (orders.isEmpty()) {
            wave.setTotalOrders(0);
            wave.setTotalSkus(0);
            wave.setTotalItems(0);
            waveMapper.updateById(wave);
            return;
        }
        List<String> orderIds = orders.stream().map(WmsOutOrders::getId).collect(Collectors.toList());
        List<WmsOutOrdersAllocation> allocations = allocationMapper.selectList(
            new QueryWrapper<WmsOutOrdersAllocation>().in("order_id", orderIds));

        Map<String, WmsWaveSkuSummary> grouped = new LinkedHashMap<>();
        for (WmsOutOrdersAllocation allocation : allocations) {
            if (!WmsConstants.Out.ALLOCATED.equals(allocation.getStatus())) {
                continue;
            }
            String key = allocation.getSkuId() + "|" + allocation.getLocationCode() + "|"
                + allocation.getBatchNumber() + "|" + allocation.getContainerCode();
            WmsWaveSkuSummary summary = grouped.get(key);
            if (summary == null) {
                summary = new WmsWaveSkuSummary();
                summary.setWaveId(wave.getId())
                    .setSkuId(allocation.getSkuId())
                    .setLocationCode(allocation.getLocationCode())
                    .setBatchNumber(allocation.getBatchNumber())
                    .setContainerCode(allocation.getContainerCode())
                    .setAllocatedQuantity(0)
                    .setPickedQuantity(0)
                    .setStatus(WmsConstants.Wave.CREATED);
                grouped.put(key, summary);
            }
            int qty = allocation.getAllocatedQuantity() == null ? 0 : allocation.getAllocatedQuantity();
            summary.setAllocatedQuantity(summary.getAllocatedQuantity() + qty);
        }
        int totalQty = 0;
        Set<String> skus = new HashSet<>();
        for (WmsWaveSkuSummary summary : grouped.values()) {
            skuSummaryMapper.insert(summary);
            totalQty += summary.getAllocatedQuantity();
            skus.add(summary.getSkuId());
        }
        wave.setTotalOrders(orders.size());
        wave.setTotalItems(grouped.size());
        wave.setTotalSkus(skus.size());
        waveMapper.updateById(wave);
    }

    private WmsWaveMaster requireWave(String waveId) {
        WmsWaveMaster wave = waveMapper.selectById(waveId);
        if (wave == null) {
            throw new JeecgBootException("波次不存在：" + waveId);
        }
        return wave;
    }

    private List<WmsOutOrders> cap(List<WmsOutOrders> orders, int max) {
        return orders.size() <= max ? orders : new ArrayList<>(orders.subList(0, max));
    }

    private boolean within(Integer min, Integer max, int value) {
        if (min != null && min > 0 && value < min) {
            return false;
        }
        return max == null || max <= 0 || value <= max;
    }

    private int positive(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private String field(WmsStorageLocations location, java.util.function.Function<WmsStorageLocations, String> getter) {
        return location == null ? null : getter.apply(location);
    }

    private String zoneCode(WmsStorageLocations location, Map<String, String> zoneCodeById) {
        if (location == null || location.getZoneId() == null) {
            return null;
        }
        return zoneCodeById.get(location.getZoneId());
    }

    /** null/空 排最后，非空按字符串比较（储位编码定长时等价于数值顺序） */
    private int compareKey(String a, String b) {
        boolean aEmpty = a == null || a.isBlank();
        boolean bEmpty = b == null || b.isBlank();
        if (aEmpty && bEmpty) {
            return 0;
        }
        if (aEmpty) {
            return 1;
        }
        if (bEmpty) {
            return -1;
        }
        return a.compareTo(b);
    }

    /** 一次组波的匹配结果：命中的策略（可能为 null，表示走默认规则）+ 选中的订单 */
    private static final class StrategyPick {
        private final WmsWaveStrategy strategy;
        private final List<WmsOutOrders> orders;

        private StrategyPick(WmsWaveStrategy strategy, List<WmsOutOrders> orders) {
            this.strategy = strategy;
            this.orders = orders;
        }
    }

    /** 单张出库单的聚合快照，避免反复查明细 */
    private static final class OrderSnapshot {
        private final Set<String> skuIds = new LinkedHashSet<>();
        private int quantity;
    }
}

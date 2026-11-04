package org.jeecg.modules.wms.wave.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.service.IWmsWaveMasterService;
import org.jeecg.modules.wms.wave.service.IWmsWaveService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @Description: 波次
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/wave/wmsWaveMaster")
public class WmsWaveMasterController extends JeecgController<WmsWaveMaster, IWmsWaveMasterService> {

    @Autowired
    private IWmsWaveService waveService;

    /**
     * 创建波次。orderIds 为空时自动捞取该仓库「已分配未组波」的出库单。
     */
    @AutoLog(value = "波次-创建波次")
    @PostMapping(value = "/createWave")
    public Result<WmsWaveMaster> createWave(HttpServletRequest request) {
        String warehouseId = request.getParameter("warehouseId");
        List<String> orderIds = collectParam(request, "orderIds", "ids", "orderIds[]", "ids[]");
        WmsWaveMaster wave = waveService.createWave(warehouseId, orderIds);
        return Result.OK("波次创建成功：" + wave.getWaveNo(), wave);
    }

    /**
     * 波次下的出库单
     */
    @GetMapping(value = "/listWmsOutOrdersByMainId")
    public Result<List<WmsOutOrders>> listOrdersByMainId(
        @RequestParam(name = "id", required = false) String id,
        @RequestParam(name = "waveId", required = false) String waveId) {
        return Result.OK(waveService.listWaveOrders(waveId != null ? waveId : id));
    }

    /**
     * 往波次追加出库单
     */
    @AutoLog(value = "波次-追加出库单")
    @PostMapping(value = "/addWmsOutOrders")
    public Result<String> addOrders(HttpServletRequest request) {
        String waveId = request.getParameter("waveId");
        if (waveId == null) {
            waveId = request.getParameter("id");
        }
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        waveService.addOrders(waveId, collectParam(request, "orderIds", "ids", "orderIds[]", "ids[]"));
        return Result.OK("追加成功");
    }

    /**
     * 波次内出库单维护（前端主子表保存按钮调用）
     */
    @AutoLog(value = "波次-编辑出库单")
    @PostMapping(value = "/editWmsOutOrders")
    public Result<String> editOrders(HttpServletRequest request) {
        return addOrders(request);
    }

    /**
     * 从波次移除出库单
     */
    @AutoLog(value = "波次-移除出库单")
    @PostMapping(value = "/deleteWmsOutOrders")
    public Result<String> deleteOrders(HttpServletRequest request) {
        String waveId = request.getParameter("waveId");
        if (waveId == null) {
            waveId = request.getParameter("id");
        }
        if (waveId == null) {
            return Result.error("缺少波次 id");
        }
        waveService.removeOrders(waveId, collectParam(request, "orderIds", "ids", "orderIds[]", "ids[]"));
        return Result.OK("移除成功");
    }

    @AutoLog(value = "波次-批量移除出库单")
    @PostMapping(value = "/deleteBatchWmsOutOrders")
    public Result<String> deleteBatchOrders(HttpServletRequest request) {
        return deleteOrders(request);
    }

    private List<String> collectParam(HttpServletRequest request, String... keys) {
        List<String> values = new ArrayList<>();
        for (String key : keys) {
            String[] arr = request.getParameterValues(key);
            if (arr == null) {
                continue;
            }
            for (String value : arr) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                for (String part : value.split(",")) {
                    if (!part.isBlank()) {
                        values.add(part.trim());
                    }
                }
            }
        }
        return values;
    }

    /**
     * 分页列表查询
     */
    @AutoLog(value = "波次-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsWaveMaster>> queryPageList(WmsWaveMaster wmsWaveMaster,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsWaveMaster> queryWrapper = QueryGenerator.initQueryWrapper(wmsWaveMaster, req.getParameterMap());
        Page<WmsWaveMaster> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "波次-添加")
    @PostMapping(value = "/add")
    public Result<WmsWaveMaster> add(@RequestBody WmsWaveMaster wmsWaveMaster) {
        service.save(wmsWaveMaster);
        return Result.OK("添加成功！", wmsWaveMaster);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "波次-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsWaveMaster> edit(@RequestBody WmsWaveMaster wmsWaveMaster) {
        service.updateById(wmsWaveMaster);
        return Result.OK("编辑成功!", wmsWaveMaster);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "波次-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "波次-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsWaveMaster> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsWaveMaster wmsWaveMaster = service.getById(id);
        if (wmsWaveMaster == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsWaveMaster);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsWaveMaster wmsWaveMaster) {
        return super.exportXls(request, wmsWaveMaster, WmsWaveMaster.class, "波次");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsWaveMaster.class);
    }
}

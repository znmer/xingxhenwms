package org.jeecg.modules.wms.iot.device.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.iot.device.entity.WmsIotDevice;
import org.jeecg.modules.wms.iot.device.service.IWmsIotDeviceService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: IoT设备
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/iot/manage/device")
public class WmsIotDeviceController extends JeecgController<WmsIotDevice, IWmsIotDeviceService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "IoT设备-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsIotDevice>> queryPageList(WmsIotDevice wmsIotDevice,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsIotDevice> queryWrapper = QueryGenerator.initQueryWrapper(wmsIotDevice, req.getParameterMap());
        Page<WmsIotDevice> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "IoT设备-添加")
    @PostMapping(value = "/add")
    public Result<WmsIotDevice> add(@RequestBody WmsIotDevice wmsIotDevice) {
        service.save(wmsIotDevice);
        return Result.OK("添加成功！", wmsIotDevice);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "IoT设备-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsIotDevice> edit(@RequestBody WmsIotDevice wmsIotDevice) {
        service.updateById(wmsIotDevice);
        return Result.OK("编辑成功!", wmsIotDevice);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "IoT设备-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "IoT设备-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsIotDevice> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsIotDevice wmsIotDevice = service.getById(id);
        if (wmsIotDevice == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsIotDevice);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsIotDevice wmsIotDevice) {
        return super.exportXls(request, wmsIotDevice, WmsIotDevice.class, "IoT设备");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsIotDevice.class);
    }
}

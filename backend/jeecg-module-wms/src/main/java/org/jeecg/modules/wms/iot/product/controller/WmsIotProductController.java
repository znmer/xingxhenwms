package org.jeecg.modules.wms.iot.product.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.common.system.base.controller.JeecgController;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.modules.wms.iot.product.entity.WmsIotProduct;
import org.jeecg.modules.wms.iot.product.service.IWmsIotProductService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;

/**
 * @Description: IoT产品
 * @Author: wms-codegen
 * @Date: 2026-10-29
 * @Version: V1.0
 */
@Slf4j
@RestController
@RequestMapping("/iot/manage/product")
public class WmsIotProductController extends JeecgController<WmsIotProduct, IWmsIotProductService> {

    /**
     * 分页列表查询
     */
    @AutoLog(value = "IoT产品-分页列表查询")
    @GetMapping(value = "/list")
    public Result<IPage<WmsIotProduct>> queryPageList(WmsIotProduct wmsIotProduct,
                                                 @RequestParam(name = "pageNo", defaultValue = "1") Integer pageNo,
                                                 @RequestParam(name = "pageSize", defaultValue = "10") Integer pageSize,
                                                 HttpServletRequest req) {
        QueryWrapper<WmsIotProduct> queryWrapper = QueryGenerator.initQueryWrapper(wmsIotProduct, req.getParameterMap());
        Page<WmsIotProduct> page = new Page<>(pageNo, pageSize);
        return Result.OK(service.queryPage(page, queryWrapper));
    }

    /**
     * 添加
     */
    @AutoLog(value = "IoT产品-添加")
    @PostMapping(value = "/add")
    public Result<WmsIotProduct> add(@RequestBody WmsIotProduct wmsIotProduct) {
        service.save(wmsIotProduct);
        return Result.OK("添加成功！", wmsIotProduct);
    }

    /**
     * 编辑
     */
    @AutoLog(value = "IoT产品-编辑")
    @RequestMapping(value = "/edit", method = {RequestMethod.PUT, RequestMethod.POST})
    public Result<WmsIotProduct> edit(@RequestBody WmsIotProduct wmsIotProduct) {
        service.updateById(wmsIotProduct);
        return Result.OK("编辑成功!", wmsIotProduct);
    }

    /**
     * 通过id删除
     */
    @AutoLog(value = "IoT产品-通过id删除")
    @DeleteMapping(value = "/delete")
    public Result<String> delete(@RequestParam(name = "id", required = true) String id) {
        service.removeById(id);
        return Result.OK("删除成功!");
    }

    /**
     * 批量删除
     */
    @AutoLog(value = "IoT产品-批量删除")
    @DeleteMapping(value = "/deleteBatch")
    public Result<String> deleteBatch(@RequestParam(name = "ids", required = true) String ids) {
        this.service.removeByIds(Arrays.asList(ids.split(",")));
        return Result.OK("批量删除成功!");
    }

    /**
     * 通过id查询
     */
    @GetMapping(value = "/queryById")
    public Result<WmsIotProduct> queryById(@RequestParam(name = "id", required = true) String id) {
        WmsIotProduct wmsIotProduct = service.getById(id);
        if (wmsIotProduct == null) {
            return Result.error("未找到对应数据");
        }
        return Result.OK(wmsIotProduct);
    }

    /**
     * 导出excel
     */
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsIotProduct wmsIotProduct) {
        return super.exportXls(request, wmsIotProduct, WmsIotProduct.class, "IoT产品");
    }

    /**
     * 导入excel
     */
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsIotProduct.class);
    }
}
